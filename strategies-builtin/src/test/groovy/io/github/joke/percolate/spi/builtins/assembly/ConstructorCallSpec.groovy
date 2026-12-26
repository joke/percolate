package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Shape
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Modifier
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** The forms of a record and of a class with one constructor that has parameters. */
@Tag('unit')
class ConstructorCallSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    TypeMirror targetType = Mock()
    ConstructorCall subject = Spy()

    def 'a type that is not declared has no shape'() {
        when:
        def shapes = subject.shapes(TypeUse.nonNull(targetType), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.empty()
        1 * subject.shapes(TypeUse.nonNull(targetType), ctx)
        0 * _

        expect:
        shapes.empty
    }

    def 'the shape of a declared type is the one of its class'() {
        def shape = Shape.refused(Shape.RECORD, 'x')

        when:
        def shapes = subject.shapes(TypeUse.nonNull(targetType), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(element)
        1 * subject.shapeOf(TypeUse.nonNull(targetType), element, ctx) >> Optional.of(shape)
        1 * subject.shapes(TypeUse.nonNull(targetType), ctx)
        0 * _

        expect:
        shapes == [shape]
    }

    def 'a record has the form of its canonical constructor, without setters'() {
        ExecutableElement constructor = Mock()
        def shape = Shape.refused(Shape.RECORD, 'x')
        def target = TypeUse.nonNull(targetType)

        when:
        def found = subject.shapeOf(target, element, ctx)

        then:
        1 * subject.isRecord(element) >> true
        1 * subject.canonical(element, ctx) >> Optional.of(constructor)
        1 * subject.shape(Shape.RECORD, target, element, constructor, [:], ctx) >> shape
        1 * subject.shapeOf(target, element, ctx)
        0 * _

        expect:
        found == Optional.of(shape)
    }

    def 'a class that can be instantiated has the form of its constructors'() {
        ExecutableElement constructor = Mock()
        def shape = Shape.refused(Shape.CONSTRUCTOR, 'x')
        def target = TypeUse.nonNull(targetType)

        when:
        def found = subject.shapeOf(target, element, ctx)

        then:
        1 * subject.isRecord(element) >> false
        1 * subject.isInstantiable(element) >> true
        1 * subject.constructors(element, ctx) >> [constructor]
        1 * subject.classShape(target, element, [constructor], ctx) >> Optional.of(shape)
        1 * subject.shapeOf(target, element, ctx)
        0 * _

        expect:
        found == Optional.of(shape)
    }

    def 'an abstract class or an interface has no form of a constructor'() {
        def target = TypeUse.nonNull(targetType)

        when:
        def found = subject.shapeOf(target, element, ctx)

        then:
        1 * subject.isRecord(element) >> false
        1 * subject.isInstantiable(element) >> false
        1 * subject.shapeOf(target, element, ctx)
        0 * _

        expect:
        found.empty
    }

    def 'a record is known by the name of its kind'() {
        ElementKind kind = ElementKind.CLASS

        when:
        def record = subject.isRecord(element)

        then:
        1 * element.kind >> kind
        1 * subject.isRecord(element)
        0 * _

        expect:
        !record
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

    def 'a class with a constructor without parameters is left to the form of a bean'() {
        ExecutableElement none = Mock()
        ExecutableElement one = Mock()

        when:
        def found = subject.classShape(TypeUse.nonNull(targetType), element, [one, none], ctx)

        then:
        1 * one.parameters >> [Mock(VariableElement)]
        1 * none.parameters >> []
        1 * subject.classShape(TypeUse.nonNull(targetType), element, [one, none], ctx)
        0 * _

        expect:
        found.empty
    }

    def 'two constructors with parameters are refused'() {
        ExecutableElement first = Stub { getParameters() >> [Mock(VariableElement)] }
        ExecutableElement second = Stub { getParameters() >> [Mock(VariableElement)] }

        when:
        def found = subject.classShape(TypeUse.nonNull(targetType), element, [first, second], ctx)

        then:
        1 * subject.tooMany(element, [first, second]) >> 'too many'
        1 * subject.classShape(TypeUse.nonNull(targetType), element, [first, second], ctx)
        0 * _

        expect:
        found.get().order == Shape.CONSTRUCTOR
        found.get().refusal == Optional.of('too many')
    }

    def 'the only constructor gives a shape with the setters of the class'() {
        ExecutableElement constructor = Stub { getParameters() >> [Mock(VariableElement)] }
        ExecutableElement setter = Mock()
        def shape = Shape.refused(Shape.CONSTRUCTOR, 'x')
        def target = TypeUse.nonNull(targetType)

        when:
        def found = subject.classShape(target, element, [constructor], ctx)

        then:
        1 * ctx.membersOf(element) >> Stream.empty()
        1 * subject.shape(Shape.CONSTRUCTOR, target, element, constructor, [:], ctx) >> shape
        1 * subject.classShape(target, element, [constructor], ctx)
        0 * _

        expect:
        found == Optional.of(shape)
    }

    def 'a class without a constructor has no shape'() {
        when:
        def found = subject.classShape(TypeUse.nonNull(targetType), element, [], ctx)

        then:
        1 * subject.classShape(TypeUse.nonNull(targetType), element, [], ctx)
        0 * _

        expect:
        found.empty
    }

    def 'the constructors are those that are not private'() {
        ExecutableElement open = Mock()
        ExecutableElement hidden = Mock()
        ExecutableElement method = Mock()

        when:
        def found = subject.constructors(element, ctx)

        then:
        1 * ctx.membersOf(element) >> Stream.of(open, hidden, method)
        1 * ctx.isConstructor(open) >> true
        1 * ctx.isPrivate(open) >> false
        1 * ctx.isConstructor(hidden) >> true
        1 * ctx.isPrivate(hidden) >> true
        1 * ctx.isConstructor(method) >> false
        1 * subject.constructors(element, ctx)
        0 * _

        expect:
        found == [open]
    }

    def 'the canonical constructor has the types of the instance fields in their order'() {
        TypeMirror first = Mock()
        TypeMirror second = Mock()
        VariableElement firstField = Stub { asType() >> first }
        VariableElement secondField = Stub { asType() >> second }
        VariableElement constant = Mock()
        ExecutableElement shorter = Stub { getParameters() >> [Stub(VariableElement) { asType() >> first }] }
        ExecutableElement swapped = Stub {
            getParameters() >> [Stub(VariableElement) { asType() >> second }, Stub(VariableElement) { asType() >> first }]
        }
        ExecutableElement canonical = Stub {
            getParameters() >> [Stub(VariableElement) { asType() >> first }, Stub(VariableElement) { asType() >> second }]
        }

        when:
        def found = subject.canonical(element, ctx)

        then:
        2 * ctx.membersOf(element) >> { Stream.of(firstField, secondField, constant, shorter, swapped, canonical) }
        _ * ctx.isField(firstField) >> true
        _ * ctx.isField(secondField) >> true
        _ * ctx.isField(constant) >> true
        1 * ctx.isStatic(firstField) >> false
        1 * ctx.isStatic(secondField) >> false
        1 * ctx.isStatic(constant) >> true
        3 * ctx.isField(_ as ExecutableElement) >> false
        3 * ctx.isConstructor(_ as ExecutableElement) >> true
        3 * ctx.isConstructor(_ as VariableElement) >> false
        _ * ctx.isSameType(_ as TypeMirror, _ as TypeMirror) >> { TypeMirror a, TypeMirror b -> a.is(b) }
        1 * subject.canonical(element, ctx)
        0 * _

        expect:
        found == Optional.of(canonical)
    }

    def 'each parameter of the constructor is a required property'() {
        TypeMirror type = Mock()
        VariableElement parameter = Stub {
            getSimpleName() >> nameOf('id')
            asType() >> type
        }
        ExecutableElement constructor = Stub { getParameters() >> [parameter] }

        when:
        def shape = subject.shape(Shape.CONSTRUCTOR, TypeUse.nonNull(targetType), element, constructor, [:], ctx)

        then:
        1 * ctx.typeUse(type, parameter) >> TypeUse.nonNull(type)
        1 * subject.shape(Shape.CONSTRUCTOR, TypeUse.nonNull(targetType), element, constructor, [:], ctx)
        0 * _

        expect:
        shape.order == Shape.CONSTRUCTOR
        shape.properties == [Property.required('id', TypeUse.nonNull(type))]
        shape.refusal.empty
    }

    def 'the refusal names each constructor with its parameter types'() {
        TypeMirror string = Stub { toString() >> 'String' }
        TypeMirror number = Stub { toString() >> 'int' }
        ExecutableElement first = Stub { getParameters() >> [Stub(VariableElement) { asType() >> string }] }
        ExecutableElement second = Stub {
            getParameters() >> [Stub(VariableElement) { asType() >> string }, Stub(VariableElement) { asType() >> number }]
        }

        when:
        def text = subject.tooMany(element, [first, second])

        then:
        1 * element.simpleName >> nameOf('Order')
        1 * subject.tooMany(element, [first, second])
        0 * _

        expect:
        text == 'Order has more than one constructor: Order(String) and Order(String, int). ' +
                'Add a method of your own that creates it'
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
