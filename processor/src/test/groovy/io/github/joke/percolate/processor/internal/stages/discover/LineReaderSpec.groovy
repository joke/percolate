package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.ResolvedMethod

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.bind
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives

/** One line for each target, with the source of its argument for a default. */
@Tag('unit')
class LineReaderSpec extends Specification {

    LineReader reader = new LineReader(new TargetPaths())
    ResolvedMethod method = new ResolvedMethod(null, null, [], [])

    def 'each target has one line, and a default takes the source of its argument'() {
        def binds = [bind('a', 'p.x'), bind('b'), bind("b.${Goal.ARGUMENT}", 'p.y'), bind('c'), bind('a', 'p.x')]

        when:
        def lines = reader.lines(directives(method, [binds: binds]))

        then:
        0 * _

        expect:
        lines == [new Line(['a'], ['p', 'x']), new Line(['b'], ['p', 'y']), new Line(['c'], [])]
    }

    def 'a line starts at a parameter if its source does: #source'() {
        expect:
        new Line(['a'], source).startsAt('p') == starts

        where:
        source     | starts
        ['p', 'x'] | true
        ['p']      | true
        ['q', 'x'] | false
        []         | false
    }
}
