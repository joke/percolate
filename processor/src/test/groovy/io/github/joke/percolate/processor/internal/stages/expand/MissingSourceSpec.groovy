package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.InputDecl
import io.github.joke.percolate.processor.internal.graph.MethodScope
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.GoalSpec
import io.github.joke.percolate.processor.model.GoalSpecFactory
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link MissingSource} unit-tested over the declared supply of a scope: only a return value of a method that has no
 * directive, no declared children and no implicit source gets the refusal.
 */
@Tag('unit')
class MissingSourceSpec extends Specification {

    TypeMirror type = FakeType.declared('java.lang.String')
    ResolvedMethod method = FakeElements.resolved(FakeElements.method('text', type))
    MethodScope scope = new MethodScope(method)
    ImplicitSource implicitSource = Mock()
    Value demand = Mock()

    def 'a return value without a declared supply is refused at its method'() {
        def missingSource = new MissingSource([(scope): GoalSpec.empty()], implicitSource)

        when:
        def refusal = missingSource.refusalFor(demand)

        then:
        1 * demand.scope >> scope
        1 * demand.loc >> location('')
        1 * implicitSource.of(scope) >> Optional.empty()
        0 * _

        expect:
        refusal.get().message == missingSource.message('text()', [])
        Subjects.resolve(refusal.get().subject, Mock(TypeElement)).element.is(method.method)
    }

    def 'a return value with an implicit source is not refused'() {
        def missingSource = new MissingSource([(scope): GoalSpec.empty()], implicitSource)

        when:
        def refusal = missingSource.refusalFor(demand)

        then:
        1 * demand.scope >> scope
        1 * demand.loc >> location('')
        1 * implicitSource.of(scope) >> Optional.of(Mock(InputDecl))
        0 * _

        expect:
        refusal.empty
    }

    def 'a member of the return value is not refused'() {
        def missingSource = new MissingSource([(scope): GoalSpec.empty()], implicitSource)

        when:
        def refusal = missingSource.refusalFor(demand)

        then:
        1 * demand.scope >> scope
        1 * demand.loc >> location('name')
        0 * _

        expect:
        refusal.empty
    }

    def 'an element is not refused'() {
        def missingSource = new MissingSource([:], implicitSource)

        when:
        def refusal = missingSource.refusalFor(demand)

        then:
        1 * demand.scope >> Mock(Scope)
        0 * _

        expect:
        refusal.empty
    }

    def 'a directive for #target is a declared supply'() {
        def goalSpec = new GoalSpecFactory().from([new Bind(target, [], Subjects.none())], [:], [:], [])
        def missingSource = new MissingSource([(scope): goalSpec], implicitSource)

        when:
        def declared = missingSource.hasDeclaredSupply(scope)

        then:
        0 * _

        expect:
        declared

        where:
        target << [[], ['name']]
    }

    def 'the declared supply of a scope without a goal spec is its implicit source: #declared'() {
        def missingSource = new MissingSource([:], implicitSource)

        when:
        def actual = missingSource.hasDeclaredSupply(scope)

        then:
        1 * implicitSource.of(scope) >> Optional.ofNullable(source)
        0 * _

        expect:
        actual == declared

        where:
        source          | declared
        Mock(InputDecl) | true
        null            | false
    }

    def 'parameterNames lists the parameters in declaration order'() {
        def declaration = FakeElements.method('text', type, FakeElements.param('id', type), FakeElements.param('other', type))

        when:
        def names = new MissingSource([:], implicitSource).parameterNames(declaration)

        then:
        0 * _

        expect:
        names == ['id', 'other']
    }

    def 'the message names each parameter and shows a directive with the first one'() {
        when:
        def message = new MissingSource([:], implicitSource).message('text(A,B)', ['id', 'other'])

        then:
        0 * _

        expect:
        message == 'the source of the return value of text(A,B) is not declared. Name one of its parameters' +
                ' (id, other), for example with @Map(source = "id")'
    }

    def 'the message for a method without a parameter shows no directive'() {
        when:
        def message = new MissingSource([:], implicitSource).message('text()', [])

        then:
        0 * _

        expect:
        message == 'the return value of text() has no source, because the method has no parameter'
    }

    private static TargetLocation location(final String path) {
        new TargetLocation(TargetPath.of(path))
    }
}
