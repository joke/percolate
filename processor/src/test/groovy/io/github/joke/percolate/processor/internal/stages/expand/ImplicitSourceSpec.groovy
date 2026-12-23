package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.InputDecl
import io.github.joke.percolate.processor.internal.graph.Location
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.Visibility
import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.GoalSpec
import io.github.joke.percolate.processor.model.GoalSpecFactory
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link ImplicitSource} unit-tested over plain input declarations: the only {@code LOCAL} input of a scope that no
 * directive binds. It never asks for a type, so the type cannot select an input.
 */
@Tag('unit')
class ImplicitSourceSpec extends Specification {

    Scope scope = Mock()
    InputDecl first = input('first', Visibility.LOCAL)
    InputDecl second = input('second', Visibility.LOCAL)
    InputDecl inherited = input('inherited', Visibility.INHERITED)

    def 'a scope with the inputs #names has the implicit source #expected'() {
        def implicitSource = new ImplicitSource([(scope): GoalSpec.empty()])
        def declarations = [first: first, second: second, inherited: inherited]

        when:
        def source = implicitSource.of(scope)

        then:
        1 * scope.bindingScope() >> scope
        1 * scope.inputDecls() >> declarations.subMap(names).values().stream()
        0 * _

        expect:
        source.map { it.name }.orElse(null) == expected

        where:
        names                  | expected
        []                     | null
        ['first']              | 'first'
        ['first', 'second']    | null
        ['inherited']          | null
        ['inherited', 'first'] | 'first'
    }

    def 'a scope without a goal spec, such as an element scope, uses its only input'() {
        def implicitSource = new ImplicitSource([:])

        when:
        def source = implicitSource.of(scope)

        then:
        1 * scope.bindingScope() >> scope
        1 * scope.inputDecls() >> Stream.of(first)
        0 * _

        expect:
        source.get().is(first)
    }

    def 'a directive that binds the return value removes the implicit source'() {
        def goalSpec = new GoalSpecFactory().from([new Bind([], [], Subjects.none())], [:], [:], [])
        def implicitSource = new ImplicitSource([(scope): goalSpec])

        when:
        def source = implicitSource.of(scope)

        then:
        1 * scope.bindingScope() >> scope
        0 * _

        expect:
        source.empty
    }

    def 'an input that is only attached at the return value keeps the implicit source'() {
        def inputs = [DirectiveInput.structured('enum', [source: 'NEW', target: 'CREATED'], Subjects.none())]
        def implicitSource = new ImplicitSource([(scope): new GoalSpecFactory().from([], ['': inputs], [:], [])])

        when:
        def source = implicitSource.of(scope)

        then:
        1 * scope.bindingScope() >> scope
        1 * scope.inputDecls() >> Stream.of(first)
        0 * _

        expect:
        source.get().is(first)
    }

    def 'a scope with the binding of its owner asks the goal spec of that owner'() {
        Scope owner = Mock()
        def goalSpec = new GoalSpecFactory().from([new Bind([], [], Subjects.none())], [:], [:], [])
        def implicitSource = new ImplicitSource([(owner): goalSpec])

        when:
        def source = implicitSource.of(scope)

        then:
        1 * scope.bindingScope() >> owner
        0 * _

        expect:
        source.empty
    }

    def 'localInputs keeps the LOCAL inputs in declaration order'() {
        when:
        def inputs = new ImplicitSource([:]).localInputs(scope)

        then:
        1 * scope.inputDecls() >> Stream.of(second, inherited, first)
        0 * _

        expect:
        inputs == [second, first]
    }

    private InputDecl input(final String name, final Visibility visibility) {
        new InputDecl(Mock(Location), Mock(TypeMirror), Nullability.NON_NULL, name, visibility)
    }
}
