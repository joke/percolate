package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The refusals that explain a gap.
 */
@Tag('unit')
class GapReasonsSpec extends Specification {

    @Subject
    GapReasons reasons = new GapReasons(new UnreachedGoals(new PlanWalk()))

    static Refusal refusal(final String text, final boolean fallback = false) {
        Refusal.of(Subjects.none(), text).asFallback(fallback)
    }

    static GapChain.Link link(final goal, final Spot spot = Spot.root('m')) {
        new GapChain.Link(goal, spot, Optional.empty())
    }

    def 'the reasons of the nearest goal with one win over fallbacks, in the order of the texts'() {
        def root = node()
        def missing = node(number: 1)
        land(root, rule('a', 1, Premise.member('x', type('C'))), [missing])
        root.refusals.add(refusal('far', true))
        missing.refusals.addAll([refusal('real'), refusal('real'), refusal('other')])

        expect:
        reasons.of(link(root), link(missing, Spot.root('m').member('x'))).keySet() as List == ['other', 'real']
    }

    def 'a fallback counts only at the place of the gap'() {
        def root = node()
        def missing = node(number: 1)
        land(root, rule('a', 1, Premise.member('x', type('C'))), [missing])
        root.refusals.add(refusal('at the root', true))
        missing.refusals.add(refusal('at the gap', true))

        expect:
        reasons.of(link(root), link(missing, Spot.root('m').member('x'))).keySet() as List == ['at the gap']
    }

    def 'the own reason of a built target is no cause if one of its parts is missing: #built'() {
        def root = node(binding: binding(members: built ? [x: binding()] : [:]))
        def part = node(number: 1)
        land(root, rule('a', 1, Premise.member('x', type('C'))), [part])
        root.refusals.add(refusal('root'))

        expect:
        reasons.of(link(root), link(part)).keySet() as List == expected

        where:
        built | expected
        true  | []
        false | ['root']
    }

    def 'a refusal that is silent at its place is no reason, and each one keeps its place'() {
        def root = node()
        root.refusals.add(Refusal.at { Optional.empty() })

        expect:
        reasons.texts([(root): Spot.root('m')]) { true } == [:]
        reasons.of(link(root), link(root)) == [:]
    }

    def 'two spots are one place if the path and the parts are equal: #path, #parts'() {
        def spot = new Spot('m', [], ['a'], ['a'], true)

        expect:
        reasons.isAt(spot, new Spot('m', parts, path, path, false)) == expected

        where:
        path  | parts     | expected
        ['a'] | []        | true
        ['b'] | []        | false
        ['a'] | ['value'] | false
    }
}
