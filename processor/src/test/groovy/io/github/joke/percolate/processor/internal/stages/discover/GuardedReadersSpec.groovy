package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard
import io.github.joke.percolate.processor.internal.stages.MapperStopped
import io.github.joke.percolate.processor.model.CallableDeclarations
import io.github.joke.percolate.spi.directive.CallableSink
import io.github.joke.percolate.spi.directive.Visibility
import io.github.joke.percolate.spi.directive.DirectiveReader
import io.github.joke.percolate.spi.method.ResolvedMethod
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import java.util.function.Function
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

    def 'what the readers declare about a callable method is asked through the context'() {
        MapperContext ctx = Mock()
        GuardedReaders subject = Spy(constructorArgs: [[readerA, readerB], guard])
        def declarations = new CallableDeclarations([], false)

        when:
        def result = subject.callable(ctx, method)

        then:
        1 * ctx.callableDeclarations(element) { it instanceof Function } >> { e, Function read -> read.apply(e) }
        1 * subject.readCallable(ctx, method) >> declarations
        1 * subject._
        0 * _

        expect:
        result.is(declarations)
    }

    def 'each reader is asked about a callable method, with one sink'() {
        MapperContext ctx = Mock()
        VariableElement parameter = Mock()

        when:
        def result = readers.readCallable(ctx, method)

        then:
        1 * guard.guard(ctx, method) { it instanceof Supplier } >> { c, m, Supplier work -> Optional.of(work.get()) }
        1 * readerA.readCallable(element) { it instanceof CallableSink } >> { e, CallableSink sink ->
            sink.scopeInput(parameter, 'a', Visibility.INHERITED)
        }
        1 * readerB.readCallable(element) { it instanceof CallableSink } >> { e, CallableSink sink ->
            sink.scopeInput(parameter, 'b', Visibility.LOCAL)
        }
        0 * _

        expect:
        result.scopeInputs*.name == ['a', 'b']
    }

    def 'a failure for a callable method stops the mapper'() {
        MapperContext ctx = Mock()

        when:
        readers.readCallable(ctx, method)

        then:
        1 * guard.guard(ctx, method) { it instanceof Supplier } >> Optional.empty()
        thrown(MapperStopped)
        0 * _
    }
}
