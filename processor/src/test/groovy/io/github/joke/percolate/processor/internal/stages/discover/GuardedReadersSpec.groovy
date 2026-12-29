package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard
import io.github.joke.percolate.processor.internal.stages.MapperStopped
import io.github.joke.percolate.spi.DirectiveReader
import io.github.joke.percolate.spi.ResolvedMethod
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import java.util.function.Supplier

/**
 * The one way to ask the readers: behind the guard, and with a stop for the mapper after a failure.
 */
@Tag('unit')
class GuardedReadersSpec extends Specification {

    DirectiveReader readerA = Mock()
    DirectiveReader readerB = Mock()
    ExtensionGuard guard = Mock()
    GuardedReaders readers = new GuardedReaders([readerA, readerB], guard)

    ExecutableElement element = Mock()
    ResolvedMethod method = new ResolvedMethod(element, Mock(TypeMirror), [], [])

    def 'each reader is asked for the method, with one sink'() {
        MapperContext ctx = Mock()
        def sinks = []

        when:
        def result = readers.read(ctx, method)

        then:
        1 * guard.guard(ctx, method) { it instanceof Supplier } >> { c, m, Supplier work -> Optional.of(work.get()) }
        1 * readerA.readMethod(element) { sinks << it }
        1 * readerB.readMethod(element) { sinks << it }
        0 * _

        expect:
        sinks.every { it.is(result) }
    }

    def 'each reader is asked for the type of the mapper, with one sink'() {
        MapperContext ctx = Mock()
        TypeElement mapperType = Mock()
        def sinks = []

        when:
        def result = readers.readMapper(ctx)

        then:
        1 * guard.guard(ctx) { it instanceof Supplier } >> { c, Supplier work -> Optional.of(work.get()) }
        2 * ctx.mapperType >> mapperType
        1 * readerA.readMapper(mapperType) { sinks << it }
        1 * readerB.readMapper(mapperType) { sinks << it }
        0 * _

        expect:
        sinks.every { it.is(result) }
    }

    def 'a failure for a method stops the mapper'() {
        MapperContext ctx = Mock()

        when:
        readers.read(ctx, method)

        then:
        1 * guard.guard(ctx, method) { it instanceof Supplier } >> Optional.empty()
        thrown(MapperStopped)
        0 * _
    }

    def 'a failure for the type of the mapper stops the mapper'() {
        MapperContext ctx = Mock()

        when:
        readers.readMapper(ctx)

        then:
        1 * guard.guard(ctx) { it instanceof Supplier } >> Optional.empty()
        thrown(MapperStopped)
        0 * _
    }
}
