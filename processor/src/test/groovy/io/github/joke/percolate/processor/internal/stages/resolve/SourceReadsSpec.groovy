package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.ExpansionStrategy
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.Read
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Sequence
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.type

/** What a segment of a source path gives, also behind a value that can be absent. */
@Tag('unit')
class SourceReadsSpec extends Specification {

    ResolveCtx ctx = Mock()
    ExpansionStrategy strategy = Mock()
    Presence presence = Mock()
    Sequence sequence = Mock()
    SourceReads reads = new SourceReads([strategy])

    OperationCodegen codegen = { values -> CodeBlock.of('$L.name()', values.single()) } as OperationCodegen
    Read read = new Read('name()', 3, codegen, type('String'))

    static String text(final CodeBlock code) {
        CodeBlock.of('$L\n', code).toString().trim()
    }

    static IncomingValues values(final String name) {
        [single: { -> CodeBlock.of(name) }] as IncomingValues
    }

    def 'each read of a plain parent comes with its strategy'() {
        when:
        def found = reads.reads(type('A'), 'name', ctx).toList()

        then:
        1 * ctx.containerOf(type('A')) >> Optional.empty()
        1 * strategy.reads(type('A'), 'name', ctx) >> Stream.of(read)
        0 * _

        expect:
        found*.read == [read]
        found*.strategy == [strategy.getClass()]
    }

    def 'after a nullable parent the segment is read from a present value, and can be absent'() {
        def parent = type('A').withNullness(Nullability.NULLABLE)

        when:
        def found = reads.reads(parent, 'name', ctx).toList()

        then:
        1 * ctx.containerOf(type('A')) >> Optional.empty()
        1 * strategy.reads(type('A'), 'name', ctx) >> Stream.of(read)
        1 * ctx.kind(read.result.type) >> TypeKind.DECLARED
        0 * _

        expect:
        found[0].read.result == type('String').withNullness(Nullability.NULLABLE)
        found[0].read.codegen.is(codegen)
    }

    def 'a presence parent is read through its value'() {
        def parent = type('Optional', type('A'))

        when:
        def found = reads.reads(parent, 'name', ctx).toList()

        then:
        1 * ctx.containerOf(parent) >> Optional.of(new ContainerView(presence, parent))
        1 * presence.valueOrNull(CodeBlock.of('')) >> Optional.of(CodeBlock.of(''))
        1 * strategy.reads(type('A'), 'name', ctx) >> Stream.of(read)
        1 * ctx.kind(read.result.type) >> TypeKind.DECLARED
        0 * _

        expect:
        found[0].read.result == type('String').withNullness(Nullability.NULLABLE)
    }

    def 'a primitive read after a value that can be absent has its wrapper type'() {
        def primitive = new Read('count()', 3, codegen, type('int'))
        def boxed = type('Integer').type

        when:
        def found = reads.absentable(primitive, ctx)

        then:
        1 * ctx.kind(primitive.result.type) >> TypeKind.INT
        1 * ctx.boxed(primitive.result.type) >> boxed
        0 * _

        expect:
        verifyAll(found) {
            result == TypeUse.nullable(boxed)
            label == 'count()'
            weight == 3
        }
    }

    def 'a presence value that cannot be read without blocking is the parent itself'() {
        def parent = type('Mono', type('A'))

        when:
        def value = reads.value(parent, ctx)

        then:
        1 * ctx.containerOf(parent) >> Optional.of(new ContainerView(presence, parent))
        1 * presence.valueOrNull(CodeBlock.of('')) >> Optional.empty()
        0 * _

        expect:
        value == parent
    }

    def 'the value of a presence is nullable'() {
        def parent = type('Optional', type('A')).withNullness(Nullability.NULLABLE)

        when:
        def value = reads.value(parent, ctx)

        then:
        1 * ctx.containerOf(type('Optional', type('A'))) >> Optional.of(new ContainerView(presence, parent))
        1 * presence.valueOrNull(CodeBlock.of('')) >> Optional.of(CodeBlock.of(''))
        0 * _

        expect:
        value == type('A').withNullness(Nullability.NULLABLE)
    }

    def 'the value of a presence type is read with the code of the container'() {
        def parent = type('Optional', type('A'))

        when:
        def code = reads.unwrap(parent, ctx)

        then:
        1 * ctx.containerOf(parent) >> Optional.of(new ContainerView(presence, parent))
        1 * presence.valueOrNull(CodeBlock.of('')) >> Optional.of(CodeBlock.of(''))
        0 * _

        when:
        def rendered = text(code.get().render(values('source')))

        then:
        1 * presence.valueOrNull(CodeBlock.of('source')) >> Optional.of(CodeBlock.of('source.orElse(null)'))
        0 * _

        expect:
        rendered == 'source.orElse(null)'
    }

    def 'a parent that is no presence type has nothing to unwrap'() {
        when:
        def code = reads.unwrap(type('A'), ctx)

        then:
        1 * ctx.containerOf(type('A')) >> Optional.empty()
        0 * _

        expect:
        code.empty
    }

    def 'each property is listed one time, those of the value for a presence'() {
        def parent = type('Optional', type('A'))

        when:
        def names = reads.properties(parent, ctx)

        then:
        1 * ctx.containerOf(parent) >> Optional.of(new ContainerView(presence, parent))
        1 * presence.valueOrNull(CodeBlock.of('')) >> Optional.of(CodeBlock.of(''))
        1 * strategy.properties(type('A').withNullness(Nullability.NULLABLE), ctx) >> Stream.of('a', 'b', 'a')
        0 * _

        expect:
        names == ['a', 'b']
    }

    def 'only a sequence container is a sequence'() {
        def list = type('List', type('A'))

        when:
        def results = [reads.isSequence(list, ctx), reads.isSequence(list, ctx), reads.isSequence(list, ctx)]

        then:
        3 * ctx.containerOf(list) >>> [
                Optional.of(new ContainerView(sequence, list)),
                Optional.of(new ContainerView(presence, list)),
                Optional.empty()]
        0 * _

        expect:
        results == [true, false, false]
    }
    def 'the value of a parent without a presence is the parent itself'() {
        when:
        def found = reads.value(type('A'), ctx)

        then:
        1 * ctx.containerOf(type('A')) >> Optional.empty()
        0 * _

        expect:
        found == type('A')
    }

}
