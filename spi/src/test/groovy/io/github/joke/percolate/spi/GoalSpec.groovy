package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

/**
 * The options that a {@link Goal} gives by key.
 */
@Tag('unit')
class GoalSpec extends Specification {

    DirectiveInput format = DirectiveInput.scalar('format', 'iso', Subjects.none())
    DirectiveInput first = DirectiveInput.structured('enum', [source: 'A'], Subjects.none())
    DirectiveInput second = DirectiveInput.structured('enum', [source: 'B'], Subjects.none())
    Goal goal = Spy()

    def 'the options of the key #key are #expected.size()'() {
        when:
        def all = goal.options(key)

        then:
        1 * goal.options() >> [first, format, second]
        1 * goal.options(key)
        0 * _

        expect:
        all == expected.collect { this."$it" }

        where:
        key      | expected
        'enum'   | ['first', 'second']
        'format' | ['format']
        'zone'   | []
    }

    def 'the option of a key is the first one, or empty'() {
        when:
        def found = goal.option('enum')
        def missing = goal.option('zone')

        then:
        1 * goal.option('enum')
        1 * goal.option('zone')
        1 * goal.options('enum') >> [first, second]
        1 * goal.options('zone') >> []
        0 * _

        expect:
        found == Optional.of(first)
        missing.empty
    }
}
