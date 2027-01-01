package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.conversion.RuleStrategy
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.function.Consumer

import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.type

/** Which offers a goal with declared branches can use. */
@Tag('unit')
class BranchCaseSpec extends Specification {

    static final DirectiveInput BRANCH = DirectiveInput.structured('b', [:], Subjects.none())

    TypeShapes shapes = Mock()
    Offers picker = Mock()
    Consumer<Refusal> refusals = Mock()
    @Subject
    BranchCase branches = Spy(constructorArgs: [shapes, picker])

    def present = offer(Rule.Kind.PRESENT)
    def covered = offer(Rule.Kind.BRANCH, Premise.source(type('S')), Premise.branch('branch1', type('A'), type('T')))
    def rest = offer(Rule.Kind.BRANCH, Premise.source(type('S')), Premise.otherwise(type('T'), 'why'))
    def goal = key(source: type('S'), binding: binding().withBranches([BRANCH]))

    def 'a source that can be absent is mapped first'() {
        when:
        def selected = branches.select(goal, [present, covered], refusals)

        then:
        1 * branches.isValue(goal.binding) >> false
        1 * shapes.canBeAbsent(type('S')) >> true
        1 * picker.of([present, covered], Rule.Kind.PRESENT) >> [present]
        1 * branches._
        0 * _

        expect:
        selected == [present]
    }

    def 'a present source is given to the branches'() {
        when:
        def selected = branches.select(goal, [present, covered], refusals)

        then:
        1 * branches.isValue(goal.binding) >> false
        1 * shapes.canBeAbsent(type('S')) >> false
        1 * branches.dispatch(goal, [present, covered], refusals) >> [covered]
        1 * branches._
        0 * _

        expect:
        selected == [covered]
    }

    def 'a goal without a source is refused'() {
        def open = key(binding: binding().withBranches([BRANCH]))

        when:
        def selected = branches.select(open, [covered], refusals)

        then:
        1 * branches.isValue(open.binding) >> false
        1 * branches.refuse(refusals, { it.startsWith('the branches need one source') }) { it } >> {}
        1 * branches._
        0 * _

        expect:
        selected == []
    }

    def 'a default or a constant for the return value is refused'() {
        def fallback = key(binding: binding(path: [], bound: true).withBranches([BRANCH]))

        when:
        def selected = branches.select(fallback, [covered], refusals)

        then:
        1 * branches.isValue(fallback.binding) >> true
        1 * branches.refuse(refusals, { it.contains('defaultValue or constant for the return value') }) { it } >> {}
        1 * branches._
        0 * _

        expect:
        selected == []
    }

    def 'a default and a constant stand for a value, and a source or parts do not: #expected'() {
        expect:
        branches.isValue(declared) == expected

        where:
        declared                                       | expected
        binding(members: [(Goal.ARGUMENT): binding()]) | true
        binding(bound: true)                           | true
        binding(path: ['a'], bound: true)              | false
        binding(members: [a: binding()])               | false
        binding()                                      | false
    }

    def 'without a declaration for other values each rule of branches is used'() {
        when:
        def selected = branches.dispatch(goal, [present, covered], refusals)

        then:
        1 * picker.of([present, covered], Rule.Kind.BRANCH) >> [covered]
        1 * branches.declaration(goal) >> Optional.empty()
        1 * branches._
        0 * _

        expect:
        selected == [covered]
    }

    def 'a declaration that no value reaches refuses the rule without an otherwise'() {
        when:
        def selected = branches.dispatch(goal, [covered, rest], refusals)

        then:
        1 * picker.of([covered, rest], Rule.Kind.BRANCH) >> [covered, rest]
        1 * branches.declaration(goal) >> Optional.of('using = "x"')
        1 * branches.reachesOtherwise(covered) >> false
        1 * branches.reachesOtherwise(rest) >> true
        1 * branches.refuse(refusals, { it.contains('no value reaches using = "x"') }) { it } >> {}
        1 * branches._
        0 * _

        expect:
        selected == [rest]
    }

    def 'a rule reaches the declaration only with a premise of the kind otherwise'() {
        expect:
        branches.reachesOtherwise(rest)
        !branches.reachesOtherwise(covered)
    }

    def 'parts and a named method declare something for other values, a source does not: #expected'() {
        expect:
        branches.declaration(key(binding: declared)) == Optional.ofNullable(expected)

        where:
        declared                                               || expected
        binding()                                              | null
        binding(path: ['a'], bound: true)                      | null
        binding().withUsing(Optional.of('x'))                  | 'using = "x"'
        binding(members: [a: binding()])            | 'the declared parts of the target'
        binding(ignored: ['a'])                                  | 'the declared parts of the target'
    }

    def 'a named method without a source is no constant'() {
        expect:
        !branches.isValue(binding(bound: true).withUsing(Optional.of('f')))
    }

    private static Structure.Offer offer(final Rule.Kind kind, final Premise... premises) {
        new Structure.Offer(RuleStrategy, Rule.of(kind, kind.name(), 1, CODE, premises))
    }

}
