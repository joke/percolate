package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Shape
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Modifier
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** The form of a JavaBean. */
@Tag('unit')
class SetterAssemblySpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    TypeMirror targetType = Mock()
    SetterAssembly subject = Spy()

    def 'a class that is instantiable and has a constructor without parameters has this form'() {
        def shape = Shape.refused(Shape.SETTERS, 'x')

        when:
        def shapes = subject.shapes(TypeUse.nonNull(targetType), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(element)
        1 * subject.isInstantiable(element) >> true
        1 * subject.hasNoArgConstructor(element, ctx) >> true
        1 * subject.shape(TypeUse.nonNull(targetType), element, ctx) >> shape
        1 * subject.shapes(TypeUse.nonNull(targetType), ctx)
        0 * _

        expect:
        shapes == [shape]
    }

    def 'a class does not have this form if instantiable is #instantiable and a constructor exists: #constructor'() {
        when:
        def shapes = subject.shapes(TypeUse.nonNull(targetType), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(element)
        1 * subject.isInstantiable(element) >> instantiable
        (instantiable ? 1 : 0) * subject.hasNoArgConstructor(element, ctx) >> constructor
        1 * subject.shapes(TypeUse.nonNull(targetType), ctx)
        0 * _

        expect:
        shapes.empty

        where:
        instantiable | constructor
        false        | true
        true         | false
    }

    def 'the shape has one optional property for each setter'() {
        when:
        def shape = subject.shape(TypeUse.nonNull(targetType), element, ctx)

        then:
        1 * ctx.membersOf(element) >> Stream.empty()
        1 * subject.shape(TypeUse.nonNull(targetType), element, ctx)
        0 * _

        expect:
        shape.order == Shape.SETTERS
        shape.properties.empty
        shape.refusal.empty
    }

    def '#kind with #modifiers can be instantiated: #result'() {
        when:
        def instantiable = subject.isInstantiable(element)

        then:
        _ * element.kind >> kind
        _ * element.modifiers >> (modifiers as Set)
        1 * subject.isInstantiable(element)
        0 * _

        expect:
        instantiable == result

        where:
        kind                  | modifiers           || result
        ElementKind.CLASS     | []                  || true
        ElementKind.CLASS     | [Modifier.ABSTRACT] || false
        ElementKind.INTERFACE | []                  || false
    }

    def 'a constructor without parameters that is not private counts: private #hidden, parameters #count gives #result'() {
        ExecutableElement constructor = Mock()

        when:
        def found = subject.hasNoArgConstructor(element, ctx)

        then:
        1 * ctx.membersOf(element) >> Stream.of(constructor)
        1 * ctx.isConstructor(constructor) >> true
        1 * ctx.isPrivate(constructor) >> hidden
        _ * constructor.parameters >> (count == 0 ? [] : [Mock(VariableElement)])
        1 * subject.hasNoArgConstructor(element, ctx)
        0 * _

        expect:
        found == result

        where:
        hidden | count || result
        false  | 0     || true
        true   | 0     || false
        false  | 1     || false
    }

    def 'a method is no constructor'() {
        ExecutableElement method = Mock()

        when:
        def found = subject.hasNoArgConstructor(element, ctx)

        then:
        1 * ctx.membersOf(element) >> Stream.of(method)
        1 * ctx.isConstructor(method) >> false
        1 * subject.hasNoArgConstructor(element, ctx)
        0 * _

        expect:
        !found
    }
}
