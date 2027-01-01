package io.github.joke.percolate.builtins.assembly

import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag
import io.github.joke.percolate.spi.construction.Shape
import javax.lang.model.element.ElementKind
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** The form of a JavaBean. */
@Tag('unit')
class SetterAssemblySpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    TypeMirror targetType = Mock()
    TypeUse target = TypeUse.nonNull(targetType)
    SetterAssembly subject = Spy()

    def 'a class with a constructor without parameters has this form'() {
        def shape = Shape.refused(Shape.SETTERS, 'x')

        when:
        def shapes = subject.constructions(target, ctx).toList()

        then:
        1 * ctx.asTypeElement(target) >> Optional.of(element)
        1 * element.kind >> ElementKind.CLASS
        1 * subject.hasNoArgConstructor(target, ctx) >> true
        1 * subject.shape(target, element, ctx) >> shape
        1 * subject._
        0 * _

        expect:
        shapes == [shape]
    }

    def 'a #kind does not have this form if a constructor exists: #constructor'() {
        when:
        def shapes = subject.constructions(target, ctx).toList()

        then:
        1 * ctx.asTypeElement(target) >> Optional.of(element)
        1 * element.kind >> kind
        asked * subject.hasNoArgConstructor(target, ctx) >> constructor
        1 * subject._
        0 * _

        expect:
        shapes.empty

        where:
        kind                  | constructor | asked
        ElementKind.INTERFACE | true        | 0
        ElementKind.CLASS     | false       | 1
    }

    def 'the shape has one optional property for each setter'() {
        def value = TypeUse.nonNull(Mock(TypeMirror))
        def setter = TestMembers.method('setName', target, [TestMembers.parameter('name', value)])

        when:
        def shape = subject.shape(target, element, ctx)

        then:
        1 * ctx.members(target) >> Stream.of(setter)
        1 * subject._
        0 * _

        expect:
        shape.order == Shape.SETTERS
        shape.properties == [Property.optional('name', value)]
        shape.refusal.empty
    }

    def 'a constructor without parameters counts: #reason'() {
        when:
        def found = subject.hasNoArgConstructor(target, ctx)

        then:
        1 * ctx.members(target) >> Stream.of(member.call(target))
        1 * subject._
        0 * _

        expect:
        found == result

        where:
        reason            | member                                                                                  | result
        'it is one'       | { TypeUse it -> TestMembers.constructor(it) }                                           | true
        'it has one'      | { TypeUse it -> TestMembers.constructor(it, [TestMembers.parameter('x', it)]) }         | false
        'it is a method'  | { TypeUse it -> TestMembers.method('make', it) }                                        | false
    }
}
