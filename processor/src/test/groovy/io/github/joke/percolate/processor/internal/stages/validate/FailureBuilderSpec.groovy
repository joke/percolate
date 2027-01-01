package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.stages.expand.NamedCalls
import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes
import io.github.joke.percolate.spi.conversion.Decline
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The report of one chain.
 */
@Tag('unit')
class FailureBuilderSpec extends Specification {

    MapperContext context = Mock()
    SpotSubjects subjects = Mock()
    Shapes shapes = Mock()
    PlanWalk walk = new PlanWalk()
    GapRoutes routes = new GapRoutes()
    GapChain chains = new GapChain(walk, routes)
    UnreachedGoals unreached = new UnreachedGoals(walk)

    FailureBuilder builder = new FailureBuilder(
            chains, routes, new GapReasons(unreached), new GapText(unreached, Mock(NamedCalls)), new ChainSteps(shapes, routes), subjects,
            new UnusableShape(shapes))

    def mapping = method('map', type('T').type, param('a', type('A').type))

    def chainOf(final root) {
        chains.of(root, Spot.root('map(A)'))[0]
    }

    def 'without any reason the headline names the missing conversion, and the fix a method'() {
        def root = node(source: type('A'))
        def gap = node(number: 1, source: type('B'), target: type('C'))
        land(root, rule('a', 1, Premise.member('x', type('C'))), [gap])

        def subject = plan(mapping, root)

        when:
        def report = builder.build(context, subject, chainOf(root))

        then:
        1 * subjects.of(context, subject, chainOf(root).end().spot) >> Subjects.none()
        _ * context.resolveCtx >> null
        1 * context.unusableMethods >> []
        0 * _

        expect:
        verifyAll(report) {
            code == FailureCode.NO_CONVERSION
            headline == "no conversion from B to C for the target 'x'"
            corrections == ["Add a method such as 'C convert(B source)'"]
            steps*.place == ['the return value', "the target 'x'"]
        }
    }

    def 'a gap of a named method is a misfit without a correction'() {
        def root = node(source: type('A'), binding: binding().withUsing(Optional.of('conv')))
        GapText words = Mock()
        def subject = plan(mapping, root)
        def chain = chainOf(root)
        FailureBuilder spied = new FailureBuilder(
                chains, routes, new GapReasons(unreached), words, new ChainSteps(shapes, routes), subjects,
                new UnusableShape(shapes))

        when:
        def report = spied.missing(context, subject, chain, [chain], [:])

        then:
        1 * words.misfit(context, subject, chain.end(), 'conv') >> 'it does not fit'
        1 * subjects.of(context, subject, chain.end().spot) >> Subjects.none()
        _ * context.resolveCtx >> null
        0 * _

        expect:
        report.code == FailureCode.USING_MISFIT
        report.headline == 'it does not fit'
        report.corrections == []
    }

    def 'a refusal is the headline at its own place, with its correction'() {
        def root = node(source: type('A'))
        io.github.joke.percolate.spi.Subject own = Mock()
        root.refusals.add(Refusal.of(own, 'not possible').correcting('remove it'))

        when:
        def report = builder.build(context, plan(mapping, root), chainOf(root))

        then:
        _ * context.resolveCtx >> null
        0 * _

        expect:
        verifyAll(report) {
            code == FailureCode.REFUSED
            headline == 'not possible'
            position.is(own)
            corrections == ['remove it']
            replacing
            routes == []
        }
    }

    def 'two refusals are both routes, and the first one is the headline'() {
        def root = node(source: type('A'))
        root.refusals.add(Refusal.of(Subjects.none(), 'b reason'))
        root.refusals.add(Refusal.of(Subjects.none(), 'a reason').asFallback(false))

        def subject = plan(mapping, root)

        when:
        def report = builder.build(context, subject, chainOf(root))

        then:
        1 * subjects.of(context, subject, Spot.root('map(A)')) >> Subjects.none()
        _ * context.resolveCtx >> null
        0 * _

        expect:
        report.headline == 'a reason'
        report.routes*.reason == ['a reason', 'b reason']
    }

    def 'a fallback refusal says only that a conversion is missing, so an unusable method is named'() {
        def root = node(source: type('A'))
        root.refusals.add(Refusal.of(Subjects.none(), 'no conversion').asFallback(true))
        GapText words = Mock()
        def subject = plan(mapping, root)
        def chain = chainOf(root)
        FailureBuilder spied = new FailureBuilder(
                chains, routes, new GapReasons(unreached), words, new ChainSteps(shapes, routes), subjects,
                new UnusableShape(shapes))

        when:
        def report = spied.build(context, subject, chain)

        then:
        1 * words.named(context, chain.top(), chain.end().spot) >> '. named'
        1 * words.unusable(context, chain.end().goal) >> '. unusable'
        1 * words.withoutSource(context, subject, chain.end().goal) >> Optional.empty()
        1 * subjects.of(context, subject, chain.end().spot) >> Subjects.none()
        _ * context.resolveCtx >> null
        0 * _

        expect:
        report.headline == 'no conversion. unusable. named'
    }

