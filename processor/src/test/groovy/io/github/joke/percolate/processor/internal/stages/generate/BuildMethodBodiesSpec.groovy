package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.processor.internal.stages.ExtensionGuard
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.ProcessorOptions
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.processor.internal.graph.PlanBuilder
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.SourceVersion

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The body of each abstract method, made from its plan.
 */
@Tag('unit')
class BuildMethodBodiesSpec extends Specification {

    ProcessorOptions options = Mock()
    MemberPlanFactory memberPlanFactory = Mock()
    PlanBuilder planBuilder = Mock()
    MapperContext context = Mock()
    ResolveCtx resolveCtx = Mock()
    MemberPlan members = Mock()
    @Subject
    BuildMethodBodies bodies = new BuildMethodBodies(options, SourceVersion.RELEASE_11, memberPlanFactory, planBuilder, new ExtensionGuard([]))

    def 'each plan becomes one method, and the members belong to all of them'() {
        def subject = plan(method('map', null), node())
        def value = new Expr(type('A'), 'person', Optional.empty())

        when:
        def built = bodies.build(context)

        then:
        1 * context.plans >> [subject]
        1 * planBuilder.build(subject) >> value
        1 * memberPlanFactory.forMapper([value], context) >> members
        1 * options.localsFinal >> false
        1 * options.localsVar >> true
        1 * context.resolveCtx >> resolveCtx
        1 * members.fields() >> []
        1 * members.methods() >> []
        0 * _

        expect:
        verifyAll(built) {
            it.bodies*.method == [subject.method]
            !it.bodies[0].unchecked
            it.bodies[0].body == CodeBlock.builder().addStatement('return $L', CodeBlock.of('$N', 'person')).build()
            it.members == []
            memberMethods == []
        }
    }

    def 'a method with a value of #name has an unchecked cast: #unchecked'() {
        expect:
        bodies.hasGenericArray(new Expr(use, 'value', Optional.empty())) == unchecked

        where:
        name                    | use                                             | unchecked
        'a declared type'       | type('List', type('A'))                         | false
        'an array of a class'   | FakeType.use(FakeType.array(type('A').type))    | false
        'an array of a generic' | array(type('List', type('A')))                  | true
        'a nested such array'   | array(array(type('List', type('A'))))           | true
        'a nested plain array'  | array(array(type('A')))                         | false
    }

    private static array(final TypeUse component) {
        FakeType.use(FakeType.array(component.type))
    }
}
