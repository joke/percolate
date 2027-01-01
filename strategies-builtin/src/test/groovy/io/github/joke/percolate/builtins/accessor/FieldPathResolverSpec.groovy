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
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** {@link FieldPathResolver} unit-tested mock-only over the members that the {@link ResolveCtx} query gives. */
@Tag('unit')
class FieldPathResolverSpec extends Specification {

    ResolveCtx ctx = Mock()
    FieldPathResolver fieldPathResolver = new FieldPathResolver()
    TypeUse parent = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse fieldType = TypeUse.nonNull(Mock(TypeMirror))

    def 'matches a visible field as a unary access with the type of the member'() {
        def member = TestMembers.field('value', fieldType)

        when:
        def specs = fieldPathResolver.accessors(parent, 'value', ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(member)
        0 * _

        expect:
        specs.size() == 1
        specs[0].codegen.form() == Codegen.Form.EXPRESSION
        specs[0].weight == Weights.STEP_FIELD
        specs[0].result == fieldType
        specs[0].member.get().is(member)
        Subjects.resolve(specs[0].subject, Mock(Element)).element.is(member.element)
    }

    def 'reads the value with the nullness of the member'() {
        def nullable = TypeUse.nullable(fieldType.type)

        when:
        def specs = fieldPathResolver.accessors(parent, 'value', ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(TestMembers.field('value', nullable))
        0 * _

        expect:
        specs[0].result.nullness == Nullability.NULLABLE
    }

    def 'rejects a member that is no instance field of the segment: #reason'() {
        def type = TypeUse.nonNull(Mock(TypeMirror))

        when:
        def specs = fieldPathResolver.accessors(parent, 'value', ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(member.call(type))
        0 * _

        expect:
        specs.empty

        where:
        reason          | member
        'static'        | { TypeUse it -> TestMembers.field('value', it, [Modifier.STATIC]) }
        'a method'      | { TypeUse it -> TestMembers.method('value', it) }
        'another name'  | { TypeUse it -> TestMembers.field('other', it) }
    }

    def 'isVisibleField is true only for a field of an instance: #modifiers'() {
        when:
        def visible = fieldPathResolver.isVisibleField(TestMembers.field('value', fieldType, modifiers))

        then:
        0 * _

        expect:
        visible == expected

        where:
        modifiers          | expected
        []                 | true
        [Modifier.STATIC]  | false
    }

    def 'a read renders a plain field access and carries the STEP_FIELD weight'() {
        def field = TestMembers.field('value', fieldType)

        when:
        def step = fieldPathResolver.read(field)
        def rendered = CodeBlock.of('$L\n', step.codegen.render(singleInput(CodeBlock.of('$N', 'p')))).toString()

        then:
        0 * _

        expect:
        step.result == fieldType
        step.label == '.value'
        step.member.get().is(field)
        step.weight == Weights.STEP_FIELD
        rendered.contains('p.value')
    }

    def 'a field that can be read is listed by its name: #modifiers'() {
        when:
        def segment = fieldPathResolver.segment(TestMembers.field('value', fieldType, modifiers), ctx)

        then:
        0 * _

        expect:
        segment == listed

        where:
        modifiers         | listed
        []                | Optional.of('value')
        [Modifier.STATIC] | Optional.empty()
    }

    def 'the segments of a parent are the names that its members answer to'() {
        when:
        def segments = fieldPathResolver.segments(parent, ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(TestMembers.field('value', fieldType))
        0 * _

        expect:
        segments == ['value']
    }

    private static CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as CodeContext
    }
}
