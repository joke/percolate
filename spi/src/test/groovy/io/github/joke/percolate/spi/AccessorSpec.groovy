package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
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

    def 'a step is a read with the type, the code and the declaration that the step has'() {
        OperationCodegen codegen = Mock()
        def output = TypeUse.nullable(stringType, TypeUse.nonNull(intType))
        Subject declared = Mock()
        TestAccessor accessor = Spy(constructorArgs: [stringType])

        when:
        def reads = accessor.reads(TypeUse.nonNull(intType), 'name', ctx).toList()

        then:
        1 * accessor.accessor(TypeUse.nonNull(intType), 'name', ctx) >>
                Optional.of(new Accessor.Step(output, 'label()', 4, codegen).at(declared))
        1 * accessor._
        0 * _

        expect:
        reads == [new Read('label()', 4, codegen, output)]
        reads[0].subject.is(declared)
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
