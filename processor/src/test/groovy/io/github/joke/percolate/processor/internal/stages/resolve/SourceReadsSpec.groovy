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
import spock.lang.Specification
import spock.lang.Tag

import java.util.function.UnaryOperator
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

    def 'a presence parent is read through its value'() {
        def parent = type('Optional', type('A'))

        when:
        def found = reads.reads(parent, 'name', ctx).toList()

        then:
        1 * ctx.containerOf(parent) >> Optional.of(new ContainerView(presence, parent))
        1 * presence.valueOrNull(CodeBlock.of('')) >> Optional.of(CodeBlock.of(''))
        1 * strategy.reads(type('A').withNullness(Nullability.NULLABLE), 'name', ctx) >> Stream.of(read)
        0 * _

        when:
        def code = text(found[0].read.codegen.render(values('source')))

        then:
        1 * presence.valueOrNull(CodeBlock.of('source')) >> Optional.of(CodeBlock.of('source.orElse(null)'))
        0 * _

        expect:
        code == 'source.orElse(null).name()'
        found[0].read.result == type('String')
    }

    def 'a presence value that cannot be read without blocking is the parent itself'() {
        def parent = type('Mono', type('A'))

        when:
        def present = reads.present(parent, ctx)

        then:
        1 * ctx.containerOf(parent) >> Optional.of(new ContainerView(presence, parent))
        1 * presence.valueOrNull(CodeBlock.of('')) >> Optional.empty()
        0 * _

        expect:
        present.empty
    }

    def 'a container that can be null is read only if it is there'() {
        UnaryOperator<CodeBlock> value = { container -> CodeBlock.of('$L.orElse(null)', container) }
        def after = reads.after(new SourceReads.Present(type('A'), value, true), read)

        expect:
        text(after.codegen.render(values('source')))
                == 'java.util.Optional.ofNullable(source).map(present -> present.orElse(null)).orElse(null).name()'
        after.label == 'name()'
        after.weight == 3
    }

    def 'the value of a presence is nullable, and the parent tells whether the container can be null'() {
        def parent = type('Optional', type('A')).withNullness(Nullability.NULLABLE)

        when:
        def present = reads.presentOf(parent, new ContainerView(presence, parent))

        then:
        0 * _

        expect:
        present.type == type('A').withNullness(Nullability.NULLABLE)
        present.nullableContainer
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
