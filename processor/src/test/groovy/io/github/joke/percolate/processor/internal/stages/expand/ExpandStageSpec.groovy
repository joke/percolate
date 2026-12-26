package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.ProcessorOptions
import io.github.joke.percolate.processor.internal.graph.Binding
import io.github.joke.percolate.processor.internal.graph.MethodPlan
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.processor.model.ScopeInputOverride
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Visibility
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.util.Elements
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
    Elements elements = Mock()
    NullabilityResolver resolver = Mock()
    ProcessorOptions options = Mock()
    BindingTree bindingTree = Mock()
    ResolveCtx resolveCtx = Mock()
    GoalSearch search = Mock()
    GoalFactory goals = Mock()
    MapperContext context = Mock()
    @Subject
    ExpandStage stage = Spy(constructorArgs: [[], [], types, elements, resolver, options, bindingTree, new TypeDepth(types)])

    def parameterType = FakeType.declared('Person')
    def parameter = FakeElements.param('person', parameterType)
    def method = FakeElements.method('map', FakeType.declared('Target'), parameter)
    def directives = new MethodDirectives(FakeElements.resolved(method), [], [:], [])

    def 'a mapper without directives has no search'() {
        when:
        stage.run(context)

        then:
        1 * context.methodDirectives >> null
        1 * stage._
        0 * _
    }

    def 'each method is searched in one search, and the plans and goals are kept'() {
        def plan = new MethodPlan(directives.method, Binding.NONE, inputs(), node())

        when:
        stage.run(context)

        then:
        1 * context.methodDirectives >> [directives, directives]
        1 * stage.resolveCtx(context) >> resolveCtx
        1 * stage.search(context, resolveCtx) { it instanceof GoalFactory } >> search
        2 * stage.planOf(directives, search, { it instanceof GoalFactory }, resolveCtx) >> plan
        1 * context.setResolveCtx(resolveCtx)
        1 * context.setPlans([plan, plan])
        1 * search.nodes() >> []
        1 * context.setGoals([])
        1 * stage._
        0 * _
    }

    def 'the resolve context has the options of the processor'() {
        when:
        def created = stage.resolveCtx(context)

        then:
        1 * context.callableMethods >> null
        1 * options.raw >> [:]
        1 * stage._
        0 * _

        expect:
        created instanceof CompileResolveCtx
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
        def plan = stage.planOf(directives, search, goals, resolveCtx)

        then:
        1 * bindingTree.of(directives) >> Binding.NONE
        1 * stage.inputsOf(directives, resolveCtx) >> null
        1 * resolveCtx.typeUse(method.returnType, method) >> target
        1 * goals.root(directives.method, target, Binding.NONE, null) >> root
        1 * search.search(root) >> node
        1 * stage._
        0 * _

        expect:
        verifyAll(plan) {
            it.method == directives.method
            binding.is(Binding.NONE)
            it.root.is(node)
        }
    }

    def 'each parameter is an input, published under its name'() {
        when:
        stage.inputsOf(directives, resolveCtx)

        then:
        1 * stage.inputOf(directives, parameter, 0, resolveCtx) >> null
        1 * stage._
        thrown(NullPointerException)
        0 * _
    }

    def 'an input has the type of the method and the published name of its override'() {
        def overridden = new MethodDirectives(directives.method, [], [:], overrides.collect {
            new ScopeInputOverride(parameter, 'lang', it)
        })

        when:
        def input = stage.inputOf(overridden, parameter, 0, resolveCtx)

        then:
        1 * resolveCtx.typeUse(parameterType, parameter) >> type('Person')
        1 * stage._
        0 * _

        expect:
        verifyAll(input) {
            it.parameter == 'person'
            name == published
            it.type == type('Person')
            it.ambient == isAmbient
        }

        where:
        overrides                | published | isAmbient
        []                       | 'person'  | false
        [Visibility.INHERITED]   | 'lang'    | true
        [Visibility.LOCAL]       | 'lang'    | false
    }
}
