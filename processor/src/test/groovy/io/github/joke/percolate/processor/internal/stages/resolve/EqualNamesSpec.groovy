package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.directive.UnmappedLevel
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** Each open property gets the equally named property of the one source that has it. */
@Tag('unit')
class EqualNamesSpec extends Specification {

    ResolveCtx ctx = Mock()
    MappingSources sources = Mock()
    ObjectSelection selection = Mock()
    IdleMappings idle = Mock()
    EqualNames names = new EqualNames(sources, selection, idle)

    Subject method = Mock()
    Subject first = Mock()
    Subject second = Mock()
    List<NameError> errors = []

    static Property property(final String name) {
        Property.required(name, type('String'))
    }

    TargetCheck.Scope scope(final Map values = [:]) {
        new TargetCheck.Scope(ctx, values.subjects == null ? [:] : values.subjects, method, errors,
                values.rejected ?: false, values.inputs ?: inputs(input('person', type('Person'))), UnmappedLevel.ERROR, [])
    }

    EqualNames.Source source(final String path, final Subject subject = first,
                             final EqualNames.Role role = EqualNames.Role.ONLY) {
        new EqualNames.Source(path.split('\\.') as List, [type('Person')], subject, role)
    }

    EqualNames.Mapping mapping(final EqualNames.Source source, final EqualNames.Source over = null) {
        new EqualNames.Mapping(source, Optional.ofNullable(over))
    }

    def 'a repeated mapping is an error at the second declaration'() {
        def one = new Fill([], ['person'], [], first)

        when:
        names.refuseRepeated(scope(), ['person'], [one])
        names.refuseRepeated(scope(), ['person'], [one, new Fill([], [], [], second)])

        then:
        0 * _

        expect:
        names.isOnce([one])
        !names.isOnce([one, one])
        errors*.message == ["@MapAll from 'person' is declared two times. Remove one of them"]
        errors*.subject.every { it.is(second) }
    }

    def 'one error names all properties that more than one source has'() {
        def sources = [source('customer'), source('order.customer', second)]

        when:
        names.duplicates(scope(), ['in'], [
                new EqualNames.Offer(property('id'), sources),
                new EqualNames.Offer(property('name'), [sources.first()]),
                new EqualNames.Offer(property('version'), sources.reverse())])

        then:
        0 * _

        expect:
        errors*.message == ["more than one @MapAll supplies 'in.id' (customer.id, order.customer.id), 'in.version'"
                + ' (order.customer.version, customer.version). Add a @Map for each, such as'
                + ' @Map(target = "in.id", source = "customer.id"), or declare with \'over\' which object wins']
        errors*.subject.every { it.is(first) }
    }

    def 'no duplicate is reported if a declaration is rejected, or if there is none'() {
        def offer = new EqualNames.Offer(property('id'), offered)

        when:
        names.duplicates(scope(rejected: rejected), [], [offer])

        then:
        0 * _

        expect:
        errors.empty

        where:
        rejected | offered
        true     | [new EqualNames.Source(['a'], [], null, null), new EqualNames.Source(['b'], [], null, null)]
        false    | [new EqualNames.Source(['a'], [], null, null)]
    }

    def 'a supply is the binding of a declared source path, and its errors stand at the mapping'() {
        def subjects = [:]
        def offer = new EqualNames.Offer(property('city'), [source('person.home')])

        when:
        def supplied = names.supplied(scope(subjects: subjects), ['address'], offer)

        then:
        0 * _

        expect:
        supplied.property == property('city')
        supplied.binding.bound
        supplied.binding.sourcePath == ['person', 'home', 'city']
        supplied.binding.members == [:]
        supplied.binding.ignored == [] as Set
        supplied.binding.options == []
        subjects.keySet() == ['address.city'] as Set
        subjects['address.city'].is(first)
    }

    def 'the text of a duplicate with an over names each path one time, and not over'() {
        def current = source('current', first, EqualNames.Role.BELOW)

        expect:
        names.duplicateText(scope(), [], [new EqualNames.Offer(property('status'), [current, current])])
                == 'more than one @MapAll supplies \'status\' (current.status). Add a @Map for each, such as ' +
                '@Map(target = "status", source = "current.status")'
    }

