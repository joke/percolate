package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.Access
import io.github.joke.percolate.processor.internal.graph.GoalKey
import io.github.joke.percolate.processor.internal.graph.Binding
import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.conversion.RuleStrategy
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.accessor.Read
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.construction.Shape
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes
import io.github.joke.percolate.processor.internal.stages.resolve.SourceReads
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.function.Consumer
import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.FirstStrategy
import static io.github.joke.percolate.processor.test.Graphs.SecondStrategy
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The search for each goal that a root needs: what it asks, what it keeps and which goals it creates.
 */
@Tag('unit')
class GoalSearchSpec extends Specification {

    RuleStrategy strategy = Mock(FirstStrategy)
    ResolveCtx ctx = Mock()
    GoalFactory goals = Mock()
    Structure structure = Mock()
    RuleAdmission admission = Mock()
    SearchLimits limits = Mock()
    Shapes shapes = Mock()
    SourceReads sourceReads = Mock()
    @Subject
    NamedGoals namedGoals = Mock()
    Accesses accesses = Mock()
    NullContradiction contradiction = Mock()
    GoalSearch search = new GoalSearch(
            new Answers([], [strategy]), shapes, sourceReads, ctx, goals, structure, admission, limits, namedGoals, accesses, contradiction)

    GoalKey root = key(source: type('A'), target: type('T'))

