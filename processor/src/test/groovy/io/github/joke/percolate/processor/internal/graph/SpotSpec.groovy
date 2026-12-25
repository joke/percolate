package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Premise
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The place of a goal in one plan, as an error names it.
 */
@Tag('unit')
class SpotSpec extends Specification {

    Spot root = Spot.root('map(A)')

    def 'the return value is a declared place without elements'() {
        expect:
        root.description() == 'the return value in map(A)'
        root.label() == 'tgt[]'
        root.declared
        !root.element
    }

    def 'a premise of the kind #kind stands at #description'() {
        def spot = root.of(new Operand(premise, Optional.empty()))

        expect:
        spot.description() == description
        spot.declared == declared

        where:
        kind      | premise                                    || description                        | declared
        'FROM'    | Premise.from(type('A'))                    || 'the return value in map(A)'       | false
        'EACH'    | Premise.each(type('A'), type('B'))         || 'an element of the return value in map(A)' | true
        'PRESENT' | Premise.present(type('A'), type('B'))      || 'the return value in map(A)'       | true
        'MEMBER'  | Premise.member('name', type('A'))          || "the target 'name' in map(A)"      | true
    }

    def 'a member below another keeps the full path'() {
        def spot = root.member('a').member('b')

        expect:
        spot.description() == "the target 'a.b' in map(A)"
        spot.label() == 'tgt[a.b]'
    }

    def 'a member of an element keeps the target that contains the elements'() {
        def spot = root.member('list')
                .of(new Operand(Premise.each(type('A'), type('B')), Optional.empty()))
                .member('name')

        expect:
        spot.description() == "an element of the target 'list' in map(A)"
        spot.label() == 'tgt[name]'
        spot.element
    }

    def 'the argument of a default stands at the place of the target'() {
        expect:
        root.member('a').member(Goal.ARGUMENT).label() == 'tgt[a]'
    }
}
