package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.GoalKey
import io.github.joke.percolate.spi.ExpansionStrategy
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Read
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.function.Consumer
import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.FirstStrategy
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The search for each goal that a root needs: what it asks, what it keeps and which goals it creates.
 */
@Tag('unit')
class GoalSearchSpec extends Specification {

    ExpansionStrategy strategy = Mock(FirstStrategy)
    ResolveCtx ctx = Mock()
    GoalFactory goals = Mock()
    Structure structure = Mock()
    RuleAdmission admission = Mock()
    SearchLimits limits = Mock()
    @Subject
    GoalSearch search = new GoalSearch([strategy], ctx, goals, structure, admission, limits)

    GoalKey root = key(source: type('A'), target: type('T'))

    def 'a goal is asked one time, and equal goals are one'() {
        when:
        def node = search.search(root)
        def again = search.search(key(source: type('A'), target: type('T')))

        then:
        1 * strategy.rules(root, ctx) >> Stream.empty()
        1 * structure.select(root, []) { it instanceof Consumer } >> []
        0 * _

        expect:
        again.is(node)
        search.nodes() as List == [node]
    }

    def 'the goals are numbered in the order of their creation'() {
        def first = search.nodeOf(root)
        def second = search.nodeOf(key(target: type('U')))

        expect:
        [first.number, second.number] == [0, 1]
        search.nodes() as List == [first, second]
    }

    def 'an offered rule that is admitted lands with a goal for each premise'() {
        def premise = Premise.from(type('B'))
        def offered = rule('convert', 1, premise)
        def needed = key(source: type('A'), target: type('B'))

        when:
        def node = search.search(root)

        then:
        1 * strategy.rules(root, ctx) >> Stream.of(offered)
        1 * limits.permitsWeight(strategy.getClass(), 1) >> true
        1 * structure.select(root, [offer(offered)]) { it instanceof Consumer } >> [offer(offered)]
        1 * admission.refusalOf(root, offered) >> Optional.empty()
        1 * admission.applies(root, offered) >> true
        1 * limits.permitsDepth(root, strategy.getClass(), offered) >> true
        1 * goals.premiseGoal(root, offered, premise) >> Optional.of(needed)
        1 * strategy.rules(needed, ctx) >> Stream.empty()
        1 * structure.select(needed, []) { it instanceof Consumer } >> []
        0 * _

        expect:
        node.rules*.rule == [offered]
        node.rules[0].operands[0].goal.get().goal == needed
        node.rules[0].operands[0].goal.get().users == [node.rules[0]]
    }

    def 'a refusal is kept at the goal'() {
        def refusal = Refusal.of(Subjects.none(), 'no')
        def offered = rule('convert')
        def refused = Refusal.of(Subjects.none(), 'by the engine')

        when:
        def node = search.search(root)

        then:
        1 * strategy.rules(root, ctx) >> Stream.of(refusal, offered)
        1 * limits.permitsWeight(strategy.getClass(), 1) >> true
        1 * structure.select(root, [offer(offered)]) { it instanceof Consumer } >> [offer(offered)]
        1 * admission.refusalOf(root, offered) >> Optional.of(refused)
        0 * _

        expect:
        node.refusals == [refusal, refused]
        node.rules == []
    }

    def 'a rule with a weight that is not permitted, or that does not apply, is dropped'() {
        def heavy = rule('heavy', -1)
        def useless = rule('useless')

        when:
        def node = search.search(root)

        then:
        1 * strategy.rules(root, ctx) >> Stream.of(heavy, useless)
        1 * limits.permitsWeight(strategy.getClass(), -1) >> false
        1 * limits.permitsWeight(strategy.getClass(), 1) >> true
        1 * structure.select(root, [offer(useless)]) { it instanceof Consumer } >> [offer(useless)]
        1 * admission.refusalOf(root, useless) >> Optional.empty()
        1 * admission.applies(root, useless) >> false
        0 * _

        expect:
        node.rules == []
    }

    def 'a rule that demands a type that is too deep is dropped'() {
        def offered = rule('wrap', 1, Premise.from(type('B')))

        when:
        def node = search.search(root)

        then:
        1 * strategy.rules(root, ctx) >> Stream.of(offered)
        1 * limits.permitsWeight(strategy.getClass(), 1) >> true
        1 * structure.select(root, [offer(offered)]) { it instanceof Consumer } >> [offer(offered)]
        1 * admission.refusalOf(root, offered) >> Optional.empty()
        1 * admission.applies(root, offered) >> true
        1 * limits.permitsDepth(root, strategy.getClass(), offered) >> false
        0 * _

        expect:
        node.rules == []
    }

    def 'a goal with a path asks for the accessors of the first segment'() {
        def reading = key(source: type('A'), path: ['name'], target: type('T'))
        def read = new Read('getter', 1, CODE, type('B'))
        def rest = key(source: type('B'), target: type('T'))

        when:
        def node = search.search(reading)

        then:
        1 * strategy.reads(type('A'), 'name', ctx) >> Stream.of(read)
        1 * limits.permitsWeight(strategy.getClass(), 1) >> true
        1 * goals.after(reading, read) >> rest
        1 * strategy.rules(rest, ctx) >> Stream.empty()
        1 * structure.select(rest, []) { it instanceof Consumer } >> []
        0 * _

        expect:
        verifyAll(node.rules[0]) {
            rule.label == 'getter'
            rule.premises*.kind == [Premise.Kind.SOURCE]
            operands[0].goal.empty
            operands[1].goal.get().goal == rest
        }
    }

    def 'a goal with a path and no source asks nobody'() {
        when:
        search.search(key(path: ['name']))

        then:
        0 * _
    }

    private Structure.Offer offer(final Rule rule) {
        new Structure.Offer(strategy.getClass(), rule)
    }
}
