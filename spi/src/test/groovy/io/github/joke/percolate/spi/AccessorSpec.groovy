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
 * non-declared parent, and wires the one-port accessor {@link OperationSpec} (typing the produced nullness through the
 * demand oracle). The author supplies only {@link Accessor#accessor}: the member match and its rendering.
 * Unit-tested mock-only over the {@link ResolveCtx} type-query seam (change {@code type-query-seam}): the sole seam
 * question the base asks — {@code asTypeElement} — is stubbed on a mocked {@code ResolveCtx}, and every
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
        spec.ports[0].type.is(stringType)
        spec.ports[0].nullness == Nullability.NON_NULL
        spec.outputType.is(integerType)
        spec.outputNullness == Nullability.NULLABLE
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

    def 'toSpec wires the step into a one-port OperationSpec, typed by demand.parentType and the nullness oracle'() {
        TypeMirror parentType = Mock()
        TypeMirror outputType = Mock()
        Element member = Mock()
        OperationCodegen codegen = Mock()
        def step = new Accessor.Step(outputType, member, 'label()', 4, codegen)
        DescendDemand demand = [
                parentType    : { parentType },
                parentNullness: { Nullability.NON_NULL },
                segment       : { 'known' },
                nullnessOf    : { TypeMirror t, Element m -> (t.is(outputType) && m.is(member)) ? Nullability.NULLABLE : Nullability.NON_NULL },
        ] as DescendDemand

        when:
        def spec = new TestAccessor(outputType).toSpec(step, demand, ctx)

        then:
        0 * _

        expect:
        spec.label == 'label()'
        spec.weight == 4
        spec.codegen.is(codegen)
        spec.childScope.empty
        spec.ports.size() == 1
        spec.ports[0].name == 'value'
        spec.ports[0].type.is(parentType)
        spec.ports[0].nullness == Nullability.NON_NULL
        spec.outputType.is(outputType)
        spec.outputNullness == Nullability.NULLABLE
    }

    def 'a nullable parent gives a null-safe access with a nullable result, and a wrapper for a primitive: #kind'() {
        TypeMirror parentType = Mock()
        TypeMirror outputType = Mock()
        TypeMirror wrapper = Mock()
        def codegen = { IncomingValues inputs -> CodeBlock.of('$L.known()', inputs.single()) } as OperationCodegen
        def step = new Accessor.Step(outputType, Mock(Element), 'known()', 4, codegen)
        def inputs = [single: { -> CodeBlock.of('x') }, lambdaName: { TypeMirror t -> 'p' }] as IncomingValues
        DescendDemand demand = [
                parentType    : { parentType },
                parentNullness: { Nullability.NULLABLE },
        ] as DescendDemand

        when:
        def spec = new TestAccessor(outputType).toSpec(step, demand, ctx)

        then:
        1 * ctx.kind(outputType) >> kind
        boxed * ctx.boxed(outputType) >> wrapper
        0 * _

        expect:
        verifyAll(spec) {
            label == 'known()'
            weight == 4
            !partial
            ports == [new Port('value', parentType, Nullability.NULLABLE)]
            it.outputType.is(boxed ? wrapper : outputType)
            outputNullness == Nullability.NULLABLE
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
                parentType    : { parent },
                parentNullness: { Nullability.NON_NULL },
                segment       : { segment },
                nullnessOf    : { TypeMirror t, Element s -> Nullability.NULLABLE },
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
