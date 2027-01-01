package io.github.joke.percolate.builtins.assembly

import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.construction.Shape
import io.github.joke.percolate.spi.Weights
import javax.lang.model.element.Element
import javax.lang.model.element.Modifier
import java.util.stream.Stream

/** What every builder convention shares: the gates of the shape, its properties and its one step. */
@Tag('unit')
class BuilderAssemblySpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement targetElement = Mock()
    TypeElement builderElement = Mock()
    TypeMirror targetType = Mock()
    TypeMirror builderType = Mock()
    TypeUse target = TypeUse.nonNull(targetType)
    TypeUse opened = TypeUse.nonNull(builderType)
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

    def 'a method gives a class if its erasure fits the erasure of that class: #fits'() {
        TypeMirror result = Mock()
        def erasedResult = TypeUse.nonNull(Mock(TypeMirror, name: 'erasedResult'))
        def erasedBuilder = TypeUse.nonNull(Mock(TypeMirror, name: 'erasedBuilder'))

        when:
        def returns = builder.returns(TestMembers.method('a', TypeUse.nonNull(result)), opened, ctx)

        then:
        1 * ctx.erasure(TypeUse.nonNull(result)) >> erasedResult
        1 * ctx.erasure(opened) >> erasedBuilder
        1 * ctx.isAssignableType(erasedResult, erasedBuilder) >> fits
        1 * builder._
        0 * _

        expect:
        returns == fits

        where:
        fits << [true, false]
    }

    def 'the methods without a parameter of a name are those of the members'() {
        def wanted = TestMembers.method('build', target)
        def other = TestMembers.method('other', target)
        def with = TestMembers.method('build', target, [TestMembers.parameter('x', target)])
        def field = TestMembers.field('build', target)

        when:
        def found = builder.noArgMethods(opened, 'build', ctx).toList()

        then:
        1 * ctx.members(opened) >> Stream.of(other, with, field, wanted)
        1 * builder._
        0 * _

        expect:
        found == [wanted]
    }

    def 'a builder has a build method if one gives the target: #gives'() {
        def build = TestMembers.method('build', target)

        when:
        def found = builder.hasBuild(opened, target, ctx)

        then:
        1 * builder.noArgMethods(opened, 'build', ctx) >> Stream.of(build)
        1 * builder.returns(build, target, ctx) >> gives
        1 * builder._
        0 * _

        expect:
        found == gives

        where:
        gives << [true, false]
    }

    def 'a property that is extra is not demanded, and keeps the other types that it accepts'() {
        def number = TypeUse.nonNull(Mock(TypeMirror))
        def setters = [setter('name', target), setter('name', number)]

        when:
        def property = builder.builderProperty('name', setters, extras as Set)

        then:
        1 * builder._
        0 * _

        expect:
        property.demanded == demanded
        property.types() == [target, number]
        Subjects.resolve(property.subject, Mock(Element)).element.is(setters[0].element)

        where:
        extras   | demanded
        []       | true
        ['name'] | false
    }

    def 'the factory of the target wins over one that it inherits'() {
        def inherited = TestMembers.method('builder', opened, [], [Modifier.STATIC], true)
        def own = TestMembers.method('builder', opened, [], [Modifier.STATIC])

        when:
        def found = builder.staticFactoryBuilder(target, 'builder', ctx)

        then:
        1 * builder.noArgMethods(target, 'builder', ctx) >> Stream.of(inherited, own)
        1 * builder.builderOf(own, target, ctx) >> Optional.of(opened)
        1 * builder._
        0 * _

        expect:
        found == Optional.of(opened)
    }

    def 'a factory that is not static opens no builder'() {
        when:
        def found = builder.staticFactoryBuilder(target, 'builder', ctx)

        then:
        1 * builder.noArgMethods(target, 'builder', ctx) >> Stream.of(TestMembers.method('builder', opened))
        1 * builder._
        0 * _

        expect:
        found.empty
    }

    def 'the builder of a factory is its result if the factory or the target has no type variable'() {
        def factory = TestMembers.factory('builder', opened, [TypeUse.nonNull(Mock(TypeMirror))])

        when:
        def found = builder.builderOf(factory, target, ctx)

        then:
        1 * builder._
        0 * _

        expect:
        found == Optional.of(opened)
    }

    def 'a factory without a type variable gives its result for a generic target too'() {
        def factory = TestMembers.factory('builder', opened, [])
        def generic = TypeUse.nonNull(targetType, TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def result = builder.builderOf(factory, generic, ctx)

        then:
        1 * builder._
        0 * _

        expect:
        result == Optional.of(opened)
    }

    def 'the type variables of a factory get the type arguments of the target, and a different number gives none'() {
        def variables = (1..count).collect { TypeUse.nonNull(Mock(TypeMirror)) }
        def factory = TestMembers.factory('builder', opened, variables)
        def generic = TypeUse.nonNull(targetType, TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def result = builder.builderOf(factory, generic, ctx)

        then:
        asked * ctx.isDeclared(opened) >> true
        asked * builder.substituted(opened, variables, generic, ctx) >> target
        1 * builder._
        0 * _

        expect:
        result.present == (asked == 1)

        where:
        count | asked
        1     | 1
        2     | 0
    }

    def 'a substituted builder is the declared type with the arguments in the place of the variables'() {
        TypeMirror variable = Mock()
        TypeMirror argument = Mock()
        TypeMirror made = Mock()
        def declared = TypeUse.nonNull(builderType, TypeUse.nonNull(variable))
        def use = TypeUse.nullable(argument)
        def variables = [TypeUse.nonNull(Mock(TypeMirror))]

        when:
        def result = builder.substituted(declared, variables, target, ctx)

        then:
        1 * builder.argumentOf(TypeUse.nonNull(variable), variables, target, ctx) >> use
        1 * ctx.withArguments(declared, use) >> TypeUse.nullable(made, use)
        1 * builder._
        0 * _

        expect:
        result == TypeUse.nonNull(made, use)
    }

    def 'the argument for a variable of the factory is the one of the target at its place: #same'() {
        def first = TypeUse.nonNull(Mock(TypeMirror, name: 'first'))
        def second = TypeUse.nonNull(Mock(TypeMirror, name: 'second'))
        TypeMirror variable = Mock()
        def replaced = TypeUse.nonNull(Mock(TypeMirror))
        def generic = TypeUse.nonNull(targetType, TypeUse.nonNull(Mock(TypeMirror)), replaced)
        def argument = TypeUse.nonNull(variable)

        when:
        def result = builder.argumentOf(argument, [first, second], generic, ctx)

        then:
        1 * ctx.isSameType(first, argument) >> false
        1 * ctx.isSameType(second, argument) >> same
        1 * builder._
        0 * _

        expect:
        result.is(same ? replaced : argument)

        where:
        same << [true, false]
    }

    def 'a type that is not declared has no shape'() {
        when:
        def shapes = builder.constructions(target, ctx).toList()

        then:
        1 * ctx.asTypeElement(target) >> Optional.empty()
        1 * builder._
        0 * _

        expect:
        shapes.empty
    }

    def 'the shape of a declared type is the one of its builder'() {
        def shape = Shape.refused(Shape.BUILDER, 'x')

        when:
        def shapes = builder.constructions(target, ctx).toList()

        then:
        1 * ctx.asTypeElement(target) >> Optional.of(targetElement)
        1 * builder.shapeOf(target, targetElement, ctx) >> Optional.of(shape)
        1 * builder._
        0 * _

        expect:
        shapes == [shape]
    }

    def 'a builder with a build method gives the shape of its setters'() {
        def setter = setter('name', target)
        def shape = Shape.refused(Shape.BUILDER, 'x')

        when:
        def found = builder.shapeOf(target, targetElement, ctx)

        then:
        1 * builder.builderFor(target, targetElement, ctx) >> Optional.of(opened)
        1 * builder.hasBuild(opened, target, ctx) >> true
        1 * builder.setters(opened, ctx) >> [setter]
        1 * builder.shapeWith(target, targetElement, opened, [setter], ctx) >> Optional.of(shape)
        1 * builder._
        0 * _

        expect:
        found == Optional.of(shape)
    }

    def 'a builder without a build method gives no shape'() {
        when:
        def found = builder.shapeOf(target, targetElement, ctx)

        then:
        1 * builder.builderFor(target, targetElement, ctx) >> Optional.of(opened)
        1 * builder.hasBuild(opened, target, ctx) >> false
        1 * builder._
        0 * _

        expect:
        found.empty
    }

    def 'each method of the builder is one optional property, and the assembly is the rule for the supplied ones'() {
        def setter = setter('name', target)
        def property = Property.optional('name', target)
        def rule = Rule.of(Rule.Kind.BUILD, 'x', 1, { CodeBlock.of('x') }, [])

        SpyStatic(ExtraMethods)

        when:
        def shape = builder.shapeWith(target, targetElement, opened, [setter], ctx).get()
        def built = shape.rule([property])

        then:
        1 * builder.follows(['name']) >> true
        1 * builder.property('name') >> Optional.of('name')
        1 * ExtraMethods.of(target, opened, ['name'] as Set, ctx) >> ([] as Set)
        1 * builder.builderProperty('name', [setter], [] as Set) >> property
        1 * builder.rank() >> 2
        1 * builder.rule(target, targetElement, opened, [name: [setter]], [property]) >> rule
        1 * builder._
        0 * _

        expect:
        shape.order == Shape.BUILDER + 2
        shape.properties == [property]
        shape.refusal.empty
        built.is(rule)
    }

    def 'a builder whose methods do not follow the convention gives no shape'() {
        when:
        def shape = builder.shapeWith(target, targetElement, opened, [setter('withName', target)], ctx)

        then:
        1 * builder.follows(['withName']) >> false
        1 * builder._
        0 * _

        expect:
        shape.empty
    }

    def 'the setters are the methods with one argument that return the builder, without the helpers of Lombok'() {
        def fluent = setter('name', target)
        def other = setter('other', target)
        def helper = setter('$fillValuesFrom', target)
        def none = TestMembers.method('none', opened)

        when:
        def setters = builder.setters(opened, ctx)

        then:
        1 * ctx.members(opened) >> Stream.of(fluent, other, helper, none)
        1 * builder.returns(fluent, opened, ctx) >> true
        1 * builder.returns(other, opened, ctx) >> false
        1 * builder._
        0 * _

        expect:
        setters == [fluent]
    }

    def 'the rule has a member premise for each supplied property, and calls the setter of its type'() {
        def number = TypeUse.nonNull(Mock(TypeMirror))
        def byProperty = [name: [setter('setName', target)], age: [setter('setAge', target), setter('setYears', number)]]
        def supplied = [Property.optional('age', number), Property.optional('name', target)]
        def premises = [Premise.member('age', number), Premise.member('name', target)]
        Codegen codegen = Mock()

        when:
        def rule = builder.rule(target, targetElement, opened, byProperty, supplied)

        then:
        1 * builder.label(targetElement, opened, premises) >> 'label'
        1 * builder.buildCodegen(target, targetElement, opened, ['setYears', 'setName'], ['age', 'name']) >> codegen
        1 * builder._
        0 * _

        expect:
        rule.kind == Rule.Kind.BUILD
        rule.label == 'label'
        rule.weight == Weights.STEP
        rule.codegen.is(codegen)
        rule.premises == premises
    }

    def 'the label names the opener and the types of the premises'() {
        TypeMirror string = Mock()
        TypeMirror number = Mock()

        when:
        def label = builder.label(
                targetElement,
                opened,
                [Premise.member('name', TypeUse.nonNull(string)), Premise.member('age', TypeUse.nonNull(number))])

        then:
        1 * string.toString() >> 'java.lang.String'
        1 * string.kind
        1 * number.toString() >> 'int'
        1 * number.kind
        1 * builder.labelHead(targetElement, opened) >> 'Person.builder'
        1 * builder._
        0 * _

        expect:
        label == 'Person.builder(java.lang.String, int).build()'
    }

    def 'the code is one chain of the opener, the setters and build'() {
        CodeContext inputs = Mock()

        when:
        def code = builder
                .buildCodegen(target, targetElement, opened, ['setName', 'setAge'], ['name', 'age'])
                .render(inputs)

        then:
        1 * builder.entryCall(target, targetElement, opened) >> CodeBlock.of('open()')
        1 * inputs.value('name') >> CodeBlock.of('n')
        1 * inputs.value('age') >> CodeBlock.of('a')
        1 * builder.renderChain(target, targetElement, opened, ['setName', 'setAge'], ['name', 'age'], inputs) >> {
            callRealMethod()
        }
        1 * builder._
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == 'open().setName(n).setAge(a).build()\n'
    }

    def 'the factory of a target without type arguments needs none'() {
        expect:
        new FluentBuilder().factoryCall(target, TestMembers.classElement('test', 'Person'), 'builder').toString() ==
                'test.Person.builder()'
    }

    def 'the factory of a generic target states its type arguments'() {
        def generic = TypeUse.nonNull(targetType, TypeUse.nonNull(TestMembers.declaredType('java.lang', 'String')))

        expect:
        new FluentBuilder().factoryCall(generic, TestMembers.classElement('test', 'Box'), 'builder').toString() ==
                'test.Box.<java.lang.String>builder()'
    }

    def 'a prefixed name gives the property without the prefix'() {
        expect:
        new FluentBuilder().prefixed('with', 'withName') == Optional.of('name')
    }

    def 'says why a type does not have the form'() {
        when:
        def reason = builder.unavailable(target, ctx)

        then:
        1 * builder._
        0 * _

        expect:
        reason == Optional.of('it has no builder')
    }

    private setter(final String name, final TypeUse accepted) {
        TestMembers.method(name, opened, [TestMembers.parameter('value', accepted)])
    }
}
