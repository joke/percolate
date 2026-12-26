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

    def 'a method that returns a different type is not a setter'() {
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
        1 * builder._
        0 * _

        expect:
        !returns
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

        when:
        def shape = builder.shapeWith(targetElement, builderElement, [setter], ctx).get()
        def built = shape.rule(['name'])

        then:
        1 * builder.follows(['name']) >> true
        1 * builder.byProperty([setter]) >> [name: setter]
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

    def 'the setters are the methods with one argument that return the builder'() {
        Element member = Mock()
        ExecutableElement fluent = Mock()
        ExecutableElement other = Mock()

        when:
        def setters = builder.setters(builderElement, ctx)

        then:
        1 * ctx.membersOf(builderElement) >> Stream.of(fluent, other, member)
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
