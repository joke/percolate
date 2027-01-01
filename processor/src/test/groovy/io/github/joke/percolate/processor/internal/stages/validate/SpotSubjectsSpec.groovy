package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Where a diagnostic about the place of a goal points.
 */
@Tag('unit')
class SpotSubjectsSpec extends Specification {

    MapperContext context = Mock()

    @Subject
    SpotSubjects subjects = new SpotSubjects()

    def mapping = method('map', type('T').type, param('a', type('A').type))

    def 'the place of a spot is the declaration of its target in the same method'() {
        io.github.joke.percolate.spi.Subject wanted = Mock()
        io.github.joke.percolate.spi.Subject other = Mock()
        def another = method('other', type('T').type, param('a', type('A').type))
        def directives = [
                new MethodDirectives(new ResolvedMethod(another, type('T').type, [], []), [new Bind(['x'], [], other)], [:], [], []),
                new MethodDirectives(
                        new ResolvedMethod(mapping, type('T').type, [], []),
                        [new Bind(['y'], [], other), new Bind(['x'], [], wanted)], [:], [], [])]

        when:
        def found = subjects.of(context, plan(mapping, node()), new Spot('m', [], ['x'], ['x'], true))

        then:
        1 * context.methodDirectives >> directives
        0 * _

        expect:
        found.is(wanted)
    }

    def 'the place inside of an element is the declaration of the target that has the elements'() {
        io.github.joke.percolate.spi.Subject wanted = Mock()
        io.github.joke.percolate.spi.Subject other = Mock()
        def directives = [new MethodDirectives(
                new ResolvedMethod(mapping, type('T').type, [], []),
                [new Bind(['y'], [], other), new Bind(['x'], [], wanted)], [:], [], [])]

        when:
        def found = subjects.of(context, plan(mapping, node()), new Spot('m', ['element'], ['x'], ['y'], true))

        then:
        1 * context.methodDirectives >> directives
        0 * _

        expect:
        found.is(wanted)
    }

    def 'the place of a spot without a declaration is the mapping of equal names that fills its parent'() {
        io.github.joke.percolate.spi.Subject wanted = Mock()
        def directives = [new MethodDirectives(
                new ResolvedMethod(mapping, type('T').type, [], []), [], [:], [], [], [:], [], [new Fill([], ['person'], [], wanted)])]

        when:
        def found = subjects.of(context, plan(mapping, node()), new Spot('m', [], ['x'], ['x'], true))

        then:
        1 * context.methodDirectives >> directives
        0 * _

        expect:
        found.is(wanted)
    }

    def 'a spot below one mapping of equal names has its place: #name'() {
        io.github.joke.percolate.spi.Subject wanted = Mock()
        def declarations = [new MethodDirectives(plan(mapping, node()).method, [], [:], [], [], [:], [],
                targets.collect { new Fill(it, ['p'], [], wanted) })]

        when:
        def found = subjects.filled(declarations, path)

        then:
        0 * _

        expect:
        found.present == present

        where:
        name                 | targets     | path       | present
        'the return value'   | [[]]        | ['x']      | true
        'a nested target'    | [[], ['x']] | ['x', 'y'] | true
        'another target'     | [['z']]     | ['x']      | false
        'two of them'        | [[], []]    | ['x']      | false
        'the spot of a root' | [[]]        | []         | false
    }

    def 'a spot without a declaration has the place of its method'() {
        when:
        def found = subjects.of(context, plan(mapping, node()), new Spot('m', [], ['x'], ['x'], true))

        then:
        1 * context.methodDirectives >> []
        0 * _

        expect:
        found != null
        found != Subjects.none()
    }
}
