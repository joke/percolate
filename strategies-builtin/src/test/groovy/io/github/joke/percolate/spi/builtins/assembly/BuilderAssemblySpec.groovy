package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.Shape
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** What every builder convention shares: the gates of the shape, its properties and its one step. */
@Tag('unit')
class BuilderAssemblySpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement targetElement = Mock()
    TypeElement builderElement = Mock()
    TypeMirror targetType = Mock()
    FluentBuilder builder = Spy()

    def 'by default a method of a builder is the property of its own name'() {
        when:
        def property = builder.property('name')

        then:
        1 * builder._
        0 * _

        expect:
        property == Optional.of('name')
    }

    def 'a method that returns a different type is a setter only if that is its self type'() {
        ExecutableElement method = Mock()
        TypeMirror result = Mock()
        TypeMirror erased = Mock()
        TypeMirror builderType = Mock()
        TypeMirror builderErased = Mock()

        when:
        def returns = builder.returnsBuilder(method, builderElement, ctx)

        then:
        1 * method.returnType >> result
        1 * builderElement.asType() >> builderType
        1 * ctx.erasure(result) >> erased
        1 * ctx.erasure(builderType) >> builderErased
        1 * ctx.isAssignable(erased, builderErased) >> false
        1 * builder.returnsSelfType(method, builderElement, ctx) >> self
        1 * builder._
        0 * _

        expect:
        returns == self

        where:
        self << [true, false]
    }

    def 'a method that returns the builder needs no look at type variables'() {
        ExecutableElement method = Mock()
        TypeMirror result = Mock()
        TypeMirror builderType = Mock()

        when:
        def returns = builder.returnsBuilder(method, builderElement, ctx)

        then:
        1 * method.returnType >> result
        1 * builderElement.asType() >> builderType
        1 * ctx.erasure(result) >> result
        1 * ctx.erasure(builderType) >> builderType
        1 * ctx.isAssignable(result, builderType) >> true
        1 * builder._
        0 * _

        expect:
        returns
    }

    def 'a type variable stands for the builder if the builder is one and it is bounded by the declaring class'() {
        ExecutableElement method = Mock()
        TypeElement declaring = Mock()
        TypeMirror returned = Mock()
        TypeMirror bound = Mock()
        TypeMirror builderType = Mock()
        TypeMirror builderErased = Mock()
        TypeMirror declaringType = Mock()
        TypeMirror declaringErased = Mock()

        when:
        def self = builder.returnsSelfType(method, builderElement, ctx)

        then:
        1 * method.returnType >> returned
        1 * ctx.kind(returned) >> TypeKind.TYPEVAR
        1 * ctx.erasure(returned) >> bound
        1 * builderElement.asType() >> builderType
        1 * ctx.erasure(builderType) >> builderErased
        1 * ctx.isAssignable(builderErased, bound) >> isBuilder
        (isBuilder ? 1 : 0) * method.enclosingElement >> declaring
        (isBuilder ? 1 : 0) * declaring.asType() >> declaringType
        (isBuilder ? 1 : 0) * ctx.erasure(declaringType) >> declaringErased
        (isBuilder ? 1 : 0) * ctx.isAssignable(bound, declaringErased) >> isBounded
        1 * builder._
        0 * _

        expect:
        self == expected

        where:
        isBuilder | isBounded | expected
        true      | true      | true
        true      | false     | false
        false     | true      | false
    }

    def 'a return type that is no type variable is no self type'() {
        ExecutableElement method = Mock()
        TypeMirror returned = Mock()

        when:
        def self = builder.returnsSelfType(method, builderElement, ctx)

        then:
        1 * method.returnType >> returned
        1 * ctx.kind(returned) >> TypeKind.DECLARED
        1 * builder._
        0 * _

        expect:
        !self
    }

    def 'a property that is extra is not demanded'() {
        ExecutableElement setter = method('name')
        def type = TypeUse.nonNull(Mock(TypeMirror))

        SpyStatic(Setters)

        when:
        def property = builder.builderProperty('name', setter, extras as Set, ctx)

        then:
        1 * Setters.propertyOf('name', setter, ctx) >> Property.optional('name', type)
        1 * builder._
        0 * _

        expect:
        property == expected(type)

        where:
        extras   | expected
        []       | { TypeUse it -> Property.optional('name', it) }
        ['name'] | { TypeUse it -> Property.extra('name', it) }
    }

    def 'the factory of the target wins over one that it inherits'() {
        TypeElement base = Mock()
        ExecutableElement inherited = Mock()
        ExecutableElement own = Mock()
        TypeElement found = Mock()
        TypeMirror result = Mock()

        when:
        def factory = builder.staticFactoryBuilder(targetElement, 'builder', ctx)

        then:
        1 * ctx.membersOf(targetElement) >> Stream.of(inherited, own)
        1 * builder.noArgMethodNamed(inherited, 'builder', ctx) >> Optional.of(inherited)
        1 * builder.noArgMethodNamed(own, 'builder', ctx) >> Optional.of(own)
        1 * ctx.isStatic(inherited) >> true
        1 * ctx.isStatic(own) >> true
        _ * inherited.enclosingElement >> base
        _ * own.enclosingElement >> targetElement
        1 * own.returnType >> result
        1 * ctx.asTypeElement(result) >> Optional.of(found)
        1 * ctx.isPrivate(found) >> false
        1 * builder._
        0 * _

        expect:
        factory == Optional.of(found)
    }

    def 'the setter of a supplied name is the method of that name'() {
        ExecutableElement setter = method('setName')

        when:
        def found = builder.setterOf([name: setter], 'name')

        then:
        1 * builder._
        0 * _

        expect:
        found.is(setter)
    }

    def 'a supplied name without a method is a defect'() {
        when:
        builder.setterOf([:], 'missing')

        then:
        thrown(NullPointerException)
        1 * builder._
        0 * _
    }

    def 'a type that is not declared has no shape'() {
        when:
        def shapes = builder.shapes(TypeUse.nonNull(targetType), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.empty()
        1 * builder._
        0 * _

        expect:
        shapes.empty
    }

    def 'the shape of a declared type is the one of its builder'() {
        def shape = Shape.refused(Shape.BUILDER, 'x')

        when:
        def shapes = builder.shapes(TypeUse.nonNull(targetType), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * builder.shapeOf(targetType, targetElement, ctx) >> Optional.of(shape)
        1 * builder._
        0 * _

        expect:
        shapes == [shape]
    }

    def 'a builder with a build method gives the shape of its setters'() {
        ExecutableElement setter = Mock()
        def shape = Shape.refused(Shape.BUILDER, 'x')

        when:
        def found = builder.shapeOf(targetType, targetElement, ctx)

        then:
        1 * builder.builderFor(targetElement, ctx) >> Optional.of(builderElement)
        1 * builder.hasBuild(builderElement, targetType, ctx) >> true
        1 * builder.setters(builderElement, ctx) >> [setter]
        1 * builder.shapeWith(targetElement, builderElement, [setter], ctx) >> Optional.of(shape)
        1 * builder._
        0 * _

        expect:
        found == Optional.of(shape)
    }

    def 'a builder without a build method gives no shape'() {
        when:
        def found = builder.shapeOf(targetType, targetElement, ctx)

        then:
        1 * builder.builderFor(targetElement, ctx) >> Optional.of(builderElement)
        1 * builder.hasBuild(builderElement, targetType, ctx) >> false
        1 * builder._
        0 * _

        expect:
        found.empty
    }

    def 'each method of the builder is one optional property, and the assembly is the rule for the supplied ones'() {
        VariableElement parameter = Mock()
        def setter = [getSimpleName: { nameOf('name') }, getParameters: { [parameter] }] as ExecutableElement
        TypeMirror type = Mock()
        def rule = Rule.of(Rule.Kind.BUILD, 'x', 1, { CodeBlock.of('x') }, [])

        SpyStatic(ExtraMethods)

        when:
        def shape = builder.shapeWith(targetElement, builderElement, [setter], ctx).get()
        def built = shape.rule(['name'])

        then:
        1 * builder.follows(['name']) >> true
        1 * builder.byProperty([setter]) >> [name: setter]
        1 * ExtraMethods.of(targetElement, builderElement, ['name'] as Set, ctx) >> ([] as Set)
        1 * builder.builderProperty('name', setter, [] as Set, ctx) >> { callRealMethod() }
        1 * builder.rank() >> 2
        1 * parameter.asType() >> type
        1 * ctx.typeUse(type, parameter) >> TypeUse.nonNull(type)
        1 * builder.rule(targetElement, builderElement, [name: setter], ['name'], ctx) >> rule
        1 * builder._
        0 * _

        expect:
        shape.order == Shape.BUILDER + 2
        shape.properties == [Property.optional('name', TypeUse.nonNull(type))]
        shape.refusal.empty
        built.is(rule)
    }

    def 'a builder whose methods do not follow the convention gives no shape'() {
        ExecutableElement setter = method('withName')

        when:
        def shape = builder.shapeWith(targetElement, builderElement, [setter], ctx)

        then:
        1 * builder.follows(['withName']) >> false
        1 * builder._
        0 * _

        expect:
        shape.empty
    }

    def 'the setters are the methods with one argument that return the builder, without the helpers of Lombok'() {
        Element member = Mock()
        ExecutableElement fluent = Mock()
        ExecutableElement other = Mock()
        ExecutableElement helper = Mock()

        when:
        def setters = builder.setters(builderElement, ctx)

        then:
        1 * ctx.membersOf(builderElement) >> Stream.of(fluent, other, helper, member)
        1 * fluent.simpleName >> nameOf('name')
        1 * other.simpleName >> nameOf('other')
        1 * helper.simpleName >> nameOf('$fillValuesFrom')
        1 * ctx.isMethod(helper) >> true
        1 * ctx.isPrivate(helper) >> false
        1 * ctx.isStatic(helper) >> false
        1 * helper.parameters >> [Mock(VariableElement)]
        1 * ctx.isMethod(fluent) >> true
        1 * ctx.isPrivate(fluent) >> false
        1 * ctx.isStatic(fluent) >> false
        1 * fluent.parameters >> [Mock(VariableElement)]
        1 * builder.returnsBuilder(fluent, builderElement, ctx) >> true
        1 * ctx.isMethod(other) >> true
        1 * ctx.isPrivate(other) >> false
        1 * ctx.isStatic(other) >> false
        1 * other.parameters >> [Mock(VariableElement)]
        1 * builder.returnsBuilder(other, builderElement, ctx) >> false
        1 * ctx.isMethod(member) >> false
        1 * builder._
        0 * _

        expect:
        setters == [fluent]
    }

    def 'the first method of a property counts, and a method without a property is none'() {
        ExecutableElement first = method('first')
        ExecutableElement second = method('second')
        ExecutableElement none = method('none')

        when:
        def found = builder.byProperty([first, second, none])

        then:
        1 * builder.property('first') >> Optional.of('name')
        1 * builder.property('second') >> Optional.of('name')
        1 * builder.property('none') >> Optional.empty()
        1 * builder._
        0 * _

        expect:
        found == [name: first]
    }

    def 'the rule has a member premise for each supplied property, in the given order'() {
        ExecutableElement setName = method('setName')
        ExecutableElement setAge = method('setAge')
        def name = Premise.member('name', TypeUse.nonNull(Mock(TypeMirror)))
        def age = Premise.member('age', TypeUse.nonNull(Mock(TypeMirror)))
        OperationCodegen codegen = Mock()

        when:
        def rule = builder.rule(targetElement, builderElement, [name: setName, age: setAge], ['age', 'name'], ctx)

        then:
        1 * builder.setterOf([name: setName, age: setAge], 'age') >> setAge
        1 * builder.setterOf([name: setName, age: setAge], 'name') >> setName
        1 * builder.premise('age', setAge, ctx) >> age
        1 * builder.premise('name', setName, ctx) >> name
        1 * builder.label(targetElement, builderElement, [age, name]) >> 'label'
        1 * builder.buildCodegen(targetElement, builderElement, ['setAge', 'setName'], ['age', 'name']) >> codegen
        1 * builder._
        0 * _

        expect:
        rule.kind == Rule.Kind.BUILD
        rule.label == 'label'
        rule.weight == Weights.STEP
        rule.codegen.is(codegen)
        rule.premises == [age, name]
    }

    def 'the label names the opener and the types of the premises'() {
        TypeMirror string = Mock()
        TypeMirror number = Mock()

        when:
        def label = builder.label(
                targetElement,
                builderElement,
                [Premise.member('name', TypeUse.nonNull(string)), Premise.member('age', TypeUse.nonNull(number))])

        then:
        1 * string.toString() >> 'java.lang.String'
        1 * string.kind
        1 * number.toString() >> 'int'
        1 * number.kind
        1 * builder.labelHead(targetElement, builderElement) >> 'Person.builder'
        1 * builder._
        0 * _

        expect:
        label == 'Person.builder(java.lang.String, int).build()'
    }

    def 'the code is one chain of the opener, the setters and build'() {
        IncomingValues inputs = Mock()

        when:
        def code = builder
                .buildCodegen(targetElement, builderElement, ['setName', 'setAge'], ['name', 'age'])
                .render(inputs)

        then:
        1 * builder.entryCall(targetElement, builderElement) >> CodeBlock.of('open()')
        1 * inputs.byName('name') >> CodeBlock.of('n')
        1 * inputs.byName('age') >> CodeBlock.of('a')
        1 * builder.renderChain(targetElement, builderElement, ['setName', 'setAge'], ['name', 'age'], inputs) >> {
            callRealMethod()
        }
        1 * builder._
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == 'open().setName(n).setAge(a).build()\n'
    }

    def 'a prefixed name gives the property without the prefix'() {
        expect:
        new FluentBuilder().prefixed('with', 'withName') == Optional.of('name')
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private ExecutableElement method(final String name) {
        [getSimpleName: { nameOf(name) }] as ExecutableElement
    }
}
