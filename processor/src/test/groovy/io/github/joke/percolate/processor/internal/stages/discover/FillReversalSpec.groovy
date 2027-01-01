package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subject
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.bind
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.fill
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.ignored
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.path

/** The mappings of equal names in the other direction, and what they do not supply. */
@Tag('unit')
class FillReversalSpec extends Specification {

    FillReversal fills = new FillReversal(new TargetPaths())

    Subject subject = Mock()
    ExecutableElement element = Stub()
    Name name = Stub()
    ResolvedMethod method = new ResolvedMethod(element, null, [], [])
    Derived derived = new Derived()

    def setup() {
        element.simpleName >> name
        name.toString() >> 'to'
    }

    Reversed reversed(Map first, Map own = [:]) {
        new Reversed(directives(method, first), directives(method, own), 'p', 'dto', [] as Set, subject)
    }

    Fill derivedFill(String target, String source, Set excluded = []) {
        new Fill(path(target), path(source), [], subject, true, excluded)
    }

    def 'a fill from #source into "#target" fills "#back" from #from'() {
        when:
        fills.reverse(reversed([fills: [fill(target, source)]]), [], derived)

        then:
        0 * _

        expect:
        derived.fills == [derivedFill(back, from)]

        where:
        target | source    | back | from
        ''     | ''        | ''   | 'dto'
        ''     | 'p'       | ''   | 'dto'
        'name' | 'p'       | ''   | 'dto.name'
        ''     | 'p.name'  | 'name' | 'dto'
    }

    def 'a fill from a different parameter, and one of an argument, give none'() {
        def given = [fills: [fill('', 'tenant'), fill("a.${Goal.ARGUMENT}", 'p')]]

        when:
        fills.reverse(reversed(given), [], derived)

        then:
        0 * _

        expect:
        derived.fills == []
        derived.errors == []
    }

    def 'a fill with over cannot be reversed'() {
        when:
        fills.reverse(reversed([fills: [fill('', 'p', 'q')]]), [], derived)

        then:
        0 * _

        expect:
        derived.fills == []
        derived.errors == ["'to()' takes equal names from two objects, which cannot be reversed"]
    }

    def 'an own declaration replaces the derived fill: #what'() {
        when:
        fills.reverse(reversed([fills: [fill('', 'p.name')]], own), [], derived)

        then:
        0 * _

        expect:
        derived.fills == []

        where:
        what                   | own
        'a mapping at it'      | [fills: [fill('name', 'dto')]]
        'a source at it'       | [binds: [bind('name', 'dto.x')]]
        'a source around it'   | [binds: [bind('', 'dto.x')]]
        'an ignored target'    | [ignored: [ignored('name')]]
    }

    def 'an own declaration inside of the target keeps the derived fill'() {
        expect:
        !fills.isOwn(directives(method, [binds: [bind('name.first', 'dto.x')], fills: [fill('other', 'dto')]]), ['name'])
    }

    def 'a property that the first method filled in a different way is not supplied'() {
        def lines = [
                new Line(['renamed'], ['p', 'nickname']),
                new Line(['same'], ['p', 'same']),
                new Line(['constant'], []),
                new Line(['part', 'x'], ['p', 'part', 'x']),
                new Line(['elsewhere'], ['p', 'inner', 'elsewhere'])]
        def first = directives(method, [ignored: [ignored('skipped')], fills: [fill('nested', 'p.home'), fill('', 'p')]])

        expect:
        fills.excluded(first, lines, [], ['p']) ==
                ['renamed', 'constant', 'part', 'elsewhere', 'skipped', 'nested'] as Set
    }

    def 'below a target, only what is named inside of it is not supplied'() {
        def lines = [new Line(['name', 'a'], ['p', 'x']), new Line(['name', 'b'], ['p', 'b']), new Line(['c'], [])]

        expect:
        fills.excluded(directives(method), lines, ['name'], ['p']) == ['a'] as Set
    }
}
