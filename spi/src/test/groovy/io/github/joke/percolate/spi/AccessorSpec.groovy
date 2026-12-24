package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * Exercises the {@link Accessor} archetype base through a tiny authored subclass. The base answers the descend
 * question: it reads the concrete parent type and the single segment from a {@link DescendDemand}, declines a
 * non-declared parent, and wires the one-port accessor {@link OperationSpec} (reading the produced type at
 * its member). The author supplies only {@link Accessor#accessor}: the member match and its rendering.
 * Unit-tested mock-only over the {@link ResolveCtx} type-query seam (change {@code type-query-seam}): the seam
 * questions the base asks — {@code asTypeElement} and {@code typeUse} — are stubbed on a mocked {@code ResolveCtx}, and every
 * {@link TypeMirror}/{@link TypeElement} is an opaque never-interrogated token. No javac.
 */
@Tag('unit')
class AccessorSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror stringType = Mock()
    TypeMirror intType = Mock()
    TypeMirror integerType = Mock()
    TypeElement parentElement = Mock()

    def 'the base wires a one-port accessor spec from a single segment on a declared parent'() {
        when:
        def specs = new TestAccessor(integerType).descend(descend(stringType, 'known'), ctx)*.spec

        then:
        1 * ctx.asTypeElement(stringType) >> Optional.of(parentElement)
        1 * ctx.typeUse(integerType, parentElement) >> TypeUse.nullable(integerType)
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        spec.label == 'known()'
        spec.weight == 7
        spec.childScope.empty
        spec.codegen instanceof OperationCodegen
        spec.ports.size() == 1
        spec.ports[0].name == 'value'
        spec.ports[0].selector == Port.Selector.BY_TYPE
        spec.ports[0].onMiss == Port.OnMiss.MINT
        spec.ports[0].use.type.is(stringType)
        spec.ports[0].use.nullness == Nullability.NON_NULL
        spec.output.type.is(integerType)
        spec.output.nullness == Nullability.NULLABLE
    }

    def 'a non-declared parent yields no accessor'() {
        when:
        def specs = new TestAccessor(integerType).descend(descend(intType, 'known'), ctx).toList()

        then:
        1 * ctx.asTypeElement(intType) >> Optional.empty()
        0 * _

        expect:
        specs.empty
    }

    def 'an unresolved segment yields no accessor'() {
        when:
        def specs = new TestAccessor(integerType).descend(descend(stringType, 'missing'), ctx).toList()

        then:
        1 * ctx.asTypeElement(stringType) >> Optional.of(parentElement)
        0 * _

        expect:
        specs.empty
    }

    def 'toSpec wires the step into a one-port OperationSpec, typed by the parent and the type use at the member'() {
        TypeMirror parentType = Mock()
        TypeMirror outputType = Mock()
        Element member = Mock()
        OperationCodegen codegen = Mock()
        def step = new Accessor.Step(outputType, member, 'label()', 4, codegen)
        def output = TypeUse.nullable(outputType, TypeUse.nonNull(stringType))
        DescendDemand demand = [
                parent : { TypeUse.nonNull(parentType) },
                segment: { 'known' },
        ] as DescendDemand

        when:
        def spec = new TestAccessor(outputType).toSpec(step, demand, ctx)

        then:
        1 * ctx.typeUse(outputType, member) >> output
        0 * _

        expect:
        spec.label == 'label()'
        spec.weight == 4
        spec.codegen.is(codegen)
        spec.childScope.empty
        spec.ports.size() == 1
        spec.ports[0].name == 'value'
        spec.ports[0].use.type.is(parentType)
        spec.ports[0].use.nullness == Nullability.NON_NULL
        spec.output.is(output)
    }

    def 'a nullable parent gives a null-safe access with a nullable result, and a wrapper for a primitive: #kind'() {
        TypeMirror parentType = Mock()
        TypeMirror outputType = Mock()
        TypeMirror wrapper = Mock()
        def codegen = { IncomingValues inputs -> CodeBlock.of('$L.known()', inputs.single()) } as OperationCodegen
        Element member = Mock()
        def step = new Accessor.Step(outputType, member, 'known()', 4, codegen)
        def inputs = [single: { -> CodeBlock.of('x') }, lambdaName: { TypeMirror t -> parentType.is(t) ? 'p' : 'other' }] as IncomingValues
        DescendDemand demand = [
                parent : { TypeUse.nullable(parentType) },
        ] as DescendDemand

        when:
        def spec = new TestAccessor(outputType).toSpec(step, demand, ctx)

        then:
        1 * ctx.typeUse(outputType, member) >> TypeUse.nonNull(outputType, TypeUse.nonNull(stringType))
        1 * ctx.kind(outputType) >> kind
        boxed * ctx.boxed(outputType) >> wrapper
        0 * _

        expect:
        verifyAll(spec) {
            label == 'known()'
            weight == 4
            !partial
            ports == [new Port('value', TypeUse.nullable(parentType))]
            it.output == (boxed ? TypeUse.nullable(wrapper) : TypeUse.nullable(outputType, TypeUse.nonNull(stringType)))
        }
        spec.codegen.render(inputs) ==
                CodeBlock.of('$T.ofNullable($L)$Z.map($N -> $L)$Z.orElse(null)', Optional, 'x', 'p', 'p.known()')

        where:
        kind              | boxed
        TypeKind.DECLARED | 0
        TypeKind.INT      | 1
    }

    def 'nullSafe renders the access over a parameter whose name the generator gives'() {
        TypeMirror parentType = Mock()
        IncomingValues inputs = Mock()
        def access = { IncomingValues values -> CodeBlock.of('$L.known()', values.single()) } as OperationCodegen

        when:
        def rendered = CodeBlock.of('$L\n', new TestAccessor(stringType).nullSafe(access, parentType).render(inputs))
                .toString()

        then:
        1 * inputs.lambdaName(parentType) >> 'parent_'
        1 * inputs.single() >> CodeBlock.of('x.getParent()')
        0 * _

        expect:
        rendered == 'java.util.Optional.ofNullable(x.getParent()).map(parent_ -> parent_.known()).orElse(null)\n'
    }

    private static DescendDemand descend(final TypeMirror parent, final String segment) {
        [
                parent : { TypeUse.nonNull(parent) },
                segment: { segment },
        ] as DescendDemand
    }

    /** Resolves only the segment {@code known}, producing an {@code outputType}-typed access rendered as {@code parent.known()}. */
    static class TestAccessor extends Accessor {
        private final TypeMirror outputType

        TestAccessor(final TypeMirror outputType) {
            this.outputType = outputType
        }

        @Override
        protected Optional<Step> accessor(final TypeElement parent, final String segment, final ResolveCtx c) {
            if (segment != 'known') {
                return Optional.empty()
            }
            def codegen = { IncomingValues inputs -> CodeBlock.of('$L.known()', inputs.single()) } as OperationCodegen
            Optional.of(new Step(outputType, parent, 'known()', 7, codegen))
        }
    }
}
