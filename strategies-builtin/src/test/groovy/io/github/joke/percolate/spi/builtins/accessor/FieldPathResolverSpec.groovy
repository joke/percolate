package io.github.joke.percolate.spi.builtins.accessor

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link FieldPathResolver} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): member reflection is stubbed on a mocked {@code ResolveCtx} over opaque
 * {@link VariableElement} member tokens. No javac, no {@code ResolveCtxBuilder}, no shape fixtures.
 */
@Tag('unit')
class FieldPathResolverSpec extends Specification {

    ResolveCtx ctx = Mock()
    FieldPathResolver fieldPathResolver = new FieldPathResolver()
    TypeMirror parentType = Mock()
    TypeElement parent = Mock()

    def 'matches a public, non-static field as a unary accessor operation typed to the field type'() {
        VariableElement field = Mock()
        TypeMirror fieldType = Mock()

        when:
        def specs = fieldPathResolver.reads(TypeUse.nonNull(parentType), 'value', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(field)
        1 * ctx.isField(field) >> true
        1 * ctx.isPrivate(field) >> false
        1 * ctx.isStatic(field) >> false
        1 * field.simpleName >> nameOf('value')
        1 * field.asType() >> fieldType
        1 * ctx.typeUse(fieldType, field) >> TypeUse.nonNull(fieldType)
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        spec.codegen instanceof OperationCodegen
        spec.weight == Weights.STEP_FIELD
        spec.result.type.is(fieldType)
        spec.result.nullness == Nullability.NON_NULL
    }

    def 'reads the produced value at its member'() {
        VariableElement field = Mock()
        TypeMirror fieldType = Mock()

        when:
        def specs = fieldPathResolver
                .reads(TypeUse.nonNull(parentType), 'value', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(field)
        1 * ctx.isField(field) >> true
        1 * ctx.isPrivate(field) >> false
        1 * ctx.isStatic(field) >> false
        1 * field.simpleName >> nameOf('value')
        1 * field.asType() >> fieldType
        1 * ctx.typeUse(fieldType, field) >> TypeUse.nullable(fieldType)
        0 * _

        expect:
        specs.size() == 1
        specs[0].result.nullness == Nullability.NULLABLE
    }

    def 'rejects private fields'() {
        VariableElement field = Mock()

        when:
        def specs = fieldPathResolver.reads(TypeUse.nonNull(parentType), 'secret', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(field)
        1 * ctx.isField(field) >> true
        1 * ctx.isPrivate(field) >> true
        0 * _

        expect:
        specs.empty
    }

    def 'rejects static fields'() {
        VariableElement field = Mock()

        when:
        def specs = fieldPathResolver.reads(TypeUse.nonNull(parentType), 'DEFAULT', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(field)
        1 * ctx.isField(field) >> true
        1 * ctx.isPrivate(field) >> false
        1 * ctx.isStatic(field) >> true
        0 * _

        expect:
        specs.empty
    }

    def 'isVisibleField is true only for a non-private, non-static field'() {
        VariableElement field = Mock()

        when:
        def visible = fieldPathResolver.isVisibleField(field, ctx)

        then:
        1 * ctx.isField(field) >> true
        1 * ctx.isPrivate(field) >> false
        1 * ctx.isStatic(field) >> false
        0 * _

        expect:
        visible
    }

    def 'isVisibleField is false when the member is not a field at all'() {
        VariableElement field = Mock()

        when:
        def visible = fieldPathResolver.isVisibleField(field, ctx)

        then:
        1 * ctx.isField(field) >> false
        0 * _

        expect:
        !visible
    }

    def 'matchField rejects a visible field whose name does not match the segment'() {
        VariableElement field = Mock()

        when:
        def matched = fieldPathResolver.matchField(field, 'value', ctx)

        then:
        1 * ctx.isField(field) >> true
        1 * ctx.isPrivate(field) >> false
        1 * ctx.isStatic(field) >> false
        1 * field.simpleName >> nameOf('other')
        0 * _

        expect:
        matched.empty
    }

    def 'matchField matches a visible field whose name matches the segment exactly'() {
        VariableElement field = Mock()

        when:
        def matched = fieldPathResolver.matchField(field, 'value', ctx)

        then:
        1 * ctx.isField(field) >> true
        1 * ctx.isPrivate(field) >> false
        1 * ctx.isStatic(field) >> false
        1 * field.simpleName >> nameOf('value')
        0 * _

        expect:
        matched.get().is(field)
    }

    def 'step renders a plain field access and carries the STEP_FIELD weight'() {
        VariableElement field = Mock()
        TypeMirror fieldType = Mock()

        when:
        def step = fieldPathResolver.step(field, 'value')
        def rendered = CodeBlock.of('$L\n', step.codegen.render(singleInput(CodeBlock.of('$N', 'p')))).toString()

        then:
        1 * field.asType() >> fieldType
        0 * _

        expect:
        step.outputType.is(fieldType)
        step.member.is(field)
        step.label == '.value'
        step.weight == Weights.STEP_FIELD
        rendered.contains('p.value')
    }

    def 'a field that can be read is listed by its name, private: #hidden'() {
        VariableElement field = Mock()

        when:
        def segment = fieldPathResolver.segment(field, ctx)

        then:
        1 * ctx.isField(field) >> true
        1 * ctx.isPrivate(field) >> hidden
        statics * ctx.isStatic(field) >> false
        names * field.simpleName >> nameOf('value')
        0 * _

        expect:
        segment == listed

        where:
        hidden | statics | names | listed
        false  | 1       | 1     | Optional.of('value')
        true   | 0       | 0     | Optional.empty()
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }
}
