package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.CostSettler
import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.FirstStrategy
import static io.github.joke.percolate.processor.test.Graphs.SecondStrategy
import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule

/**
 * A goal that two rules reach with the same cost.
 */
@Tag('unit')
class ValidateAmbiguityStageSpec extends Specification {

    MapperContext context = Mock()
    CostSettler settler = Mock()
    SpotSubjects subjects = Mock()
    FailureRenderer renderer = Mock()
    @Subject
    ValidateAmbiguityStage stage = new ValidateAmbiguityStage(new CostSettler(), new PlanWalk(), subjects, renderer)

    def 'two cheapest rules are one error that names them in order'() {
        def root = node()
        def first = land(root, rule('second'))
        land(root, rule('first'), [], SecondStrategy)
        root.settle(first)
        TypeElement mapper = Mock()
        def diagnostic = Diagnostic.error(Subjects.none(), 'text')
        def firstPlan = plan(method('map', null), root)
        def secondPlan = plan(method('map', null), root)

        when:
        stage.run(context)

        then:
        1 * context.mapperError >> false
        1 * context.plans >> [firstPlan, secondPlan]
        1 * subjects.of(context, firstPlan, Spot.root('map()')) >> Subjects.none()
        1 * subjects.of(context, secondPlan, Spot.root('map()')) >> Subjects.none()
        1 * context.mapperType >> mapper
        1 * renderer.render({ FailureReport report ->
            [report.code, report.headline, report.routes*.name, report.corrections] == [
                    FailureCode.AMBIGUOUS,
                    'ambiguous conversion to Target for the return value in map(): \'first\' and \'second\' have the same cost',
                    ["'first'", "'second'"],
                    ['Remove one of them, or add a method that does the whole conversion in one step']]
        }, mapper) >> diagnostic
        1 * context.report(diagnostic)
        0 * _
    }

    def 'a mapper with an error of its own is not checked'() {
        when:
        stage.run(context)

        then:
        1 * context.mapperError >> true
        0 * _
    }

    def 'one cheapest rule is no error'() {
        def root = node()
        root.settle(land(root, rule('only')))
        def messages = [:]

        when:
        stage.collect(context, plan(method('map', null), root), messages)

        then:
        0 * _

        expect:
        messages == [:]
    }

    def 'a method can be named if the names tell the routes apart: #names, element #element'() {
        def root = node()
        def routes = names.collect { land(root, rule(it).calling(call(method(it, null)))) }

        expect:
        stage.naming(routes, new Spot('map()', element ? ['element'] : [], [], [], false)) ==
                (hinted ? 'name one of the methods with using in @Map, ' : '')

        where:
        names      | element |  hinted
        ['a', 'b'] | false   |  true
        ['a', 'b'] | true    |  false
        ['a', 'a'] | false   |  false
        []         | false   |  false
    }

    def 'two methods of one name with a plan are an error: #count'() {
        def root = node(binding: binding().withUsing(Optional.of('conv')))
        def routes = (1..count).collect { land(root, rule('route' + it)) }
        ValidateAmbiguityStage spied = Spy(constructorArgs: [settler, new PlanWalk(), subjects, renderer])

        when:
        def found = spied.checkNamed(root, new Spot('map()', [], [], [], false))

        then:
        1 * settler.reached(root) >> routes
        asked * spied.routes(routes) >> ["'X.conv(A)'", "'Y.conv(A)'"]
        1 * spied._
        0 * _

        expect:
        found.map { it.headline }.orElse(null) == expected

        where:
        count | asked | expected
        1     | 0     | null
        2     | 1     | 'ambiguous method for the return value in map(): using = "conv" names \'X.conv(A)\' and ' +
                '\'Y.conv(A)\', and both can take the source'
    }

    def 'a goal with a name whose winner is a call is checked by its name: #using, #kind'() {
        def root = node(binding: binding().withUsing(Optional.ofNullable(using)))
        root.settle(land(root, Rule.of(kind, 'route', 1, CODE)))

        expect:
        stage.isNamedCall(root) == named

        where:
        using  | kind              |  named
        'conv' | Rule.Kind.CALL    |  true
        'conv' | Rule.Kind.PRESENT |  false
        null   | Rule.Kind.CALL    |  false
    }

    def 'equal names state the strategy'() {
        def root = node()
        def one = land(root, rule('same'))
        def other = land(root, rule('same'), [], SecondStrategy)

        expect:
        stage.routes([one, other]) == ["'same' of ${FirstStrategy.name}", "'same' of ${SecondStrategy.name}"]*.toString()
    }

    def 'a call is named by its method'() {
        def called = method('convert', null)
        def landed = land(node(), rule('label').calling(call(called)))

        expect:
        stage.name(landed) == "'null.convert()'"
    }
}
