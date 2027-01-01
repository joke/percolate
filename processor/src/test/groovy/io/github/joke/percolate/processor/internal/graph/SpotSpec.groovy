package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.conversion.Premise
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

    def 'each part is named from the inside to the outside: #parts'() {
        def spot = new Spot('m', parts, ['a'], [], true)

        expect:
        spot.what() == expected
        spot.description() == "${expected} in m"

        where:
        parts                | expected
        []                   | "the target 'a'"
        ['element']          | "an element of the target 'a'"
        ['key']              | "a key of the target 'a'"
        ['element', 'value'] | "a value of an element of the target 'a'"
        ['value', 'element'] | "an element of a value of the target 'a'"
    }

    def 'a key of an element has the parts from the outside to the inside'() {
        def spot = root.of(new Operand(Premise.each(type('A'), type('B')), Optional.empty()))
                .of(new Operand(Premise.each('key', type('A'), type('B')), Optional.empty()))

        expect:
        spot.parts == ['element', 'key']
        spot.element
    }

    def 'the return value has no target name'() {
        expect:
        root.what() == 'the return value'
    }

    def 'an argument of a named method has a place of its own'() {
        def spot = Spot.root('m').of(new Operand(Premise.input('settings', type('S')), Optional.empty()))

        expect:
        spot.argument == 'settings'
        spot.what() == "the argument 'settings' of the return value"
        spot.element
        spot.declared
        spot.of(new Operand(Premise.each(type('E'), type('T')), Optional.empty())).what() ==
                "an element of the argument 'settings' of the return value"
    }

    def 'the argument of a default stands at the place of the target'() {
        expect:
        root.member('a').member(Goal.ARGUMENT).label() == 'tgt[a]'
    }

    def 'the argument of a default is a declaration of the author'() {
        expect:
        Spot.root('map(A)').member(Goal.ARGUMENT).declared
    }
}
