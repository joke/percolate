package io.github.joke.percolate.spi.conversion

import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.directive.DirectiveInput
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
    Goal goal = { -> [first, format, second] } as Goal

    def 'the options of the key #key are #expected'() {
        when:
        def all = goal.options(key)

        then:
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
        expect:
        goal.option('enum') == Optional.of(first)
        goal.option('zone').empty
    }

    def 'a goal names no method and no branch unless it says so'() {
        expect:
        goal.using().empty
        goal.branches() == []
        !goal.hasNamedArguments()
    }
}