    def 'the open properties get the objects, without the duplicates, the repeated and the refused mappings'() {
        def fills = [new Fill([], ['person'], [], first), new Fill([], ['home'], [], second),
                     new Fill([], ['nope'], [], second), new Fill([], ['home'], [], first),
                     new Fill([], ['patch'], ['current'], first)]
        def request = new EqualNames.Request(fills, [property('id'), property('name'), property('age')], [], 'Human')
        def person = mapping(source('person'))
        def home = mapping(source('home', second))
        def current = source('current', first, EqualNames.Role.BELOW)
        def patch = mapping(source('patch', first, EqualNames.Role.TOP), current)
        def all = [person, home, patch]
        def objects = [person.source, home.source, patch.source, current]
        def supplied = new EqualNames.Supplied(property('name'), null)
        def offered = [new EqualNames.Offer(property('id'), [person.source, home.source]),
                       new EqualNames.Offer(property('name'), [home.source])]
        def broken = new NameError(second, 'idle')
        EqualNames spied = Spy(constructorArgs: [sources, selection, idle])
        def target = scope()

        when:
        def result = spied.supply(target, request)

        then:
        5 * sources.pathOf(target) { it in fills } >> { _, Fill fill -> fill.sourcePath }
        1 * sources.mapping(target, fills[0]) >> Optional.of(person)
        1 * sources.mapping(target, fills[1]) >> Optional.of(home)
        1 * sources.mapping(target, fills[2]) >> Optional.empty()
        1 * sources.mapping(target, fills[4]) >> Optional.of(patch)
        1 * spied.refuseRepeated(target, ['person'], [fills[0]]) >> {}
        1 * spied.refuseRepeated(target, ['home'], [fills[1], fills[3]]) >> {}
        1 * spied.refuseRepeated(target, ['patch'], [fills[4]]) >> {}
        1 * selection.offer(ctx, property('id'), all) >> offered[0]
        1 * selection.offer(ctx, property('name'), all) >> offered[1]
        1 * selection.offer(ctx, property('age'), all) >> new EqualNames.Offer(property('age'), [])
        1 * spied.duplicates(target, [], offered) >> {}
        1 * selection.refuseBlocked(target, all, offered) >> [patch]
        1 * spied.isOnce([fills[0]]) >> true
        1 * spied.isOnce([fills[1], fills[3]]) >> false
        1 * spied.supplied(target, [], offered[1]) >> supplied
        1 * idle.idle(target, request, [person], offered) >> [broken]
        1 * selection.unreadable(target, request.open, ['id', 'name'] as Set, objects, offered) >> ['hidden']
        1 * spied._
        0 * _

        expect:
        result.supplied == [supplied]
        result.settled == ['id', 'name'] as Set
        result.idle == [broken]
        result.sources == objects
        result.unreadable == ['hidden']
        result.broken
    }

    def 'a target without a mapping gets nothing'() {
        def request = new EqualNames.Request([], [property('name')], [], 'Human')
        def target = scope()

        when:
        def result = names.supply(target, request)

        then:
        1 * selection.offer(ctx, property('name'), []) >> new EqualNames.Offer(property('name'), [])
        1 * selection.refuseBlocked(target, [], []) >> []
        1 * idle.idle(target, request, [], []) >> []
        1 * selection.unreadable(target, request.open, [] as Set, [], []) >> []
        0 * _

        expect:
        result == new EqualNames.Result([], [] as Set, [], [], [], false)
        errors.empty
    }

    def 'a mapping is broken if its objects cannot be read: #read'() {
        def fill = new Fill([], ['person'], [], first)
        def request = new EqualNames.Request([fill], [], [], 'Human')
        def person = mapping(source('person'))
        def target = scope()

        when:
        def result = names.supply(target, request)

        then:
        1 * sources.pathOf(target, fill) >> ['person']
        1 * sources.mapping(target, fill) >> Optional.ofNullable(read ? person : null)
        1 * selection.refuseBlocked(target, read ? [person] : [], []) >> []
        1 * idle.idle(target, request, read ? [person] : [], []) >> []
        1 * selection.unreadable(target, [], [] as Set, read ? [person.source] : [], []) >> []
        0 * _

        expect:
        result.broken == !read

        where:
        read << [true, false]
    }

    def 'a derived mapping excludes #name by name, without the case of the first letter: #excluded'() {
        def mapping = new EqualNames.Mapping(source('person'), Optional.empty(), true, ['Name'] as Set)

        expect:
        mapping.excludes(name) == excluded

        where:
        name   | excluded
        'name' | true
        'Name' | true
        'age'  | false
    }
}
