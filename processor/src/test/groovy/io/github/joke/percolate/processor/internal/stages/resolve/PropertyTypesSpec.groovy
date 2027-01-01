package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.directive.UnmappedLevel
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.construction.Shape
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.processor.internal.stages.expand.NamedCalls
import io.github.joke.percolate.spi.method.CallableMethods
import java.util.stream.Stream
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/** Which type of a property that accepts more than one takes the supply. */
@Tag('unit')
class PropertyTypesSpec extends Specification {

    ResolveCtx ctx = Mock()
    Shapes shapes = Mock()
    SourcePaths paths = Mock()
    Overloads overloads = Mock()
    CreationCheck creation = Mock()
    NamedCalls calls = Mock()
    PropertyTypes check = new PropertyTypes(shapes, paths, overloads, creation, calls)

    Subject method = Mock()
    List<NameError> errors = []

    static Property optional(final String name) {
        Property.optional(name, type('String'))
    }

    static Shapes.Form form(final Shape shape) {
        new Shapes.Form(null, shape)
    }

    TargetCheck.Scope scope() {
        new TargetCheck.Scope(ctx, [:], method, errors, false, inputs(), UnmappedLevel.ERROR, [])
    }

    def 'a property with one type takes it, without a look at the source'() {
        expect:
        check.typeOf(scope(), optional('a'), binding(path: ['x']), ['a']) == Optional.of(type('String'))
    }

    def 'the type of an overloaded property is the chosen one'() {
        PropertyTypes spied = Spy(constructorArgs: [shapes, paths, overloads, creation, calls])
        def property = optional('a').overloaded([type('int')])
        def member = binding()
        def target = scope()

        when:
        def selected = spied.typeOf(target, property, member, ['a'])

        then:
        1 * spied.chosen(target, property, member, ['a']) >> Optional.of(type('int'))
        1 * spied._
        0 * _

        expect:
        selected == Optional.of(type('int'))
    }

    def 'the source selects the type, and a source path that does not exist selects nothing: sources #sources'() {
        PropertyTypes spied = Spy(constructorArgs: [shapes, paths, overloads, creation, calls])
        def property = optional('a').overloaded([type('int')])
        def member = binding(path: ['x', 'y'])
        def target = scope()
        def found = sources.collect { type(it) }

        when:
        def selected = spied.chosen(target, property, member, ['a'])

        then:
        1 * spied.sourcePath(member) >> ['x', 'y']
        1 * paths.resolve(['x', 'y'], inputs(), ctx) >> new SourcePath([], found)
        1 * spied.isUnread(['x', 'y'], found) >> sources.empty
        asked * spied.single(target, property, member, found, ['a']) >> Optional.of(type('int'))
        1 * spied._
        0 * _

        expect:
        selected == Optional.of(type(expected))

        where:
        sources | asked | expected
        []      | 0     | 'String'
        ['int'] | 1     | 'int'
    }

    def 'with a named method, its results select the type'() {
        PropertyTypes spied = Spy(constructorArgs: [shapes, paths, overloads, creation, calls])
        def property = optional('a').overloaded([type('int')])
        def member = binding(path: ['x']).withUsing(Optional.of('conv'))
        def target = scope()

        when:
        def selected = spied.chosen(target, property, member, ['a'])

        then:
        1 * spied.sourcePath(member) >> ['x']
        1 * paths.resolve(['x'], inputs(), ctx) >> new SourcePath([], [type('S')])
        1 * spied.isUnread(['x'], [type('S')]) >> false
        1 * spied.results('conv', type('String'), member, [type('S')], target) >> [type('R')]
        1 * spied.single(target, property, member, [type('R')], ['a']) >> Optional.of(type('int'))
        1 * spied._
        0 * _

        expect:
        selected == Optional.of(type('int'))
    }