    def 'a refusal that is no fallback says what the target is: fallback #fallback'() {
        GapText words = Mock()
        FailureBuilder subject = new FailureBuilder(
                chains, routes, new GapReasons(unreached), words, new ChainSteps(shapes, routes), subjects,
                new UnusableShape(shapes))
        def refusal = Refusal.of(Subjects.none(), 'no').asFallback(fallback)

        when:
        def text = subject.argued(refusal, Spot.root('map(A)'))

        then:
        (fallback ? 0 : 1) * words.targetOfArgument(Spot.root('map(A)')) >> '. here'
        0 * _

        expect:
        text == expected

        where:
        fallback | expected
        true     | ''
        false    | '. here'
    }

    def 'a text that says what using does is complete'() {
        expect:
        builder.naming(text, ' named') == expected

        where:
        text                  | expected
        'other'               | 'other named'
        'using = "f" is this' | 'using = "f" is this'
    }

    def 'the routes are the shown rules, then the declines with a correction'() {
        def goal = node(source: type('A'))
        def needed = node(number: 1, source: type('A'), target: type('B'))
        land(goal, rule('conv', 1, Premise.member('p', type('B'))), [needed])
        goal.declines.add(Decline.of('counted', 'no'))
        goal.declines.add(Decline.of('shown', 'no').correcting('add'))
        def end = new GapChain.Link(goal, Spot.root('map(A)'), Optional.empty())

        when:
        def found = builder.shown(context, end)

        then:
        1 * context.resolveCtx >> null
        0 * _

        expect:
        found*.name == ['conv', 'shown']
        found[0].reason == "it needs a conversion from A to B for the target 'p', and nothing gives it"
        found[1].correction == Optional.of('add')
    }

    def 'a route through a method of the author stands at the method'() {
        def goal = node()
        def landed = land(goal, rule('call').calling(call(method('conv', null))))

        when:
        def route = builder.route(new GapChain.Link(goal, Spot.root('m'), Optional.empty()), landed)

        then:
        0 * _

        expect:
        route.name == 'conv()'
        route.subjects.size() == 1
    }

    def 'one rule that needs several places at the end of the chain makes each of them a gap'() {
        def root = node(source: type('A'))
        def first = node(number: 1, source: type('A'), target: type('B'))
        def second = node(number: 2, source: type('A'), target: type('C'))
        land(root, rule('build', 1, Premise.member('x', type('B')), Premise.member('y', type('C'))), [first, second])
        def chain = chainOf(root)

        expect:
        builder.gaps(chain)*.end()*.goal == [first, second]
    }

    def 'the correction of a gap is what the strategies propose, or else a method'() {
        def root = node()
        def proposing = node(number: 1)
        proposing.declines.add(Decline.of('a', 'no').correcting('propose'))
        def chain = new GapChain.Chain([new GapChain.Link(root, Spot.root('m'), Optional.empty())], 0)
        def end = new GapChain.Chain([new GapChain.Link(proposing, Spot.root('m'), Optional.empty())], 0)
        def gap = new GapChain.Link(proposing, Spot.root('m'), Optional.empty())

        expect:
        builder.corrections(chain, gap).toList() == ['propose']
        builder.corrections(end, gap).toList() == []
    }

    def 'the first line names the place of the gap, unless the reason does: #expected'() {
        expect:
        builder.placed(text, place) == expected

        where:
        text                 | place                                                  | expected
        'no'                 | Spot.root('map()')                                     | 'no'
        'no'                 | Spot.root('map()').member('x')                         | "no (at the target 'x')"
        'no'                 | Spot.root('map()').part('element')                     | 'no (at an element of the return value)'
        "no for the target 'x'" | Spot.root('map()').member('x')                      | "no for the target 'x'"
    }

    def 'fallbacks alone do not explain a gap in several places'() {
        def one = new GapChain.Chain([], 0)
        def fallback = ['a': new GapReasons.Reason(Refusal.of(Subjects.none(), 'a').asFallback(true), Spot.root('m'))]
        def reason = ['a': new GapReasons.Reason(Refusal.of(Subjects.none(), 'a'), Spot.root('m'))]

        expect:
        !builder.isExplained([:], [one])
        builder.isExplained(fallback, [one])
        !builder.isExplained(fallback, [one, one])
        builder.isExplained(reason, [one, one])
    }

    def 'a fallback stands in front of the gaps'() {
        def fallback = new GapReasons.Reason(Refusal.of(Subjects.none(), 'no conversion'), Spot.root('m'))

        expect:
        builder.introduced([:]) == ''
        builder.introduced(['no conversion': fallback]) == 'no conversion: '
    }

    def 'a part that is on the way to the rule is no gap of its own'() {
        def root = node()
        def part = node(number: 1)
        def cycle = land(root, rule('build', 1, Premise.member('x', type('B')), Premise.member('y', type('C'))),
                [root, part])
        def open = land(root, rule('other', 1, Premise.member('x', type('B')), Premise.member('y', type('C'))),
                [node(number: 2), part])
        def chain = new GapChain.Chain([new GapChain.Link(root, Spot.root('m'), Optional.empty())], 0)

        expect:
        !builder.needsParts(chain, cycle)
        builder.needsParts(chain, open)
    }
}
