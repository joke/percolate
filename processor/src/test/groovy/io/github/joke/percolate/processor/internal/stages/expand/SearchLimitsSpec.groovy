package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.Subjects
import javax.lang.model.util.Types
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.function.Consumer

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.FirstStrategy
import static io.github.joke.percolate.processor.test.Graphs.SecondStrategy
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * What no strategy is permitted to do.
 */
@Tag('unit')
class SearchLimitsSpec extends Specification {

    Consumer<Diagnostic> report = Mock()
    @Subject
    SearchLimits limits = new SearchLimits(new TypeDepth(Stub(Types)), report)

    def 'a negative weight is a permanent error that names the strategy one time'() {
        def message = "strategy ${FirstStrategy.name} offers the negative weight -1. A weight is 0 or more".toString()

        when:
        def results = [limits.permitsWeight(FirstStrategy, -1), limits.permitsWeight(FirstStrategy, -1)]

        then:
        1 * report.accept(Diagnostic.error(Subjects.none(), message).asPermanent())
        0 * _

        expect:
        results == [false, false]
    }

    def 'each strategy gets its own error'() {
        when:
        limits.permitsWeight(FirstStrategy, -1)
        limits.permitsWeight(SecondStrategy, -2)

        then:
        1 * report.accept { it.message.contains(FirstStrategy.name) }
        1 * report.accept { it.message.contains(SecondStrategy.name) }
        0 * _
    }

    def 'a weight of zero or more is permitted'() {
        when:
        def permitted = limits.permitsWeight(FirstStrategy, 0)

        then:
        0 * _

        expect:
        permitted
    }

    def 'a premise one level above the deepest declared type is permitted'() {
        def subject = rule('wrap', 1, Premise.from(type('List', type('A'))))

        when:
        def permitted = limits.permitsDepth(key(ceiling: 1), FirstStrategy, subject)

        then:
        0 * _

        expect:
        permitted
    }

    def 'a premise that is nested deeper is an error that names the type'() {
        def deep = type('List', type('List', type('A')))
        def subject = rule('wrap', 1, Premise.from(deep))

        when:
        def permitted = limits.permitsDepth(key(ceiling: 1), FirstStrategy, subject)

        then:
        1 * report.accept {
            verifyAll(it) {
                message.startsWith("strategy ${FirstStrategy.name} demands List<List<A>> to make Target")
                permanent
            }
        }
        0 * _

        expect:
        !permitted
    }

    def 'the parameters of a called method are declared types'() {
        def deep = type('List', type('List', type('A')))
        def subject = rule('call', 1, Premise.from(deep)).calling(call(method('m', null)))

        when:
        def permitted = limits.permitsDepth(key(ceiling: 1), FirstStrategy, subject)

        then:
        0 * _

        expect:
        permitted
    }

    def 'only a premise that creates a goal demands its types'() {
        expect:
        limits.demanded(premise).collect() == demanded

        where:
        premise                                  | demanded
        Premise.from(type('A'))                  | [type('A')]
        Premise.each(type('E'), type('T'))       | [type('T'), type('E')]
        Premise.present(type('C'), type('T'))    | [type('T'), type('C')]
        Premise.member('m', type('A'))           | []
        Premise.source(type('A'))                | []
        Premise.named('n', type('A'), 'k')       | []
    }
}
