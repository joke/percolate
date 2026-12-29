package io.github.joke.percolate.processor

import io.github.joke.percolate.processor.internal.stages.MapperStopped
import io.github.joke.percolate.processor.internal.stages.Stage
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement

/**
 * {@link Pipeline} seam, unit-tested directly: a fresh {@link MapperContext} wrapping the mapper element is threaded
 * through every {@link Stage} in declaration order and handed back. A stage throwing mid-pipeline flushes whatever
 * was collected on the context so far (design D14) before the exception propagates — the only case the {@code
 * finally} acts on; the normal, non-throwing path leaves the emit-or-defer decision to {@code MapperStep}.
 */
@Tag('unit')
class PipelineSpec extends Specification {

    Stage first = Mock()
    Stage second = Mock()
    DiagnosticEmitter diagnosticEmitter = Mock()
    @Subject
    Pipeline pipeline = new Pipeline([first, second], diagnosticEmitter)

    TypeElement element = Mock()

    def 'process runs each stage once on one context for the element and returns it'() {
        when:
        def ctx = pipeline.process(element)

        then:
        1 * first.run{ MapperContext c -> c.mapperType.is(element) }
        1 * second.run{ MapperContext c -> c.mapperType.is(element) }
        0 * _

        expect:
        ctx.mapperType.is(element)
    }

    def 'a stage throwing mid-pipeline flushes whatever was collected so far, then rethrows'() {
        def failure = new IllegalStateException('boom')

        when:
        pipeline.process(element)

        then:
        1 * first.run{ MapperContext c -> c.mapperType.is(element) } >> { MapperContext ctx ->
            ctx.report(io.github.joke.percolate.processor.Diagnostic.error(
                    io.github.joke.percolate.spi.Subjects.none(), 'partial'))
            throw failure
        }
        1 * diagnosticEmitter.flush(element) { it*.message == ['partial'] }
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.is(failure)
    }

    def 'a pipeline is equal to any pipeline and hashes consistently, since it carries no equality fields'() {
        when:
        def self = pipeline == pipeline
        def other = pipeline == new Pipeline([], diagnosticEmitter)
        def hash = pipeline.hashCode()

        then:
        0 * _

        expect:
        self
        other
        hash == pipeline.hashCode()
    }

    def 'a stage throwing before recording anything flushes an empty list'() {
        when:
        pipeline.process(element)

        then:
        1 * first.run{ MapperContext c -> c.mapperType.is(element) } >> { throw new IllegalStateException('boom') }
        1 * diagnosticEmitter.flush(element, [])
        thrown(IllegalStateException)
        0 * _
    }

    def 'a stage that stops the mapper ends the stages, and the context keeps its error'() {
        when:
        def ctx = pipeline.process(element)

        then:
        1 * first.run{ MapperContext c -> c.mapperType.is(element) } >> { MapperContext context ->
            context.report(io.github.joke.percolate.processor.Diagnostic.error(
                    io.github.joke.percolate.spi.Subjects.none(), 'stopped'))
            throw new MapperStopped()
        }
        0 * _

        expect:
        ctx.diagnostics*.message == ['stopped']
    }
}
