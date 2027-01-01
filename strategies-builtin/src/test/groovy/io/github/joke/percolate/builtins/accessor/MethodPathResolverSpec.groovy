package io.github.joke.percolate.builtins.accessor

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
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

/**
 * {@link MethodPathResolver} unit-tested mock-only over the members that the {@link ResolveCtx} query gives. It does
 * not gate behaviour on records: a canonical record accessor and a fluent accessor are matched identically, as
 * methods without parameters named after the segment.
 */
@Tag('unit')
class MethodPathResolverSpec extends Specification {

    ResolveCtx ctx = Mock()
    MethodPathResolver methodPathResolver = new MethodPathResolver()
    TypeUse parent = TypeUse.nonNull(Mock(TypeMirror))
    TypeMirror returnType = Mock()
    TypeUse result = TypeUse.nonNull(returnType)

    def 'matches the accessor #name as a unary access with the type of the member'() {
        def member = TestMembers.method(name, result)

        when:
        def specs = methodPathResolver.accessors(parent, name, ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(member)
        0 * _

        expect:
        specs.size() == 1
        specs[0].codegen.form() == Codegen.Form.EXPRESSION
        specs[0].result == result
        specs[0].weight == Weights.STEP_METHOD
        specs[0].member.get().is(member)
        Subjects.resolve(specs[0].subject, Mock(Element)).element.is(member.element)

        where:
        name << ['x', 'street']
    }

    def 'rejects a member that is no accessor of the segment: #reason'() {
        when:
        def specs = methodPathResolver.accessors(parent, 'street', ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(member.call(result))
        0 * _

        expect:
        specs.empty

        where:
        reason        | member
        'a parameter' | { TypeUse it -> TestMembers.method('street', it, [TestMembers.parameter('at', it)]) }
        'a field'     | { TypeUse it -> TestMembers.field('street', it) }
        'other name'  | { TypeUse it -> TestMembers.method('other', it) }
        'static'      | { TypeUse it -> TestMembers.method('street', it, [], [Modifier.STATIC]) }
    }

    def 'the method #name with a #kind result, modifiers #modifiers, is listed as #listed'() {
        when:
        def segment = methodPathResolver.segment(TestMembers.method(name, result, [], modifiers), ctx)

        then:
        results * ctx.kind { it.type.is(returnType) } >> kind
        others * ctx.qualifiedName { it.type.is(returnType) } >> 'java.lang.String'
        0 * _

        expect:
        segment == listed

        where:
        name             | kind              | modifiers         | results | others | listed
        'street'         | TypeKind.DECLARED | []                | 1       | 0      | Optional.of('street')
        'getName'        | TypeKind.DECLARED | []                | 1       | 0      | Optional.empty()
        'isActive'       | TypeKind.BOOLEAN  | []                | 2       | 0      | Optional.empty()
        'isOpen'         | TypeKind.DECLARED | []                | 2       | 1      | Optional.of('isOpen')
        'island'         | TypeKind.DECLARED | []                | 1       | 0      | Optional.of('island')
        'issue'          | TypeKind.DECLARED | []                | 1       | 0      | Optional.of('issue')
        'getXCoordinate' | TypeKind.DECLARED | []                | 1       | 0      | Optional.empty()
        'hashCode'       | TypeKind.INT      | []                | 1       | 0      | Optional.empty()
        'run'            | TypeKind.VOID     | []                | 1       | 0      | Optional.empty()
        'of'             | TypeKind.DECLARED | [Modifier.STATIC] | 0       | 0      | Optional.empty()
    }

    def 'only an instance method without parameters is listed: #reason'() {
        when:
        def segment = methodPathResolver.segment(member.call(result), ctx)

        then:
        0 * _

        expect:
        segment.empty

        where:
        reason        | member
        'a field'     | { TypeUse it -> TestMembers.field('street', it) }
        'a parameter' | { TypeUse it -> TestMembers.method('street', it, [TestMembers.parameter('at', it)]) }
    }

    def 'a read renders a zero-arg method call named after the method and carries the STEP_METHOD weight'() {
        def method = TestMembers.method('street', result)

        when:
        def step = methodPathResolver.read(method)
        def rendered = CodeBlock.of('$L\n', step.codegen.render(singleInput(CodeBlock.of('$N', 'p')))).toString()

        then:
        0 * _

        expect:
        step.result == result
        step.label == 'street()'
        step.member.get().is(method)
        step.weight == Weights.STEP_METHOD
        rendered.contains('p.street()')
    }

    def 'the segments of a parent are the names that its members answer to'() {
        when:
        def segments = methodPathResolver.segments(parent, ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(TestMembers.method('street', result))
        1 * ctx.kind { it.type.is(returnType) } >> TypeKind.DECLARED
        0 * _

        expect:
        segments == ['street']
    }

    private static CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as CodeContext
    }
}
