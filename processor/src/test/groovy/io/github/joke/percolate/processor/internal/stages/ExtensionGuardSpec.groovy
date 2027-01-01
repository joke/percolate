package io.github.joke.percolate.processor.internal.stages

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.StepOrigin
import io.github.joke.percolate.spi.Extension
import io.github.joke.percolate.spi.method.ResolvedMethod
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name

/**
 * An exception of an extension becomes an error of the method that names the extension.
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

    def 'an error that carries its origin names it, and no other error does'() {
        expect:
        guard.origin(new IllegalStateException('broken', new StepOrigin(Base))) == Optional.of(Base.name)
        guard.origin(new IllegalStateException('broken', new IllegalStateException())) == Optional.empty()
        guard.origin(new IllegalStateException('broken')) == Optional.empty()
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
    def 'a frame of a superclass with a role names the extension that inherits it'() {
        def heir = new Heir()

        expect:
        new ExtensionGuard([extension, heir]).blamed(thrownIn(frame)) == Optional.of(Heir.name)

        where:
        frame << [Base.name, Base.name + '$Helper']
    }

    def 'a frame of a shared superclass names each extension that inherits it'() {
        expect:
        new ExtensionGuard([new Heir(), new SecondHeir()]).blamed(thrownIn(Base.name)) ==
                Optional.of("${Heir.name} or ${SecondHeir.name}" as String)
    }

    def 'a registered class is named before the classes that inherit it'() {
        expect:
        new ExtensionGuard([new Heir(), new Base()]).blamed(thrownIn(Base.name)) == Optional.of(Base.name)
    }

    def 'a nested extension is named, and not the extension that contains it'() {
        expect:
        new ExtensionGuard([new Base(), new Base.Nested()]).blamed(thrownIn(Base.Nested.name + frame)) ==
                Optional.of(Base.Nested.name)

        where:
        frame << ['', '$1']
    }

    def 'a superclass without a role does not name its heirs'() {
        expect:
        new ExtensionGuard([new OfPlain()]).blamed(thrownIn(Plain.name)) == Optional.empty()
    }

    static class Base implements Extension {
        static class Nested implements Extension {}
    }

    static class Heir extends Base {}

    static class SecondHeir extends Base {}

    static class Plain {}

    static class OfPlain extends Plain implements Extension {}
}
