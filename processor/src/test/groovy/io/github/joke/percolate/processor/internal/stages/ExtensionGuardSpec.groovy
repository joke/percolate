package io.github.joke.percolate.processor.internal.stages

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.spi.Extension
import io.github.joke.percolate.spi.ResolvedMethod
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name

/**
 * An exception of an extension becomes an error of the method that names the strategy.
 */
@Tag('unit')
class ExtensionGuardSpec extends Specification {

    Extension extension = new Extension() {}

    @Subject
    ExtensionGuard guard = new ExtensionGuard([extension])

    static RuntimeException thrownIn(final String frame) {
        def failure = new IllegalStateException('broken')
        failure.stackTrace = [
                new StackTraceElement('java.util.Objects', 'requireNonNull', 'Objects.java', 1),
                new StackTraceElement(frame, 'rules', 'S.java', 2),
        ] as StackTraceElement[]
        failure
    }

    def 'what the work gives is given on'() {
        MapperContext ctx = Mock()
        ResolvedMethod method = Mock()

        when:
        def result = guard.guard(ctx, method) { 'made' }

        then:
        0 * _

        expect:
        result == Optional.of('made')
    }

    def 'a failure of an extension is an error of the method: #nested'() {
        MapperContext ctx = Mock()
        ResolvedMethod method = Mock()
        ExecutableElement element = Mock()
        Name name = Mock()
        def failure = thrownIn(extension.getClass().name + nested)

        when:
        def result = guard.guard(ctx, method) { throw failure }

        then:
        (1.._) * method.method >> element
        1 * method.parameterTypes >> []
        1 * element.simpleName >> name
        (1.._) * name.toString() >> 'map'
        1 * ctx.report(element) {
            it.message == "map(): the extension ${extension.getClass().name} failed: java.lang.IllegalStateException: broken"
        }
        0 * _

        expect:
        result == Optional.empty()

        where:
        nested << ['', '$1']
    }

    def 'a failure without a frame of an extension goes on'() {
        MapperContext ctx = Mock()
        ResolvedMethod method = Mock()
        def failure = thrownIn('some.Other')

        when:
        guard.guard(ctx, method) { throw failure }

        then:
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.is(failure)
    }

    def 'a #thrown.class.simpleName of an extension is a defect: #expected'() {
        expect:
        guard.isDefect(thrown) == expected

        where:
        thrown                      | expected
        new IllegalStateException() | true
        new Exception()             | true
        new AssertionError()        | true
        new NoSuchMethodError()     | true
        new StackOverflowError()    | true
        new OutOfMemoryError()      | false
    }

    def 'an error of the virtual machine goes on unchanged, also with a frame of an extension'() {
        MapperContext ctx = Mock()
        ResolvedMethod method = Mock()
        def failure = new OutOfMemoryError('full')
        failure.stackTrace = thrownIn(extension.getClass().name).stackTrace

        when:
        guard.guard(ctx, method) { throw failure }

        then:
        def error = thrown(OutOfMemoryError)
        0 * _

        expect:
        error.is(failure)
    }

    def 'a failure for the type of the mapper is an error of the mapper'() {
        MapperContext ctx = Mock()
        def failure = thrownIn(extension.getClass().name)

        when:
        def result = guard.guard(ctx) { throw failure }

        then:
        1 * ctx.report {
            verifyAll(it) {
                permanent
                message == "the extension ${extension.getClass().name} failed: java.lang.IllegalStateException: broken"
            }
        }
        0 * _

        expect:
        result == Optional.empty()
    }
}
