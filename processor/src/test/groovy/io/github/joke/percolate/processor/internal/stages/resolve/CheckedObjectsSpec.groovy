package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.directive.UnmappedLevel
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.resolve.SourceCheck.Standing.BELOW
import static io.github.joke.percolate.processor.internal.stages.resolve.SourceCheck.Standing.PATCH
import static io.github.joke.percolate.processor.internal.stages.resolve.SourceCheck.Standing.PLAIN
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.sourcePath
import static io.github.joke.percolate.processor.test.Graphs.type

/** The objects that the check of the source reads, and what each of them is. */
@Tag('unit')
class CheckedObjectsSpec extends Specification {

    MappingSources mappings = Mock()
    SourcePaths paths = Mock()
    SourceData data = Mock()
    ResolveCtx ctx = Mock()
    CheckedObjects objects = new CheckedObjects(mappings, paths, new TargetNames(), data)

    Subject method = Stub()
    Subject declared = Stub()
    Subject other = Stub()

    static SourceCheck.Checked checked(final String path, final Subject subject,
                                       final SourceCheck.Standing standing = PLAIN,
                                       final Map<SourcePath, String> replaced = [:]) {
        new SourceCheck.Checked(sourcePath(path, [type('T')]), subject, standing, replaced, [])
    }

    TargetCheck.Scope scope() {
        new TargetCheck.Scope(ctx, [:], method, [], false,
                inputs(input('current', type('Current')), input('locale', type('Locale'), true)),
                UnmappedLevel.ERROR, [])
    }

    def 'each parameter without @Ambient is checked at the method'() {
        def target = scope()

        when:
        def found = objects.parameters(target).toList()

        then:
        1 * paths.start(['current'], target.inputs) >> sourcePath('current', [type('T')])
        0 * _

        expect:
        found == [checked('current', method)]
    }

    def 'the object at the source is a patch only with an over: #standing'() {
        def fill = new Fill([], ['patch'], over, declared)
        def target = scope()

        when:
        def found = objects.source(target, fill)

        then:
        1 * mappings.pathOf(target, fill) >> ['patch']
        1 * paths.resolve(['patch'], target.inputs, ctx) >> sourcePath('patch', [type('T')])
        0 * _

        expect:
        found == checked('patch', declared, standing)

        where:
        over        | standing
        []          | PLAIN
        ['current'] | PATCH
    }

    def 'each object gets the path of each property that is data'() {
        def object = checked('current', declared)

        when:
        def found = objects.withProperties(object, ctx)

        then:
        1 * data.names([type('T')], ctx) >> ['a', 'b']
        1 * paths.below(object.path, 'a', ctx) >> sourcePath('current.a')
        1 * paths.below(object.path, 'b', ctx) >> sourcePath('current.b')
        0 * _

        expect:
        found.properties == [sourcePath('current.a'), sourcePath('current.b')]
        found.path == object.path
    }

    def 'the binding at a target path'() {
        def city = binding(path: ['p', 'city'])
        def address = binding(members: [city: city])
        def root = binding(members: [address: address])

        when:
        def found = [objects.at(root, []), objects.at(root, ['address', 'city']), objects.at(root, ['Address']),
                     objects.at(root, ['other'])]

        then:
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
        1 * paths.resolve(['current'], scoped.inputs, ctx) >> sourcePath('current', [type('T')])
        calls * paths.below(sourcePath('current', [type('T')]), name, ctx) >> sourcePath("current.${name}")
        0 * _

        expect:
        found == checked('current', declared, BELOW,
                replaced.collectEntries { path, text -> [(sourcePath(path)): text] })

        where:
        target      | calls | name      | replaced
        []          | 1     | 'address' | ['current.address': 'address']
        ['address'] | 1     | 'city'    | ['current.city': 'address.city']
        ['Address'] | 1     | 'city'    | ['current.city': 'Address.city']
        ['other']   | 0     | 'none'    | [:]
    }

    def 'the facts of one path are put together'() {
        CheckedObjects spied = Spy(constructorArgs: [mappings, paths, new TargetNames(), data])
        def first = checked('p', declared, BELOW, [(sourcePath('p.a')): 'a'])
        def second = checked('p', other, PLAIN, [(sourcePath('p.b')): 'b'])

        when:
        def merged = spied.merged(first, second)

        then:
        1 * spied.place(first, second) >> declared
        1 * spied.standing(first, second) >> PATCH
        1 * spied._
        0 * _

        expect:
        merged == checked('p', declared, PATCH, [(sourcePath('p.a')): 'a', (sourcePath('p.b')): 'b'])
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
        CheckedObjects spied = Spy(constructorArgs: [mappings, paths, new TargetNames(), data])
        def fill = new Fill([], ['patch'], ['current'], declared)
        def root = binding()
        def parameter = checked('current', method)
        def patch = checked('patch', declared, PATCH)
        def over = checked('current', declared, BELOW)
        def merged = checked('current', declared, BELOW)
        def filled = checked('current', other, BELOW)
        def filledPatch = checked('patch', other, PATCH)
        def target = scope()

        when:
        def found = spied.of(target, [fill], root)

        then:
        1 * spied.parameters(target) >> [parameter].stream()
        1 * spied.source(target, fill) >> patch
        1 * spied.over(target, fill, root) >> over
        1 * spied.merged(parameter, over) >> merged
        1 * spied.withProperties(merged, ctx) >> filled
        1 * spied.withProperties(patch, ctx) >> filledPatch
        1 * spied._
        0 * _

        expect:
        found.keySet().toList() == [['current'], ['patch']]
        found[['current']].is(filled)
        found[['patch']].is(filledPatch)
    }

    def 'a mapping without an over has no object below it'() {
        CheckedObjects spied = Spy(constructorArgs: [mappings, paths, new TargetNames(), data])
        def fill = new Fill([], ['person'], [], declared)
        def source = checked('person', declared)
        def filled = checked('person', method)
        def target = scope()

        when:
        def found = spied.of(target, [fill], binding())

        then:
        1 * spied.parameters(target) >> [].stream()
        1 * spied.source(target, fill) >> source
        1 * spied.withProperties(source, ctx) >> filled
        1 * spied._
        0 * _

        expect:
        found == [(['person']): filled]
    }
}
