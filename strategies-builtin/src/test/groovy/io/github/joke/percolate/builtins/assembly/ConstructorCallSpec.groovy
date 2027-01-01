package io.github.joke.percolate.builtins.assembly

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Element
import javax.lang.model.element.VariableElement
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag
import io.github.joke.percolate.spi.type.Member
import io.github.joke.percolate.spi.construction.Shape
import javax.lang.model.element.ElementKind
import javax.lang.model.element.Modifier
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** The forms of a record and of a class with one constructor that has parameters. */
@Tag('unit')
class ConstructorCallSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    TypeMirror targetType = Mock()
    TypeUse target = TypeUse.nonNull(targetType)
    ConstructorCall subject = Spy()

    def 'a type that is not declared has no shape'() {
        when:
        def shapes = subject.constructions(target, ctx).toList()

        then:
        1 * ctx.asTypeElement(target) >> Optional.empty()
        1 * subject._
        0 * _

        expect:
        shapes.empty
    }

    def 'the shape of a declared type is the one of its class'() {
        def shape = Shape.refused(Shape.RECORD, 'x')

        when:
        def shapes = subject.constructions(target, ctx).toList()

        then:
        1 * ctx.asTypeElement(target) >> Optional.of(element)
        1 * subject.shapeOf(target, element, ctx) >> Optional.of(shape)
        1 * subject._
        0 * _

        expect:
        shapes == [shape]
    }

    def 'a record has the form of its canonical constructor, without setters'() {
        def constructor = TestMembers.constructor(target)
        def shape = Shape.refused(Shape.RECORD, 'x')

        when:
        def found = subject.shapeOf(target, element, ctx)

        then:
        1 * subject.isRecord(element) >> true
        1 * subject.canonical(target, ctx) >> Optional.of(constructor)
        1 * subject.shape(Shape.RECORD, target, element, constructor, [:], ctx) >> shape
        1 * subject._
        0 * _

        expect:
        found == Optional.of(shape)
    }

    def 'a class has the form of its constructors'() {
        def constructor = TestMembers.constructor(target)
        def shape = Shape.refused(Shape.CONSTRUCTOR, 'x')

        when:
        def found = subject.shapeOf(target, element, ctx)

        then:
        1 * subject.isRecord(element) >> false
        1 * element.kind >> ElementKind.CLASS
        1 * subject.constructors(target, ctx) >> [constructor]
        1 * subject.classShape(target, element, [constructor], ctx) >> Optional.of(shape)
        1 * subject._
        0 * _

        expect:
        found == Optional.of(shape)
    }

    def 'an interface has no form of a constructor'() {
        when:
        def found = subject.shapeOf(target, element, ctx)

        then:
        1 * subject.isRecord(element) >> false
        1 * element.kind >> ElementKind.INTERFACE
        1 * subject._
        0 * _

        expect:
        found.empty
    }

    def 'a record is known by the name of its kind'() {
        when:
        def record = subject.isRecord(element)

        then:
        1 * element.kind >> ElementKind.CLASS
        1 * subject._
        0 * _

        expect:
        !record
    }

    def 'the kind RECORD is a record'() {
        when:
        def record = subject.isRecord(element)

        then:
        1 * element.kind >> ElementKind.valueOf('RECORD')
        1 * subject._
        0 * _

        expect:
        record
    }

    def 'a class with a constructor without parameters is left to the form of a bean'() {
        when:
        def found = subject.classShape(target, element, [constructor(target), constructor()], ctx)

        then:
        1 * subject._
        0 * _

        expect:
        found.empty
    }

    def 'two constructors with parameters are refused'() {
        def first = constructor(target)
        def second = constructor(target, target)

        when:
        def found = subject.classShape(target, element, [first, second], ctx)

        then:
        1 * subject.tooMany(element, [first, second]) >> 'too many'
        1 * subject._
        0 * _

        expect:
        found.get().order == Shape.CONSTRUCTOR
        found.get().refusal == Optional.of('too many')
    }

    def 'the only constructor gives a shape with the setters of the class'() {
        def only = constructor(target)
        def shape = Shape.refused(Shape.CONSTRUCTOR, 'x')

        when:
        def found = subject.classShape(target, element, [only], ctx)

        then:
        1 * ctx.members(target) >> Stream.empty()
        1 * subject.shape(Shape.CONSTRUCTOR, target, element, only, [:], ctx) >> shape
        1 * subject._
        0 * _

        expect:
        found == Optional.of(shape)
    }

    def 'a class without a constructor has no shape'() {
        when:
        def found = subject.classShape(target, element, [], ctx)

        then:
        1 * subject._
        0 * _

        expect:
        found.empty
    }

    def 'the constructors are the constructors among the members'() {
        def constructor = TestMembers.constructor(target)

        when:
        def found = subject.constructors(target, ctx)

        then:
        1 * ctx.members(target) >> Stream.of(constructor, TestMembers.method('make', target))
        1 * subject._
        0 * _

        expect:
        found == [constructor]
    }

    def 'the canonical constructor has the types of the instance fields in their order'() {
        def first = TypeUse.nonNull(Mock(TypeMirror, name: 'first'))
        def second = TypeUse.nonNull(Mock(TypeMirror, name: 'second'))
        def shorter = constructor(first)
        def swapped = constructor(second, first)
        def longer = constructor(first, second, first)
        def canonical = constructor(first, second)
        def members = [TestMembers.field('a', first), TestMembers.field('b', second),
                       TestMembers.field('C', first, [Modifier.STATIC]), TestMembers.method('a', first)]

        when:
        def found = subject.canonical(target, ctx)

        then:
        1 * ctx.everyMember(target) >> members.stream()
        1 * subject.constructors(target, ctx) >> [shorter, swapped, longer, canonical]
        _ * ctx.isSameType(first, first) >> true
        _ * ctx.isSameType(second, second) >> true
        _ * ctx.isSameType(second, first) >> false
        1 * subject._
        0 * _

        expect:
        found.get().is(canonical)
    }

    def 'a constructor with fewer or more parameters than the record has components is not canonical'() {
        def only = TypeUse.nonNull(Mock(TypeMirror))
        def canonical = constructor(only)
        ConstructorCall plain = new ConstructorCall()

        when:
        def found = plain.canonical(target, ctx)

        then:
        1 * ctx.everyMember(target) >> Stream.of(TestMembers.field('a', only))
        1 * ctx.members(target) >> Stream.of(constructor(), constructor(only, only), canonical)
        _ * ctx.isSameType(only, only) >> true
        0 * _

        expect:
        found.get().is(canonical)
    }

    def 'each parameter of the constructor is a required property'() {
        def only = TestMembers.constructor(target, [TestMembers.parameter('id', target)])

        when:
        def shape = subject.shape(Shape.CONSTRUCTOR, target, element, only, [:], ctx)

        then:
        1 * subject.parameter(only, 0) >> Property.required('id', target)
        1 * subject._
        0 * _

        expect:
        shape.order == Shape.CONSTRUCTOR
        shape.properties == [Property.required('id', target)]
        shape.refusal.empty
    }

    def 'a parameter of a constructor names its declaration, if it has one'() {
        def only = TestMembers.constructor(target, [TestMembers.parameter('id', target)])
        VariableElement declared = Mock()

        when:
        def property = subject.parameter(only, 0)

        then:
        1 * subject.declaration(only, 0) >> Optional.of(declared)
        1 * subject._
        0 * _

        expect:
        property == Property.required('id', target)
        Subjects.resolve(property.subject, Mock(Element)).element.is(declared)
    }

    def 'the declaration of a parameter is the one of the constructor at its place'() {
        ExecutableElement element = Mock()
        VariableElement first = Mock()
        VariableElement second = Mock()
        def only = new Member(Member.Kind.CONSTRUCTOR, 'C', target, [], [], [] as Set, false, element)
        ConstructorCall plain = new ConstructorCall()

        when:
        def declaration = plain.declaration(only, 1)

        then:
        1 * element.parameters >> [first, second]
        0 * _

        expect:
        declaration == Optional.of(second)
    }

    def 'a constructor without an element has no declaration to name'() {
        def only = TestMembers.constructor(target, [TestMembers.parameter('id', target)])
        ConstructorCall plain = new ConstructorCall()

        when:
        def declaration = plain.declaration(only, 0)

        then:
        0 * _

        expect:
        declaration == Optional.empty()
    }

    def 'the refusal names each constructor with its parameter types'() {
        def string = TypeUse.nonNull([toString: { 'String' }] as TypeMirror)
        def number = TypeUse.nonNull([toString: { 'int' }] as TypeMirror)

        when:
        def text = subject.tooMany(element, [constructor(string), constructor(string, number)])

        then:
        1 * element.simpleName >> TestMembers.simpleName('Order')
        1 * subject._
        0 * _

        expect:
        text == 'Order has more than one constructor: Order(String) and Order(String, int). ' +
                'Add a method of your own that creates it'
    }

    def 'says why a type does not have the form'() {
        when:
        def reason = subject.unavailable(target, ctx)

        then:
        1 * subject._
        0 * _

        expect:
        reason == Optional.of('it is no record and has no accessible constructor')
    }

    private Member constructor(final TypeUse... types) {
        TestMembers.constructor(target, types.collect { TestMembers.parameter('p', it) })
    }
}
