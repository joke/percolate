package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.UnmappedLevel
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.resolve.SourceCheck.Standing.BELOW
import static io.github.joke.percolate.processor.internal.stages.resolve.SourceCheck.Standing.PATCH
import static io.github.joke.percolate.processor.internal.stages.resolve.SourceCheck.Standing.PLAIN
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** The objects that the check of the source reads, and what each of them is. */
@Tag('unit')
class CheckedObjectsSpec extends Specification {

    MappingSources mappings = Mock()
    SourcePathCheck sourcePaths = Mock()
    ResolveCtx ctx = Mock()
    PathMatch match = Mock()
    CheckedObjects objects = new CheckedObjects(mappings, sourcePaths, match)

    Subject method = Stub()
    Subject declared = Stub()
    Subject other = Stub()

    static SourceCheck.Checked checked(final String path, final Subject subject,
                                       final SourceCheck.Standing standing = PLAIN,
                                       final Map<List<String>, String> replaced = [:]) {
        new SourceCheck.Checked(path.split('\\.').toList(), [type('T')], subject, standing, replaced)
    }

    TargetCheck.Scope scope() {
        new TargetCheck.Scope(ctx, [:], method, [], false,
                inputs(input('current', type('Current')), input('locale', type('Locale'), true)),
                UnmappedLevel.ERROR, [])
    }

    def 'each parameter without @Ambient is checked at the method'() {
        expect:
        objects.parameters(scope()).toList() ==
                [new SourceCheck.Checked(['current'], [type('Current')], method, PLAIN, [:])]
    }

    def 'the object at the source is a patch only with an over: #standing'() {
        def fill = new Fill([], ['patch'], over, declared)
        def target = scope()

        when:
        def found = objects.source(target, fill)

        then:
        1 * mappings.pathOf(target, fill) >> ['patch']
        1 * sourcePaths.types(['patch'], target.inputs, ctx) >> [type('T')]
        0 * _

        expect:
        found == checked('patch', declared, standing)

        where:
        over        | standing
        []          | PLAIN
        ['current'] | PATCH
    }

    def 'the binding at a target path'() {
        def city = binding(path: ['p', 'city'])
        def address = binding(members: [city: city])
        def root = binding(members: [address: address])

        when:
        def found = [objects.at(root, []), objects.at(root, ['address', 'city']), objects.at(root, ['Address']),
                     objects.at(root, ['other'])]

        then:
        1 * match.isSameName('address', 'Address') >> true
        1 * match.isSameName('address', 'other') >> false
        0 * _

        expect:
        found == [Optional.of(root), Optional.of(city), Optional.of(address), Optional.empty()]
    }

    def 'the object at an over replaces each property that the target of the mapping has a supply for: #target'() {
        def fill = new Fill(target, ['patch'], ['current'], declared)
        def root = binding(members: [address: binding(members: [city: binding(path: ['patch', 'city'])])])
        def scoped = scope()

        when:
        def found = objects.over(scoped, fill, root)

        then:
        1 * sourcePaths.types(['current'], scoped.inputs, ctx) >> [type('T')]
        calls * match.isSameName('address', 'other') >> false
        0 * _

        expect:
        found == checked('current', declared, BELOW, replaced)

        where:
        target      | calls | replaced
        []          | 0     | [(['current', 'address']): 'address']
        ['address'] | 0     | [(['current', 'city']): 'address.city']
        ['other']   | 1     | [:]
    }

    def 'the facts of one path are put together'() {
        CheckedObjects spied = Spy(constructorArgs: [mappings, sourcePaths, match])
        def first = checked('p', declared, BELOW, [(['p', 'a']): 'a'])
        def second = checked('p', other, PLAIN, [(['p', 'b']): 'b'])

        when:
        def merged = spied.merged(first, second)

        then:
        1 * spied.place(first, second) >> declared
        1 * spied.standing(first, second) >> PATCH
        1 * spied._
        0 * _

        expect:
        merged == checked('p', declared, PATCH, [(['p', 'a']): 'a', (['p', 'b']): 'b'])
    }

    def 'the mapping with an over gives the place: #first and #second'() {
        def earlier = checked('p', declared, first)
        def later = checked('p', other, second)

        expect:
        objects.place(earlier, later).is(fromFirst ? declared : other)
        objects.standing(earlier, later) == strongest

        where:
        first | second | fromFirst | strongest
        PATCH | PLAIN  | true      | PATCH
        BELOW | PLAIN  | true      | BELOW
        BELOW | PATCH  | false     | PATCH
        PATCH | BELOW  | false     | PATCH
        PLAIN | PLAIN  | false     | PLAIN
        PLAIN | BELOW  | false     | BELOW
    }

    def 'the objects are the parameters, then the sources, then the objects at an over, one for each path'() {
        CheckedObjects spied = Spy(constructorArgs: [mappings, sourcePaths, match])
        def fill = new Fill([], ['patch'], ['current'], declared)
        def root = binding()
        def parameter = checked('current', method)
        def patch = checked('patch', declared, PATCH)
        def over = checked('current', declared, BELOW)
        def merged = checked('current', declared, BELOW)
        def target = scope()

        when:
        def found = spied.of(target, [fill], root)

        then:
        1 * spied.parameters(target) >> [parameter].stream()
        1 * spied.source(target, fill) >> patch
        1 * spied.over(target, fill, root) >> over
        1 * spied.merged(parameter, over) >> merged
        1 * spied._
        0 * _

        expect:
        found.keySet().toList() == [['current'], ['patch']]
        found[['current']].is(merged)
        found[['patch']].is(patch)
    }
}