    def 'a goal is asked one time, and equal goals are one'() {
        when:
        def node = search.search(root)
        def again = search.search(key(source: type('A'), target: type('T')))

        then:
        1 * strategy.rules(root, ctx) >> Stream.empty()
        1 * contradiction.refusalOf(root, []) >> Optional.empty()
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
        1 * contradiction.refusalOf(root, [offered]) >> Optional.empty()
        1 * limits.permitsWeight(strategy.getClass(), 1) >> true
        1 * structure.select(root, [offer(offered)]) { it instanceof Consumer } >> [offer(offered)]
        1 * admission.refusalOf(root, offered) >> Optional.empty()
        1 * admission.isNamedCall(root, offered) >> false
        1 * admission.applies(root, offered) >> true
        1 * limits.permitsDepth(root, strategy.getClass(), offered) >> true
        1 * goals.premiseGoal(root, offered, premise) >> Optional.of(needed)
        1 * strategy.rules(needed, ctx) >> Stream.empty()
        1 * contradiction.refusalOf(needed, []) >> Optional.empty()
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

    def 'the refusal of a method that excluded a conversion gets the hint'() {
        def offered = rule('find')
        def refused = Refusal.of(Subjects.none(), 'by the engine')
        def hinted = Refusal.of(Subjects.none(), 'with a hint')
        def node = search.nodeOf(root)

        when:
        search.weigh(node, offer(offered).withExcluding(true))

        then:
        1 * admission.refusalOf(root, offered) >> Optional.of(refused)
        1 * admission.hinted(offered, refused) >> hinted
        0 * _

        expect:
        node.refusals == [hinted]
    }

    def 'a rule with a weight that is not permitted, or that does not apply, is dropped'() {
        def heavy = rule('heavy', -1)
        def useless = rule('useless')

        when:
        def node = search.search(root)

        then:
        1 * strategy.rules(root, ctx) >> Stream.of(heavy, useless)
        1 * contradiction.refusalOf(root, [heavy, useless]) >> Optional.empty()
        1 * limits.permitsWeight(strategy.getClass(), -1) >> false
        1 * limits.permitsWeight(strategy.getClass(), 1) >> true
        1 * structure.select(root, [offer(useless)]) { it instanceof Consumer } >> [offer(useless)]
        1 * admission.refusalOf(root, useless) >> Optional.empty()
        1 * admission.isNamedCall(root, useless) >> false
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
        1 * contradiction.refusalOf(root, [offered]) >> Optional.empty()
        1 * limits.permitsWeight(strategy.getClass(), 1) >> true
        1 * structure.select(root, [offer(offered)]) { it instanceof Consumer } >> [offer(offered)]
        1 * admission.refusalOf(root, offered) >> Optional.empty()
        1 * admission.isNamedCall(root, offered) >> false
        1 * admission.applies(root, offered) >> true
        1 * limits.permitsDepth(root, strategy.getClass(), offered) >> false
        0 * _

        expect:
        node.rules == []
    }

    def 'a goal with a path asks for the accessors of the first segment'() {
        def reading = key(source: type('A'), path: ['name'], target: type('T'))
        def read = Read.withoutMember('getter', 1, CODE, type('B'))
        def rest = key(source: type('B'), target: type('T'))
        def access = new Access(rule('read', 0), Optional.empty(), type('B'))

        when:
        def node = search.search(reading)

        then:
        1 * sourceReads.reads(type('A'), 'name', ctx) >> Stream.of(new SourceReads.Found(strategy.getClass(), read))
        1 * limits.permitsWeight(strategy.getClass(), 1) >> true
        1 * goals.after(reading, read) >> rest
        1 * accesses.of(reading, type('A'), read) >> Stream.of([access])
        1 * strategy.rules(rest, ctx) >> Stream.empty()
        1 * contradiction.refusalOf(rest, []) >> Optional.empty()
        1 * structure.select(rest, []) { it instanceof Consumer } >> []
        0 * _

        expect:
        verifyAll(node.rules[0]) {
            rule.label == 'getter'
            rule.premises*.kind == [Premise.Kind.SOURCE]
            operands[0].goal.empty
            operands[1].goal.get().goal == rest
            it.accesses == [access]
        }
    }

    def 'a goal with a path and no source asks nobody'() {
        when:
        search.search(key(path: ['name']))

        then:
        0 * _
    }

    def 'a goal without declared parts keeps the offers of the strategies'() {
        def offers = [offer(Rule.of(Rule.Kind.BUILD, 'x', 1, CODE))]

        when:
        def built = search.built(root, offers)

        then:
        0 * _

        expect:
        built.is(offers)
    }

    def 'a built goal gets the assembly of the shape for the declared parts, and no other way to build it'() {
        def goal = key(target: type('T'), binding: binding(members: [b: binding(), a: binding()]))
        def other = offer(Rule.of(Rule.Kind.USE, 'use', 1, CODE))
        def assembly = Rule.of(Rule.Kind.BUILD, 'assembly', 1, CODE)
        def supplied = []
        def properties = [Property.optional('a', type('N')), Property.optional('b', type('N'))]
        def shape = Shape.of(Shape.SETTERS, properties) { supplied.addAll(it); assembly }

        when:
        def built = search.built(goal, [offer(Rule.of(Rule.Kind.BUILD, 'x', 1, CODE)), other])

        then:
        1 * shapes.of(type('T'), ctx) >> Optional.of(new Shapes.Form(SecondStrategy, shape))
        0 * _

        expect:
        built == [other, new Structure.Offer(SecondStrategy, assembly)]
        supplied*.name == ['b', 'a']
    }

    def 'a type without a shape, or with a refused one, gets no assembly'() {
        def goal = key(target: type('T'), binding: binding(members: [a: binding()]))

        when:
        def without = search.built(goal, [])
        def refused = search.built(goal, [])

        then:
        2 * shapes.of(type('T'), ctx) >>> [
                Optional.empty(), Optional.of(new Shapes.Form(SecondStrategy, Shape.refused(1, 'no')))]
        0 * _

        expect:
        without == []
        refused == []
    }

    def 'a supplied property has the type that its source selects, else its first type'() {
        def shape = Shape.of(Shape.SETTERS, [
                Property.optional('a', type('N')).overloaded([type('M')]), Property.optional('b', type('N'))]) { null }
        def declared = new Binding([], [a: binding(), b: binding()], [], false, [] as Set, [a: type('M')])

        when:
        def supplied = search.supplied(declared, shape)

        then:
        0 * _

        expect:
        supplied*.name == ['a', 'b']
        supplied*.type == [type('M'), type('N')]
    }

    def 'a named call lands with a goal for each value, and one for a result that is not the target: #assignable'() {
        def root = search.nodeOf(key(source: type('S'), target: type('T')))
        def call = Rule.of(Rule.Kind.CALL, 'call', 1, CODE, Premise.from(type('P'))).returning(type('R'))
        def argument = key(target: type('P'))
        def result = key(target: type('T'), source: type('R'))

        when:
        search.landNamed(root, FirstStrategy, call)

        then:
        1 * goals.isPassed(root.goal, call, call.premises[0]) >> false
        1 * namedGoals.argument(root.goal, type('P')) >> argument
        1 * ctx.isAssignable(type('R'), type('T')) >> assignable
        rest * namedGoals.result(root.goal, type('R')) >> result
        0 * _

        expect:
        root.rules.first().needs()*.goal == (assignable ? [argument] : [argument, result])

        where:
        assignable | rest
        true       | 0
        false      | 1
    }

    def 'an argument that the source is needs no goal'() {
        def goal = key(source: type('P'))
        def call = Rule.of(Rule.Kind.CALL, 'call', 1, CODE, Premise.from(type('P')))

        when:
        def needed = search.argument(goal, call, call.premises[0])

        then:
        1 * goals.isPassed(goal, call, call.premises[0]) >> true
        0 * _

        expect:
        needed.empty
    }


    def 'an argument by name gets its goal as each premise does'() {
        def goal = key()
        def call = Rule.of(Rule.Kind.CALL, 'call', 1, CODE, Premise.input('p', type('P')))

        when:
        def needed = search.argument(goal, call, call.premises[0])

        then:
        1 * goals.premiseGoal(goal, call, call.premises[0]) >> Optional.empty()
        0 * _

        expect:
        needed.empty
    }
    def 'a parameter of another type is a goal of the search'() {
        def goal = key()
        def call = Rule.of(Rule.Kind.CALL, 'call', 1, CODE, Premise.input('p', type('P')))
        def argument = key(source: type('A'), target: type('P'))

        when:
        def needed = search.argument(goal, call, call.premises[0])

        then:
        1 * goals.premiseGoal(goal, call, call.premises[0]) >> Optional.of(argument)
        0 * _

        expect:
        needed.get().goal == argument
    }


    def 'percolate explains an absent source after the strategies, if none refused the goal: #refused'() {
        def node = search.nodeOf(root)
        def offered = rule('convert')
        def explanation = Refusal.of(Subjects.none(), 'the source can be null')
        node.refusals.addAll(refused)

        when:
        search.explain(node, [offer(offered)])

        then:
        asked * contradiction.refusalOf(root, [offered]) >> Optional.of(explanation)
        0 * _

        expect:
        node.refusals == (asked == 1 ? [explanation] : refused)

        where:
        refused                                   | asked
        []                                        | 1
        [Refusal.of(Subjects.none(), 'by a strategy')] | 0
    }

    private Structure.Offer offer(final Rule rule) {
        new Structure.Offer(strategy.getClass(), rule)
    }
}
