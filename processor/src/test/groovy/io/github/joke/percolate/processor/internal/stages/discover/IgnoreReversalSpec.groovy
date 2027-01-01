package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.IgnoredPath
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subject

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.fill
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.ignored
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.path

/** The sources that the reverse does not need. */
@Tag('unit')
class IgnoreReversalSpec extends Specification {

    IgnoreReversal ignores = new IgnoreReversal(new TargetPaths())

    Subject subject = Mock()
    ResolvedMethod method = new ResolvedMethod(null, null, [], [])
    Derived derived = new Derived()

    Reversed reversed(Map first) {
        new Reversed(directives(method, first), directives(method), 'p', 'dto', ['tenant'] as Set, subject)
    }

    IgnoredPath lenient(String source) {
        new IgnoredPath(path(source), subject, true)
    }

    def 'a constant, an ambient value and an ignored target are ignored sources'() {
        def lines = [new Line(['kind'], []), new Line(['client'], ['tenant', 'id']), new Line(['name'], ['p', 'name'])]

        when:
        ignores.reverse(reversed([ignored: [ignored('version')]]), lines, derived)

        then:
        0 * _

        expect:
        derived.ignored == [lenient('dto.kind'), lenient('dto.client'), lenient('dto.version')]
    }

    def 'an object with no value of the parameter is left out as a whole'() {
        def lines = [new Line(['meta', 'kind'], []), new Line(['meta', 'other'], [])]

        when:
        ignores.reverse(reversed([:]), lines, derived)

        then:
        0 * _

        expect:
        derived.ignored == [lenient('dto.meta.kind'), lenient('dto.meta'), lenient('dto.meta.other')]
    }

    def 'an object with a value of the parameter is not left out: #name'() {
        def lines = [new Line(['meta', 'kind'], [])] + extra

        when:
        ignores.reverse(reversed([fills: fills]), lines, derived)

        then:
        0 * _

        expect:
        derived.ignored == [lenient('dto.meta.kind')]

        where:
        name    | extra                                    | fills
        'bound' | [new Line(['meta', 'name'], ['p', 'n'])] | []
        'filled' | []                                      | [fill('meta', 'p')]
    }
}
