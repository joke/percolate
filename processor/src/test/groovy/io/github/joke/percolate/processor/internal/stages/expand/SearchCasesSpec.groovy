package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.internal.graph.CostSettler
import io.github.joke.percolate.spi.ExpansionStrategy
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import javax.lang.model.util.Types
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

import java.util.function.Consumer

import static io.github.joke.percolate.processor.test.Graphs.FirstStrategy
import static io.github.joke.percolate.processor.test.Graphs.SecondStrategy
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The cases in which the answers of two strategies have an effect on each other (design D7 of change
 * {@code conversion-goals}). The strategies are mocks; the rules of the engine around the search are the real ones.
 */
@Tag('unit')
class SearchCasesSpec extends Specification {

    ExpansionStrategy first = Mock(FirstStrategy)
    ExpansionStrategy second = Mock(SecondStrategy)
    ResolveCtx ctx = Mock()
    Consumer<Diagnostic> report = Mock()

    GoalSearch search() {
        def goals = new GoalFactory(ctx, new TypeDepth(Stub(Types)))
        def admission = new RuleAdmission(ctx, goals, new CallRules(ctx), new ResultCheck(ctx))
        new GoalSearch([first, second], ctx, goals, admission, new SearchLimits(new TypeDepth(Stub(Types)), report))
    }

    def 'a rule that uses the source gives way to a rule for the declared children'() {
        def root = key(source: type('T'), target: type('T'), binding: binding(members: [name: binding(path: ['x'])]))
        def usesSource = rule('same', 1, Premise.source(type('T')))
        def assembles = rule('assemble', 1, Premise.member('name', type('N')))

        when:
        def node = search().search(root)

        then:
        1 * first.rules({ Goal goal -> goal.target() == type('T') }, ctx) >> Stream.of(usesSource)
        1 * second.rules({ Goal goal -> goal.target() == type('T') }, ctx) >> Stream.of(assembles)
        1 * first.rules({ Goal goal -> goal.target() == type('N') }, ctx) >> Stream.empty()
        1 * second.rules({ Goal goal -> goal.target() == type('N') }, ctx) >> Stream.empty()
        1 * ctx.fits(type('T'), type('T')) >> true
        0 * _

        expect:
        node.rules*.rule*.label == ['assemble']
        node.refusals == []
    }

    def 'a method that fits keeps the declared default for its argument'() {
        def root = key(target: type('T'), binding: binding(members: [(Goal.ARGUMENT): binding()]))
        def call = rule('method', 1, Premise.from(type('A')))
        def fallback = rule('default', 2, Premise.member(Goal.ARGUMENT, type('T')))

        when:
        def node = search().search(root)

        then:
        1 * first.rules(root, ctx) >> Stream.of(call)
        1 * second.rules(root, ctx) >> Stream.of(fallback)
        1 * first.rules({ Goal goal -> goal.target() == type('A') }, ctx) >> Stream.empty()
        1 * second.rules({ Goal goal -> goal.target() == type('A') }, ctx) >> Stream.empty()
        1 * first.rules({ Goal goal -> goal.text() == '() → T' }, ctx) >> Stream.empty()
        1 * second.rules({ Goal goal -> goal.text() == '() → T' }, ctx) >> Stream.empty()
        0 * _

        expect:
        verifyAll(node) {
            rules*.rule*.label == ['method', 'default']
            rules[0].operands[0].goal.get().goal.binding == root.binding
        }
    }

    def 'a strategy that asks for a deeper type each time ends with one error'() {
        when:
        def search = search()
        search.search(key(target: type('T')))

        then:
        _ * first.rules({ it instanceof Goal }, ctx) >> { Goal goal, ResolveCtx context ->
            Stream.of(rule('wrap', 1, Premise.from(type('List', goal.target()))))
        }
        _ * second.rules({ it instanceof Goal }, ctx) >> { Stream.empty() }
        1 * report.accept {
            it.message.startsWith("strategy ${FirstStrategy.name} demands List<List<T>>")
        }
        0 * _

        expect:
        search.nodes().size() == 2
    }

    def 'two strategies with the same label, types and cost are two routes'() {
        def root = key(source: type('A'), target: type('T'))
        def one = rule('same', 1, Premise.source(type('A')))

        when:
        def node = search().search(root)
        new CostSettler().settle([node])

        then:
        1 * first.rules(root, ctx) >> Stream.of(one)
        1 * second.rules(root, ctx) >> Stream.of(one)
        2 * ctx.fits(type('A'), type('A')) >> true
        0 * _

        expect:
        new CostSettler().cheapest(node).size() == 2
    }
}
