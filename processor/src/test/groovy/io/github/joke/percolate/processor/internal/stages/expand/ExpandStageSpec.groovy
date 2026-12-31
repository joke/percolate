package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.ParameterNames
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes
import io.github.joke.percolate.processor.internal.stages.resolve.SourcePathCheck
import io.github.joke.percolate.processor.internal.stages.resolve.Suggestions
import io.github.joke.percolate.processor.internal.stages.resolve.SourceReads
import io.github.joke.percolate.processor.model.MethodTree
import io.github.joke.percolate.processor.internal.graph.Binding
import io.github.joke.percolate.processor.internal.graph.MethodPlan
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.util.Types

import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * One search for all methods of a mapper.
 */
@Tag('unit')
class ExpandStageSpec extends Specification {

    Types types = Mock()
    Shapes shapes = Mock()
    SourceReads sourceReads = Mock()
    ResolveCtx resolveCtx = Mock()
    GoalSearch search = Mock()
    GoalFactory goals = Mock()
    MapperContext context = Mock()
    @Subject
    ExpandStage stage = Spy(constructorArgs: [new Answers([], []), shapes, sourceReads, new TypeDepth(types), new ExtensionGuard([]), Mock(SourcePathCheck), Mock(ParameterNames), new Suggestions(), Mock(TextForms), new Specificity(types)])

    def parameterType = FakeType.declared('Person')
    def parameter = FakeElements.param('person', parameterType)
    def method = FakeElements.method('map', FakeType.declared('Target'), parameter)
    def resolved = FakeElements.resolved(method)
    def tree = new MethodTree(resolved, Binding.NONE, inputs())

    def 'a mapper without resolved names has no search'() {
        when:
        stage.run(context)

        then:
        1 * context.resolveCtx >> null
        1 * stage._
        0 * _
    }

    def 'each method without an error is searched in one search, and the plans and goals are kept'() {
        def plan = new MethodPlan(resolved, Binding.NONE, inputs(), node())

        when:
        stage.run(context)

        then:
        1 * context.resolveCtx >> resolveCtx
        1 * stage.search(context, resolveCtx) { it instanceof GoalFactory } >> search
        1 * context.trees >> [tree, tree]
        2 * stage.planOf(tree, search, { it instanceof GoalFactory }, resolveCtx) >> plan
        1 * context.setPlans([plan, plan])
        1 * search.nodes() >> []
        1 * context.setGoals([])
        1 * stage._
        0 * _
    }

    def 'the search reports to the mapper'() {
        when:
        def created = stage.search(context, resolveCtx, goals)

        then:
        1 * stage._
        0 * _

        expect:
        created != null
    }

    def 'the plan of a method searches its root'() {
        def target = type('Target')
        def root = key(target: target)
        def node = node()

        when:
        def plan = stage.planOf(tree, search, goals, resolveCtx)

        then:
        1 * resolveCtx.typeUse(method.returnType, method) >> target
        1 * goals.root(resolved, target, Binding.NONE, tree.inputs) >> root
        1 * search.search(root) >> node
        1 * stage._
        0 * _

        expect:
        verifyAll(plan) {
            it.method == resolved
            binding.is(Binding.NONE)
            it.root.is(node)
        }
    }
}
