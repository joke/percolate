package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.processor.internal.stages.expand.MemberAccess
import io.github.joke.percolate.spi.construction.Construction
import io.github.joke.percolate.spi.container.ContainerView
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.construction.Shape
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.Modifier
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeKind

import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/** A target with declared parts creates one object, and says why it cannot. */
@Tag('unit')
class CreationCheckSpec extends Specification {

    ResolveCtx ctx = Mock()
    Shapes shapes = Mock()
    HiddenMembers hidden = Mock()
    MemberAccess access = Mock()
    Construction first = Mock()
    Construction second = Mock()
    Construction third = Mock()
    CreationCheck check = new CreationCheck(shapes, hidden, access, [first, second, third])

    def 'the parts of a presence target are those of its value'() {
        def optional = type('Optional', type('T'))
        Presence presence = Mock()

        when:
        def peeled = check.peeled(optional, ctx)

        then:
        1 * ctx.containerOf(optional) >> Optional.of(new ContainerView(presence, optional))
        1 * ctx.containerOf(type('T')) >> Optional.empty()
        0 * _

        expect:
        peeled == type('T')
    }

    def 'a target with a wildcard cannot be created: #kind'() {
        def argument = TypeUse.nonNull(Mock(TypeMirror))

        when:
        def reason = check.wildcard(TypeUse.nonNull(Mock(TypeMirror), argument), ctx)

        then:
        1 * ctx.kind(argument) >> kind
        0 * _

        expect:
        reason == expected

        where:
        kind              | expected
        TypeKind.WILDCARD | Optional.of('a type with a wildcard cannot be created. Write a type argument instead')
        TypeKind.DECLARED | Optional.empty()
    }

    def 'a class that cannot be created names its own reason: #kind, abstract #modifiers, inner #inner'() {
        TypeElement element = Mock()
        TypeElement outer = Mock()

        when:
        def reason = check.uncreatable(element)

        then:
        _ * element.kind >> kind
        _ * element.modifiers >> (modifiers as Set)
        _ * access.isInner(element) >> inner
        _ * element.enclosingElement >> outer
        _ * outer.simpleName >> ([toString: { 'Outer' }] as Name)
        0 * _

        expect:
        reason == Optional.ofNullable(expected)

        where:
        kind                  | modifiers           | inner | expected
        ElementKind.INTERFACE | []                  | false | 'it is an interface without a builder'
        ElementKind.CLASS     | [Modifier.ABSTRACT] | false | 'it is an abstract class without a builder'
        ElementKind.CLASS     | []                  | true  | 'it is an inner class, so it needs an instance of Outer'
        ElementKind.CLASS     | []                  | false | null
    }

    def 'a type without a form names what each form says, each text one time'() {
        when:
        def reason = check.noForm(type('T'), ctx)

        then:
        1 * ctx.asTypeElement { it.type.toString() == 'T' } >> Optional.empty()
        1 * hidden.reason(ctx) { it != null } >> Optional.empty()
        1 * first.unavailable(type('T'), ctx) >> Optional.of('it has no builder')
        1 * second.unavailable(type('T'), ctx) >> Optional.of('it has no builder')
        1 * third.unavailable(type('T'), ctx) >> Optional.of('it has no static method of')
        0 * _

        expect:
        reason == 'it has no builder; it has no static method of'
    }

    def 'if no form says why, the text says that none applies'() {
        when:
        def reason = check.unavailable(type('T'), ctx)

        then:
        1 * first.unavailable(type('T'), ctx) >> Optional.empty()
        1 * second.unavailable(type('T'), ctx) >> Optional.empty()
        1 * third.unavailable(type('T'), ctx) >> Optional.empty()
        0 * _

        expect:
        reason == 'no form of construction applies to it'
    }

    def 'a type without a form says which member hides it'() {
        TypeElement element = Mock()

        when:
        def reason = check.noForm(type('T'), ctx)

        then:
        1 * ctx.asTypeElement { it.type.toString() == 'T' } >> Optional.of(element)
        2 * element.kind >> ElementKind.CLASS
        1 * element.modifiers >> ([] as Set)
        1 * access.isInner(element) >> false
        1 * hidden.reason(ctx) { it != null } >> Optional.of('the constructor is not accessible')
        0 * _

        expect:
        reason == 'the constructor is not accessible'
    }

    def 'the question for a hidden form asks the shapes of the revealed context'() {
        ResolveCtx revealed = Mock()
        def questions = []

        when:
        check.noForm(type('T'), ctx)
        def found = questions.first().test(revealed)

        then:
        1 * ctx.asTypeElement { it.type.toString() == 'T' } >> Optional.empty()
        1 * hidden.reason(ctx) { questions.add(it) } >> Optional.empty()
        1 * first.unavailable(type('T'), ctx) >> Optional.empty()
        1 * second.unavailable(type('T'), ctx) >> Optional.empty()
        1 * third.unavailable(type('T'), ctx) >> Optional.empty()
        1 * shapes.of(type('T'), revealed) >> Optional.of(new Shapes.Form(null, Shape.of(1, []) { null }))
        0 * _

        expect:
        found
    }

    def 'a target that may be null, and one with a container that is no presence, stay as they are'() {
        def list = nullable('List')
        Sequence sequence = Mock()

        when:
        def peeled = check.peeled(list, ctx)

        then:
        1 * ctx.containerOf(type('List')) >> Optional.of(new ContainerView(sequence, type('T')))
        0 * _

        expect:
        peeled.is(list)
    }

    def 'a shape that is refused, or none, is no hidden form'() {
        ResolveCtx revealed = Mock()
        def questions = []

        when:
        check.noForm(type('T'), ctx)
        def found = [questions.first().test(revealed), questions.first().test(revealed)]

        then:
        1 * ctx.asTypeElement { it.type.toString() == 'T' } >> Optional.empty()
        1 * hidden.reason(ctx) { questions.add(it) } >> Optional.empty()
        1 * first.unavailable(type('T'), ctx) >> Optional.empty()
        1 * second.unavailable(type('T'), ctx) >> Optional.empty()
        1 * third.unavailable(type('T'), ctx) >> Optional.empty()
        2 * shapes.of(type('T'), revealed) >>> [Optional.empty(), Optional.of(new Shapes.Form(null, Shape.refused(1, 'no')))]
        0 * _

        expect:
        found == [false, false]
    }
}
