package io.github.joke.percolate.builtins.accessor

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.Modifier
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** {@link GetterPathResolver} unit-tested mock-only over the members that the {@link ResolveCtx} query gives. */
@Tag('unit')
class GetterPathResolverSpec extends Specification {

    ResolveCtx ctx = Mock()
    GetterPathResolver getterPathResolver = new GetterPathResolver()
    TypeUse parent = TypeUse.nonNull(Mock(TypeMirror))
    TypeMirror returnType = Mock()
    TypeUse result = TypeUse.nonNull(returnType)

    def 'matches a getX accessor as a unary access with the type of the member'() {
        def getter = TestMembers.method('getName', result)

        when:
        def specs = getterPathResolver.accessors(parent, 'name', ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(
                TestMembers.method('getOther', TypeUse.nullable(returnType)), getter)
        0 * _

        expect:
        specs.size() == 1
        specs[0].codegen.form() == Codegen.Form.EXPRESSION
        specs[0].weight == Weights.STEP_GETTER
        specs[0].result == result
        specs[0].member.get().is(getter)
        Subjects.resolve(specs[0].subject, Mock(Element)).element.is(getter.element)
    }

    def 'reads the value with the nullness of the member'() {
        when:
        def specs = getterPathResolver.accessors(parent, 'name', ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(TestMembers.method('getName', TypeUse.nullable(returnType)))
        0 * _

        expect:
        specs[0].result.nullness == Nullability.NULLABLE
    }

    def 'matches an isX accessor for a boolean-returning method'() {
        when:
        def specs = getterPathResolver.accessors(parent, 'flag', ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(TestMembers.method('isFlag', result))
        1 * ctx.kind { it.type.is(returnType) } >> TypeKind.BOOLEAN
        0 * _

        expect:
        specs.size() == 1
        specs[0].result == result
        specs[0].weight == Weights.STEP_GETTER
    }

    // The segment and the listed name are not the reverse of each other: a path can write either case.
    def 'the segment #segment reads the getter #getter'() {
        def member = TestMembers.method(getter, result)

        when:
        def specs = getterPathResolver.accessors(parent, segment, ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(member)
        0 * _

        expect:
        specs*.label == ["${getter}()".toString()]

        where:
        segment       | getter
        'name'        | 'getName'
        'Name'        | 'getName'
        'XCoordinate' | 'getXCoordinate'
        'xCoordinate' | 'getXCoordinate'
    }

    def 'rejects parameterized overloads when no zero-arg getter exists'() {
        def overload = TestMembers.method('getName', result, [TestMembers.parameter('at', result)])

        when:
        def specs = getterPathResolver.accessors(parent, 'name', ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(overload)
        0 * _

        expect:
        specs.empty
    }

    def 'a static method is no getter'() {
        when:
        def specs = getterPathResolver.accessors(parent, 'name', ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(TestMembers.method('getName', result, [], [Modifier.STATIC]))
        0 * _

        expect:
        specs.empty
    }

    def 'a member that is a method without parameters is listed by the name of its property'() {
        when:
        def segment = getterPathResolver.segment(TestMembers.method('getName', result), ctx)

        then:
        0 * _

        expect:
        segment == Optional.of('name')
    }

    def 'only an instance method without parameters has a property: #reason'() {
        when:
        def segment = getterPathResolver.segment(member.call(result), ctx)

        then:
        0 * _

        expect:
        segment.empty

        where:
        reason        | member
        'a field'     | { TypeUse it -> TestMembers.field('getName', it) }
        'a parameter' | { TypeUse it -> TestMembers.method('getName', it, [TestMembers.parameter('at', it)]) }
        'static'      | { TypeUse it -> TestMembers.method('getName', it, [], [Modifier.STATIC]) }
    }

    def 'the getter #name of a #kind result is the property #property'() {
        when:
        def segment = getterPathResolver.segment(TestMembers.method(name, result), ctx)

        then:
        booleans * ctx.kind { it.type.is(returnType) } >> kind
        others * ctx.qualifiedName { it.type.is(returnType) } >> 'int'
        0 * _

        expect:
        segment == property

        where:
        name       | kind              | booleans | others | property
        'getName'  | TypeKind.DECLARED | 0        | 0      | Optional.of('name')
        'getURL'   | TypeKind.DECLARED | 0        | 0      | Optional.of('URL')
        'getX'     | TypeKind.DECLARED | 0        | 0      | Optional.of('x')
        'getXCoordinate' | TypeKind.DECLARED | 0  | 0      | Optional.of('XCoordinate')
        'issue'    | TypeKind.BOOLEAN  | 0        | 0      | Optional.empty()
        'isOpen'   | TypeKind.BOOLEAN  | 1        | 0      | Optional.of('open')
        'isNumber' | TypeKind.INT      | 1        | 1      | Optional.empty()
        'get'      | TypeKind.DECLARED | 0        | 0      | Optional.empty()
        'getaway'  | TypeKind.DECLARED | 0        | 0      | Optional.empty()
        'island'   | TypeKind.BOOLEAN  | 0        | 0      | Optional.empty()
        'name'     | TypeKind.DECLARED | 0        | 0      | Optional.empty()
        'setName'  | TypeKind.DECLARED | 0        | 0      | Optional.empty()
    }

    def 'a method matches by its getter name, or by its is name if it gives a boolean: #name'() {
        def method = TestMembers.method(name, result)

        when:
        def matched = getterPathResolver.matches(method, 'getFlag', 'isFlag', ctx)

        then:
        asked * ctx.kind { it.type.is(returnType) } >> kind
        others * ctx.qualifiedName { it.type.is(returnType) } >> 'java.lang.String'
        0 * _

        expect:
        matched == expected

        where:
        name      | kind              | asked | others | expected
        'getFlag' | TypeKind.DECLARED | 0     | 0      | true
        'isFlag'  | TypeKind.BOOLEAN  | 1     | 0      | true
        'isFlag'  | TypeKind.DECLARED | 1     | 1      | false
        'other'   | TypeKind.BOOLEAN  | 0     | 0      | false
    }

    def 'a read renders a zero-arg method call named after the method, weighted STEP_GETTER'() {
        def method = TestMembers.method('getName', result)

        when:
        def step = getterPathResolver.read(method)
        def rendered = CodeBlock.of('$L\n', step.codegen.render(singleInput(CodeBlock.of('$N', 'p')))).toString()

        then:
        0 * _

        expect:
        step.result == result
        step.label == 'getName()'
        step.member.get().is(method)
        step.weight == Weights.STEP_GETTER
        rendered.contains('p.getName()')
    }

    def 'the segments of a parent are the names that its members answer to'() {
        when:
        def segments = getterPathResolver.segments(parent, ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(TestMembers.method('getName', result))
        0 * _

        expect:
        segments == ['name']
    }

    private static CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as CodeContext
    }
}
