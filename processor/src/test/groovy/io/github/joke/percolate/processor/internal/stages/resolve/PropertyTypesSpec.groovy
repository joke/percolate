package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Shape
import io.github.joke.percolate.spi.Subject
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** Which type of a property that accepts more than one takes the supply. */
@Tag('unit')
class PropertyTypesSpec extends Specification {

    ResolveCtx ctx = Mock()
    Shapes shapes = Mock()
    SourcePathCheck sourcePaths = Mock()
    Overloads overloads = Mock()
    CreationCheck creation = Mock()
    PropertyTypes check = new PropertyTypes(shapes, sourcePaths, overloads, creation)

    Subject method = Mock()
    List<NameError> errors = []

    static Property optional(final String name) {
        Property.optional(name, type('String'))
    }

    static Shapes.Form form(final Shape shape) {
        new Shapes.Form(null, shape)
    }

    TargetCheck.Scope scope() {
        new TargetCheck.Scope(ctx, [:], method, errors, false, inputs())
    }

    def 'a property with one type takes it, without a look at the source'() {
        expect:
        check.typeOf(scope(), optional('a'), binding(path: ['x']), ['a']) == type('String')
    }

    def 'the type of an overloaded property is the one that the source selects'() {
        def property = optional('a').overloaded([type('int')])
        def member = binding(path: ['x', 'y'])

        when:
        def selected = check.typeOf(scope(), property, member, ['a'])

        then:
        1 * sourcePaths.types(['x', 'y'], inputs(), ctx) >> [type('int')]
        1 * creation.peeled(type('int'), ctx) >> type('int')
        1 * overloads.select([type('String'), type('int')], [type('int')], ctx) >> left
        0 * _

        expect:
        selected == expected
        errors.size() == failures

        where:
        left                          | expected       | failures
        [type('int')]                 | type('int')    | 0
        []                            | type('String') | 1
        [type('String'), type('int')] | type('String') | 1
    }

    def 'a source path that does not exist selects nothing and is not reported here'() {
        def property = optional('a').overloaded([type('int')])

        when:
        def selected = check.typeOf(scope(), property, binding(path: ['x']), ['a'])

        then:
        1 * sourcePaths.types(['x'], inputs(), ctx) >> []
        0 * _

        expect:
        selected == type('String')
        errors.empty
    }

    def 'without a source, declared parts select the types that have a form'() {
        def built = binding(members: [b: binding()])

        when:
        def left = check.unsourced(built, [type('String'), type('T')], ctx)

        then:
        1 * shapes.of(type('String'), ctx) >> Optional.empty()
        1 * shapes.of(type('T'), ctx) >> Optional.of(form(Shape.of(1, []) { null }))
        0 * _

        expect:
        left == [type('T')]
        check.unsourced(binding(), [type('String'), type('T')], ctx) == [type('String'), type('T')]
    }

    def 'a property that nothing tells apart names its types and the source'() {
        def candidates = [type('b'), type('a')]

        expect:
        check.undecided(['x'], candidates, [type('c')]) == (
                "the target 'x' accepts a and b, and the source type c does not select one of them. Add a method of"
                + ' your own that gives one of these types, or one that creates the object')
        check.undecided(['x'], candidates, []).contains('accepts a and b, and nothing tells which one is meant.')
    }

    def 'a source path is unread only if it is declared and no type is at its end: path #path, sources #sources'() {
        expect:
        check.isUnread(binding(path: path), sources.collect { type(it) }) == unread

        where:
        path  | sources | unread
        ['x'] | []      | true
        ['x'] | ['a']   | false
        []    | []      | false
    }

    def 'without a source, more than one type is an error, and the first one stands for the property'() {
        def property = optional('a').overloaded([type('int')])

        when:
        def selected = check.single(scope(), property, binding(), [], ['a'])

        then:
        0 * _

        expect:
        selected == type('String')
        errors*.message.every { it.contains('nothing tells which one is meant') }
        errors.size() == 1
    }
}
