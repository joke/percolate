package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * Exercises the {@link Accessor} archetype base through a tiny authored subclass. The base answers the question how one
 * segment of a source path is read. The author supplies only {@link Accessor#accessor}: the member match and its rendering.
 * Unit-tested mock-only over the {@link ResolveCtx} type-query seam (change {@code type-query-seam}): the seam
 * questions the base asks, such as {@code members}, are stubbed on a mocked {@code ResolveCtx}, and every
 * {@link TypeMirror} is an opaque never-interrogated token. No javac.
 */
@Tag('unit')
class AccessorSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror stringType = Mock()
    TypeMirror intType = Mock()
    TypeMirror integerType = Mock()

    def 'the base reads one segment of a parent'() {
        when:
        def reads = new TestAccessor(integerType).reads(TypeUse.nonNull(stringType), 'known', ctx).toList()

        then:
        0 * _

        expect:
        reads*.label == ['known()']
        reads*.weight == [7]
        reads*.result == [TypeUse.nonNull(integerType)]
    }

    def 'a segment that no member has gives no read'() {
        when:
        def reads = new TestAccessor(integerType).reads(TypeUse.nonNull(stringType), 'missing', ctx).toList()

        then:
        0 * _

        expect:
        reads.empty
    }

    def 'a step is a read with the type that the step has'() {
        TypeMirror parentType = Mock()
        OperationCodegen codegen = Mock()
        def output = TypeUse.nullable(stringType, TypeUse.nonNull(intType))
        Subject declared = Mock()

        when:
        def read = new TestAccessor(stringType).readOf(
                new Accessor.Step(output, 'label()', 4, codegen).at(declared), TypeUse.nonNull(parentType), ctx)

        then:
        0 * _

        expect:
        read == new Read('label()', 4, codegen, output)
        read.subject.is(declared)
    }

    def 'a nullable parent gives a null-safe access with a nullable result, and a wrapper for a primitive: #kind'() {
        TypeMirror parentType = Mock()
        TypeMirror outputType = Mock()
        TypeMirror wrapper = Mock()
        def codegen = { IncomingValues inputs -> CodeBlock.of('$L.known()', inputs.single()) } as OperationCodegen
        Subject declared = Mock()
        def step = new Accessor.Step(TypeUse.nonNull(outputType, TypeUse.nonNull(stringType)), 'known()', 4, codegen).at(declared)
        def inputs = [single: { -> CodeBlock.of('x') }, lambdaName: { TypeMirror t -> parentType.is(t) ? 'p' : 'other' }] as IncomingValues

        when:
        def read = new TestAccessor(outputType).readOf(step, TypeUse.nullable(parentType), ctx)

        then:
        1 * ctx.kind(outputType) >> kind
        boxed * ctx.boxed(outputType) >> wrapper
        0 * _

        expect:
        read.label == 'known()'
        read.subject.is(declared)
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
        def segment = new TestAccessor(stringType).segment(member('any'), ctx)

        then:
        0 * _

        expect:
        segment.empty
    }

    def 'the properties of a parent are the segments of its members'() {
        def first = member('first')
        def second = member('second')
        def parent = TypeUse.nonNull(stringType)
        TestAccessor accessor = Spy(constructorArgs: [stringType])

        when:
        def properties = accessor.properties(parent, ctx).toList()

        then:
        1 * ctx.members(parent) >> Stream.of(first, second)
        1 * accessor.segment(first, ctx) >> Optional.of('first')
        1 * accessor.segment(second, ctx) >> Optional.empty()
        1 * accessor._
        0 * _

        expect:
        properties == ['first']
    }

    private Member member(final String name) {
        new Member(Member.Kind.FIELD, name, TypeUse.nonNull(stringType), [], [], [] as Set, false, Mock(Element))
    }

    /** Resolves only the segment {@code known}, producing an {@code outputType}-typed access rendered as {@code parent.known()}. */
    static class TestAccessor extends Accessor {
        private final TypeMirror outputType

        TestAccessor(final TypeMirror outputType) {
            this.outputType = outputType
        }

        @Override
        protected Optional<Step> accessor(final TypeUse parent, final String segment, final ResolveCtx c) {
            if (segment != 'known') {
                return Optional.empty()
            }
            def codegen = { IncomingValues inputs -> CodeBlock.of('$L.known()', inputs.single()) } as OperationCodegen
            Optional.of(new Step(TypeUse.nonNull(outputType), 'known()', 7, codegen))
        }
    }
}
