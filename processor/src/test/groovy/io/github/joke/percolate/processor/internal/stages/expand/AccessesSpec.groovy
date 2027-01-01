package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.Access
import io.github.joke.percolate.processor.internal.stages.resolve.SourceReads
import io.github.joke.percolate.spi.conversion.Decline
import io.github.joke.percolate.spi.conversion.RuleStrategy
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.accessor.Read
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.FirstStrategy
import static io.github.joke.percolate.processor.test.Graphs.SecondStrategy
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/** How the value of a read is made from its parent, also from one that can be absent. */
@Tag('unit')
class AccessesSpec extends Specification {

    RuleStrategy first = Mock(FirstStrategy)
    RuleStrategy second = Mock(SecondStrategy)
    SourceReads sourceReads = Mock()
    ResolveCtx ctx = Mock()
    GoalFactory goals = Mock()
    SearchLimits limits = Mock()
    Accesses accesses = new Accesses(new Answers([], [first, second]), sourceReads, ctx, goals, limits)

    Codegen weave = Mock()

    def from = nullable('A')
    def goal = key(source: nullable('A'), target: nullable('B'))

    Rule guard(final int weight = 1, final Rule.Kind kind = Rule.Kind.PRESENT) {
        Rule.of(kind, 'present', weight, weave, Premise.source(from), Premise.present(type('A'), nullable('B')))
    }

    def 'a value that is present is read as it is'() {
        def read = Read.withoutMember('name()', 3, CODE, type('B'))
        def parent = type('A')

        when:
        def found = accesses.of(goal, parent, read).toList()

        then:
        1 * sourceReads.value(parent, ctx) >> parent
        1 * sourceReads.unwrap(parent, ctx) >> Optional.empty()
        0 * _

        expect:
        verifyAll(found[0][0]) {
            guard.empty
            result == type('B')
            it.read.premises == [Premise.source(type('A'))]
            it.read.codegen.is(CODE)
        }
        found*.size() == [1]
    }

    def 'a presence type is read as its value first, and only then the segment'() {
        def read = Read.withoutMember('name()', 3, CODE, nullable('B'))
        def parent = type('Optional', type('A'))
        def present = guard()

        when:
        def found = accesses.of(goal, parent, read).toList()

        then:
        1 * sourceReads.value(parent, ctx) >> from
        1 * goals.absent(goal, from, nullable('B')) >> goal
        1 * first.rules(goal, ctx) >> Stream.of(present)
        1 * second.rules(goal, ctx) >> Stream.empty()
        1 * ctx.isAssignable(from, from) >> true
        1 * limits.permitsWeight(first.getClass(), 1) >> true
        1 * sourceReads.unwrap(parent, ctx) >> Optional.of(CODE)
        0 * _

        expect:
        found*.size() == [2]
        found[0]*.result == [from, nullable('B')]
        found[0]*.guard == [Optional.empty(), Optional.of(present)]
    }

    def 'no rule for a present value gives no way to read'() {
        def read = Read.withoutMember('name()', 3, CODE, nullable('B'))

        when:
        def found = accesses.of(goal, from, read).toList()

        then:
        1 * sourceReads.value(from, ctx) >> from
        1 * goals.absent(goal, from, nullable('B')) >> goal
        1 * first.rules(goal, ctx) >> Stream.of(Refusal.of(Subjects.none(), 'no'))
        1 * second.rules(goal, ctx) >> Stream.of(Decline.of('route', 'no'))
        1 * sourceReads.unwrap(from, ctx) >> Optional.empty()
        0 * _

        expect:
        found.empty
    }

    def 'only the cheapest rules for a present value are used'() {
        def cheap = guard(1)
        def dear = guard(2)

        when:
        def found = accesses.guards(goal).toList()

        then:
        1 * first.rules(goal, ctx) >> Stream.of(dear)
        1 * second.rules(goal, ctx) >> Stream.of(cheap)
        2 * ctx.isAssignable(from, from) >> true
        1 * limits.permitsWeight(first.getClass(), 2) >> true
        1 * limits.permitsWeight(second.getClass(), 1) >> true
        0 * _

        expect:
        found == [cheap]
    }

    def 'a rule of another kind, or with other premises, maps no present value'() {
        def other = Rule.of(
                Rule.Kind.PRESENT, 'present', 1, weave, Premise.source(from), Premise.present(type('X'), type('B')))
        def plain = Rule.of(Rule.Kind.PRESENT, 'plain', 1, CODE, Premise.source(from))

        when:
        def results = [accesses.isGuard(goal, guard(1, Rule.Kind.EACH)), accesses.isGuard(goal, plain),
                       accesses.isGuard(goal, other), accesses.isGuard(goal, guard())]

        then:
        2 * ctx.isAssignable(from, from) >>> [true, false]
        0 * _

        expect:
        results == [false, false, false, false]
    }
}
