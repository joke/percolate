package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.stages.resolve.Suggestions
import io.github.joke.percolate.processor.ParameterNames
import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.internal.graph.CostSettler
import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.construction.Construction
import io.github.joke.percolate.spi.conversion.RuleStrategy
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.construction.Shape
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes
import io.github.joke.percolate.processor.internal.stages.resolve.SourceReads
import javax.lang.model.util.Types
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

import java.util.function.Consumer

import static io.github.joke.percolate.processor.test.Graphs.FirstStrategy
import static io.github.joke.percolate.processor.test.Graphs.SecondStrategy
import static io.github.joke.percolate.processor.test.Graphs.CODE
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

    RuleStrategy first = Mock(FirstStrategy)
    RuleStrategy second = Mock(SecondStrategy)
    Construction firstForm = Mock()
    Construction secondForm = Mock()
    ResolveCtx ctx = Mock()
    Consumer<Diagnostic> report = Mock()

    GoalSearch search() {
        def goals = new GoalFactory(ctx, new TypeDepth(Stub(Types)), new BodyGoals(new TypeShapes(ctx)))
        def callRules = new CallRules(ctx, Mock(ParameterNames))
        def resultCheck = new ResultCheck(ctx)
        def shapes = new TypeShapes(ctx)
        def fit = new MethodFit(ctx, callRules, new Specificity(Stub(Types)))
        def picker = new Offers()
        def structure = new Structure(callRules, resultCheck, shapes, fit, picker,
                new DeclaredCase(shapes, picker), new ChainCase(shapes, fit, picker, Mock(TextForms), ctx, Mock(ExcludedRoutes)), Mock(NamedCase), Mock(BranchCase))
        def admission = new RuleAdmission(goals, callRules, resultCheck, new ArgumentRefusals(callRules, Mock(ParameterNames), new Suggestions()))
        def limits = new SearchLimits(new TypeDepth(Stub(Types)), report)
        def reads = new SourceReads([first, second])
        new GoalSearch(
                new Answers([], [first, second]), new Shapes([firstForm, secondForm]), reads, ctx, goals, structure, admission, limits,
                new NamedGoals(goals), new Accesses(new Answers([], [first, second]), reads, ctx, goals, limits),
                new NullContradiction(ctx, resultCheck))
    }

    def 'a rule that uses the source gives way to a rule for the declared children'() {
        def root = key(source: type('T'), target: type('T'), binding: binding(members: [name: binding(path: ['x'])]))
        def usesSource = Rule.of(Rule.Kind.USE, 'same', 1, CODE, Premise.source(type('T')))
        def assembles = Rule.of(Rule.Kind.BUILD, 'assemble', 1, CODE, Premise.member('name', type('N')))

        when:
        def node = search().search(root)

        then:
        1 * first.rules({ Goal goal -> goal.target() == type('T') }, ctx) >> Stream.of(usesSource)
        1 * second.rules({ Goal goal -> goal.target() == type('T') }, ctx) >> Stream.empty()
        1 * firstForm.constructions(type('T'), ctx) >> Stream.empty()
        1 * secondForm.constructions(type('T'), ctx) >> Stream.of(Shape.of(Shape.SETTERS, [Property.optional('name', type('N'))]) { assembles })
        1 * first.rules({ Goal goal -> goal.target() == type('N') }, ctx) >> Stream.empty()
        1 * second.rules({ Goal goal -> goal.target() == type('N') }, ctx) >> Stream.empty()
        _ * ctx.containerOf { it instanceof TypeUse } >> Optional.empty()
        0 * _

        expect:
        verifyAll(node) {
            rules*.rule*.label == ['assemble']
            refusals == []
        }
    }

    def 'a default is over the conversion of the argument, so a call is no alternative to it'() {
        def root = key(target: type('T'), binding: binding(members: [(Goal.ARGUMENT): binding()]))
        def call = Rule.of(Rule.Kind.CALL, 'method', 1, CODE, Premise.from(type('A')))
        def fallback = Rule.of(Rule.Kind.BUILD, 'default', 2, CODE, Premise.member(Goal.ARGUMENT, type('T')))

        when:
        def node = search().search(root)

        then:
        1 * first.rules(root, ctx) >> Stream.of(call)
        1 * second.rules(root, ctx) >> Stream.of(fallback)
        1 * first.rules({ Goal goal -> goal.text() == '() → T' }, ctx) >> Stream.empty()
        1 * second.rules({ Goal goal -> goal.text() == '() → T' }, ctx) >> Stream.empty()
        _ * ctx.containerOf { it instanceof TypeUse } >> Optional.empty()
        0 * _

        expect:
        node.rules*.rule*.label == ['default']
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
        _ * ctx.containerOf { it instanceof TypeUse } >> Optional.empty()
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
        2 * ctx.isAssignable(type('A'), type('A')) >> true
        1 * ctx.fits(type('A'), type('T')) >> false
        _ * ctx.containerOf { it instanceof TypeUse } >> Optional.empty()
        _ * ctx.viewOf { it instanceof TypeUse } >> Optional.empty()
        _ * ctx.isArray { it.type.toString() == 'A' } >> false
        _ * ctx.isPrimitive { it.type.toString() == 'A' } >> false
        1 * ctx.isType({ it.type.toString() == 'A' }, 'java.lang.String') >> false
        0 * _

        expect:
        new CostSettler().cheapest(node).size() == 2
    }
}
