package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * Exercises the {@link Accessor} archetype base through a tiny authored subclass. The base answers the question how one
 * segment of a source path is read: it declines a parent that is not declared, and reads the result type at its member. The author supplies only {@link Accessor#accessor}: the member match and its rendering.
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

    def 'the base reads one segment of a declared parent'() {
        when:
        def reads = new TestAccessor(integerType).reads(TypeUse.nonNull(stringType), 'known', ctx).toList()

        then:
        1 * ctx.asTypeElement(stringType) >> Optional.of(parentElement)
        1 * ctx.typeUse(integerType, parentElement) >> TypeUse.nullable(integerType)
        0 * _

        expect:
        reads*.label == ['known()']
        reads*.weight == [7]
        reads*.result == [TypeUse.nullable(integerType)]
    }

    def 'a parent that is not declared has no accessor'() {
        when:
        def reads = new TestAccessor(integerType).reads(TypeUse.nonNull(intType), 'known', ctx).toList()

        then:
        1 * ctx.asTypeElement(intType) >> Optional.empty()
        0 * _

        expect:
        reads.empty
    }

    def 'a segment that no member has gives no read'() {
        when:
        def reads = new TestAccessor(integerType).reads(TypeUse.nonNull(stringType), 'missing', ctx).toList()

        then:
        1 * ctx.asTypeElement(stringType) >> Optional.of(parentElement)
        0 * _

        expect:
        reads.empty
    }

    def 'a step is a read with the type use at its member'() {
        TypeMirror parentType = Mock()
        TypeMirror outputType = Mock()
        Element member = Mock()
        OperationCodegen codegen = Mock()
        def step = new Accessor.Step(outputType, member, 'label()', 4, codegen)
        def output = TypeUse.nullable(outputType, TypeUse.nonNull(stringType))

        when:
        def read = new TestAccessor(outputType).readOf(step, TypeUse.nonNull(parentType), ctx)

        then:
        1 * ctx.typeUse(outputType, member) >> output
        0 * _

        expect:
        read == new Read('label()', 4, codegen, output)
    }

    def 'a nullable parent gives a null-safe access with a nullable result, and a wrapper for a primitive: #kind'() {
        TypeMirror parentType = Mock()
        TypeMirror outputType = Mock()
        TypeMirror wrapper = Mock()
        def codegen = { IncomingValues inputs -> CodeBlock.of('$L.known()', inputs.single()) } as OperationCodegen
        Element member = Mock()
        def step = new Accessor.Step(outputType, member, 'known()', 4, codegen)
        def inputs = [single: { -> CodeBlock.of('x') }, lambdaName: { TypeMirror t -> parentType.is(t) ? 'p' : 'other' }] as IncomingValues

        when:
        def read = new TestAccessor(outputType).readOf(step, TypeUse.nullable(parentType), ctx)

        then:
        1 * ctx.typeUse(outputType, member) >> TypeUse.nonNull(outputType, TypeUse.nonNull(stringType))
        1 * ctx.kind(outputType) >> kind
        boxed * ctx.boxed(outputType) >> wrapper
        0 * _

        expect:
        read.label == 'known()'
        read.weight == 4
        read.result == (boxed ? TypeUse.nullable(wrapper) : TypeUse.nullable(outputType, TypeUse.nonNull(stringType)))
        read.codegen.render(inputs) ==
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

    def 'by default a member gives no segment'() {
        when:
        def segment = new TestAccessor(stringType).segment(parentElement, ctx)

        then:
        0 * _

        expect:
        segment.empty
    }

    def 'the properties of a declared parent are the segments of its members'() {
        Element first = Mock()
        Element second = Mock()
        TestAccessor accessor = Spy(constructorArgs: [stringType])

        when:
        def properties = accessor.properties(TypeUse.nonNull(stringType), ctx).toList()

        then:
        1 * ctx.asTypeElement(stringType) >> Optional.of(parentElement)
        1 * ctx.membersOf(parentElement) >> Stream.of(first, second)
        1 * accessor.segment(first, ctx) >> Optional.of('first')
        1 * accessor.segment(second, ctx) >> Optional.empty()
        1 * accessor._
        0 * _

        expect:
        properties == ['first']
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