    def 'the source path of a member with a default stands below it: #path'() {
        expect:
        check.sourcePath(member) == path

        where:
        member                                                      | path
        binding(path: ['x'])                                        | ['x']
        binding(members: [(Goal.ARGUMENT): binding(path: ['y'])])   | ['y']
        binding()                                                   | []
    }

    def 'one type that is left is selected, else it is an error: left #left'() {
        PropertyTypes spied = Spy(constructorArgs: [shapes, paths, overloads, creation, calls])
        def property = optional('a').overloaded([type('int')])
        def member = binding()
        def target = scope()

        when:
        def selected = spied.single(target, property, member, [type('int')], ['a'])

        then:
        1 * spied.sourced(member, [type('String'), type('int')], [type('int')], ctx) >> left.collect { type(it) }
        failures * spied.undecided(['a'], [type('String'), type('int')], [type('int')], Optional.empty()) >> 'undecided'
        1 * spied._
        0 * _

        expect:
        selected == Optional.ofNullable(failures ? null : type(left.first()))
        errors*.message == ['undecided'] * failures

        where:
        left              | failures
        ['int']           | 0
        []                | 1
        ['String', 'int'] | 1
    }

    def 'without a source, the declared parts select'() {
        PropertyTypes spied = Spy(constructorArgs: [shapes, paths, overloads, creation, calls])
        def property = optional('a').overloaded([type('int')])
        def member = binding()
        def target = scope()

        when:
        def selected = spied.single(target, property, member, [], ['a'])

        then:
        1 * spied.unsourced(member, [type('String'), type('int')], ctx) >> [type('int')]
        1 * spied._
        0 * _

        expect:
        selected == Optional.of(type('int'))
    }

    def 'the types that accept the absence are asked first, then all: taken #taken'() {
        PropertyTypes spied = Spy(constructorArgs: [shapes, paths, overloads, creation, calls])
        def candidates = [type('String'), nullable('Object')]
        def sources = [nullable('String')]
        def member = binding()

        when:
        def left = spied.sourced(member, candidates, sources, ctx)

        then:
        1 * creation.peeled(sources[0], ctx) >> type('String')
        1 * spied.accepting(member, candidates, sources, ctx) >> [candidates[1]]
        1 * overloads.select([candidates[1]], sources, [type('String')], ctx) >> taken.collect { candidates[it] }
        again * overloads.select(candidates, sources, [type('String')], ctx) >> [candidates[0]]
        1 * spied._
        0 * _

        expect:
        left == [candidates[expected]]

        where:
        taken | again | expected
        [1]   | 0     | 1
        []    | 1     | 0
    }

    def 'a type accepts the absence only of a source that can be absent: #absent'() {
        def candidates = [type('String'), nullable('Object')]

        when:
        def found = check.accepting(binding(), candidates, [absent ? nullable('String') : type('String')], ctx)

        then:
        _ * ctx.containerOf { it != null } >> Optional.empty()
        0 * _

        expect:
        found == (absent ? [candidates[1]] : [])

        where:
        absent << [true, false]
    }

    def 'with a default, a source that can be absent does not limit the types'() {
        def member = binding(members: [(Goal.ARGUMENT): binding(path: ['x'])])

        expect:
        check.accepting(member, [nullable('Object')], [nullable('String')], ctx) == []
    }

    def 'without a source, a target with declared parts is one of the types that have properties'() {
        PropertyTypes spied = Spy(constructorArgs: [shapes, paths, overloads, creation, calls])
        def built = binding(members: [b: binding()])
        def candidates = [type('String'), type('T'), type('U')]

        when:
        def left = spied.unsourced(built, candidates, ctx)

        then:
        _ * spied.properties(type('String'), ctx) >> []
        _ * spied.properties(type('T'), ctx) >> [optional('b')]
        _ * spied.properties(type('U'), ctx) >> [optional('c')]
        _ * spied.hasAll([optional('b')], built) >> fits
        _ * spied.hasAll([optional('c')], built) >> false
        1 * spied._
        0 * _

        expect:
        left == expected.collect { type(it) }

        where:
        fits  | expected
        true  | ['T']
        false | ['T', 'U']
    }

