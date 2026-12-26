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

    def 'there is no read by default'() {
        ResolveCtx ctx = Mock()

        when:
        def result = strategy.reads(TypeUse.nonNull(Mock(javax.lang.model.type.TypeMirror)), 'name', ctx)

        then:
        0 * _

        expect:
        result.toList() == []
    }

    def 'there is no form of construction and no property by default'() {
        ResolveCtx ctx = Mock()
        def type = TypeUse.nonNull(Mock(javax.lang.model.type.TypeMirror))

        when:
        def shapes = strategy.shapes(type, ctx)
        def properties = strategy.properties(type, ctx)

        then:
        0 * _

        expect:
        shapes.toList() == []
        properties.toList() == []
    }

    def 'it declares no option by default'() {
        expect:
        strategy.options().toList() == []
    }
}
