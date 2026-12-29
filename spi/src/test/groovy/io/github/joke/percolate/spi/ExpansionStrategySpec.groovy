package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

/**
 * A strategy that does not answer a question gives no answer to it.
 */
@Tag('unit')
class ExpansionStrategySpec extends Specification {

    ExpansionStrategy strategy = new ExpansionStrategy() {}

    def 'there is no rule by default'() {
        Goal goal = Mock()
        ResolveCtx ctx = Mock()

        when:
        def result = strategy.rules(goal, ctx)

        then:
        0 * _

        expect:
        result.toList() == []
    }

    def 'it declares no option by default'() {
        expect:
        strategy.options().toList() == []
    }
}