    def 'without declared parts, each type is left'() {
        expect:
        check.unsourced(binding(), [type('String'), type('T')], ctx) == [type('String'), type('T')]
    }

    def 'the properties of a type are those of its form'() {
        when:
        def found = check.properties(type('T'), ctx)
        def none = check.properties(type('String'), ctx)

        then:
        1 * shapes.of(type('T'), ctx) >> Optional.of(form(Shape.of(1, [optional('b')]) { null }))
        1 * shapes.of(type('String'), ctx) >> Optional.empty()
        0 * _

        expect:
        found == [optional('b')]
        none == []
    }

    def 'a type has all declared names, the ignored ones too: #names'() {
        expect:
        check.hasAll(names.collect { optional(it) }, binding(members: [B: binding()], ignored: ['c'])) == all

        where:
        names      | all
        ['b', 'c'] | true
        ['b']      | false
        ['c']      | false
    }

    def 'a property that nothing tells apart names its types and the source'() {
        def candidates = [type('b'), type('a')]

        expect:
        check.undecided(['x'], candidates, [type('c')], Optional.empty()) == (
                "the target 'x' accepts a and b, and the source type c does not select one of them. Add a method of"
                + ' your own that gives one of these types, or one that creates the object')
        check.undecided(['x'], candidates, [], Optional.empty()).contains('accepts a and b, and nothing tells which one is meant.')
    }

    def 'a source path is unread only if it is declared and no type is at its end: path #path, sources #sources'() {
        expect:
        check.isUnread(path, sources.collect { type(it) }) == unread

        where:
        path  | sources | unread
        ['x'] | []      | true
        ['x'] | ['a']   | false
        []    | []      | false
    }

    def 'with a named method the results of the selected methods count, else each one of the name: #selected'() {
        PropertyTypes spied = Spy(constructorArgs: [shapes, paths, overloads, creation, calls])
        def target = scope()
        def found = selected.collect { type(it) }
        def member = binding(path: ['s'], bound: true).withUsing(Optional.of('conv'))

        when:
        def results = spied.results('conv', type('T'), member, [type('S')], target)

        then:
        1 * spied.bySource('conv', type('T'), [type('S')], target) >> found
        asked * spied.declared('conv', ctx) >> [type('D')]
        1 * spied._
        0 * _

        expect:
        results == expected.collect { type(it) }

        where:
        selected | asked | expected
        ['A']    | 0     | ['A']
        []       | 1     | ['D']
    }

    def 'without a source, the methods that get the parameters by name give the results'() {
        def member = binding(bound: true).withUsing(Optional.of('conv'))

        when:
        def results = check.results('conv', type('T'), member, [], scope())

        then:
        1 * calls.resultsByName('conv', type('T'), inputs(), ctx) >> [type('A')]
        0 * _

        expect:
        results == [type('A')]
    }

    def 'each source has its selected methods'() {
        def target = scope()

        when:
        def results = check.bySource('conv', type('T'), [type('S'), type('P')], target)

        then:
        1 * calls.results('conv', type('S'), type('T'), inputs(), ctx) >> [type('A')]
        1 * calls.results('conv', type('P'), type('T'), inputs(), ctx) >> [type('A')]
        0 * _

        expect:
        results == [type('A')]
    }

    def 'each result of the methods with a name is listed once'() {
        CallableMethods methods = Mock()
        def first = call(method('conv', type('A').type))
        def second = call(method('conv', type('A').type))

        when:
        def results = check.declared('conv', ctx)

        then:
        1 * ctx.callableMethods() >> methods
        1 * methods.named('conv') >> Stream.of(first, second)
        1 * ctx.typeUse(first.method.returnType, first.method.method) >> type('A')
        1 * ctx.typeUse(second.method.returnType, second.method.method) >> type('A')
        0 * _

        expect:
        results == [type('A')]
    }
}
