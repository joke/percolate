package io.github.joke.percolate.processor

import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

/**
 * {@link Diagnostic} seam, unit-tested directly: transient by default (design D14 of change
 * {@code decouple-engine-from-strategy-semantics}), with {@code asPermanent()} the sole opt-out.
 */
@Tag('unit')
class DiagnosticSpec extends Specification {

    def 'error is transient by default'() {
        when:
        def diagnostic = Diagnostic.error(Subjects.none(), 'oops')

        then:
        0 * _

        expect:
        !diagnostic.permanent
    }

    def 'error carries ERROR severity, its position and its message'() {
        def position = Subjects.none()

        when:
        def diagnostic = Diagnostic.error(position, 'oops')

        then:
        0 * _

        expect:
        with(diagnostic) {
            severity == Diagnostic.Severity.ERROR
            it.position.is(position)
            message == 'oops'
        }
    }

    def 'warning is transient and carries WARNING severity'() {
        when:
        def diagnostic = Diagnostic.warning(Subjects.none(), 'heads up')

        then:
        0 * _

        expect:
        with(diagnostic) {
            severity == Diagnostic.Severity.WARNING
            !permanent
        }
    }

    def 'asPermanent returns an equal diagnostic marked permanent, unchanged otherwise'() {
        def position = Subjects.none()
        def transient_ = Diagnostic.error(position, 'oops')

        when:
        def upgraded = transient_.asPermanent()

        then:
        0 * _

        expect:
        verifyAll(upgraded) {
            permanent
            severity == transient_.severity
            position.is(transient_.position)
            message == transient_.message
        }
        !transient_.permanent
    }
}
