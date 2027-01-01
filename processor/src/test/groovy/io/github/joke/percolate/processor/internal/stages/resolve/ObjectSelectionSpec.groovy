package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.accessor.Read
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.directive.UnmappedLevel
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.BELOW
import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.ONLY
import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.TOP
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** A mapping supplies a property from its source, else from its second object. */
@Tag('unit')
class ObjectSelectionSpec extends Specification {

    ResolveCtx ctx = Mock()
    SourceReads reads = Mock()
    SourcePathCheck sourcePaths = Mock()
    ObjectSelection selection = new ObjectSelection(reads, sourcePaths)

    Subject method = Mock()
    Subject declared = Mock()
    List<NameError> errors = []

    static Property property(final String name) {
        Property.required(name, type('String'))
    }

    static SourceReads.Found found() {
        new SourceReads.Found(null, Read.withoutMember('read', 1, { it }, type('String')))
    }

    TargetCheck.Scope scope(final boolean rejected = false) {
        new TargetCheck.Scope(ctx, [:], method, errors, rejected, inputs(input('person', type('Person'))),
                UnmappedLevel.ERROR, [])
    }

    EqualNames.Source object(final String path, final EqualNames.Role role = ONLY) {
        new EqualNames.Source(path.split('\\.') as List, [type(path)], declared, role)
    }

    EqualNames.Mapping layered() {
        new EqualNames.Mapping(object('patch', TOP), Optional.of(object('current', BELOW)))
    }

    def 'an object has a property if one of its types reads the name'() {
        def person = new EqualNames.Source(['person'], [type('A'), type('B')], declared, ONLY)

        when:
        def has = selection.has(ctx, person, 'name')

        then:
        1 * reads.reads(type('A'), 'name', ctx) >> Stream.empty()
        1 * reads.reads(type('B'), 'name', ctx) >> Stream.of(found())
        0 * _

        expect:
        has
    }

    def 'the source supplies before the over: #first, #second'() {
        ObjectSelection spied = Spy(constructorArgs: [reads, sourcePaths])
        def mapping = layered()

        when:
        def supplier = spied.supplier(ctx, mapping, 'name')

        then:
        1 * spied.has(ctx, mapping.source, 'name') >> first
        asked * spied.has(ctx, mapping.over.get(), 'name') >> second
        1 * spied._
        0 * _

        expect:
        supplier.map { it.path }.orElse(null) == path

        where:
        first | second | asked | path
        true  | true   | 0     | ['patch']
        false | true   | 1     | ['current']
        false | false  | 1     | null
    }

    def 'an offer has the supplying object of each mapping'() {
        ObjectSelection spied = Spy(constructorArgs: [reads, sourcePaths])
        def one = layered()
        def two = new EqualNames.Mapping(object('home'), Optional.empty())

        when:
        def offer = spied.offer(ctx, property('name'), [one, two])

        then:
        1 * spied.supplier(ctx, one, 'name') >> Optional.of(one.over.get())
        1 * spied.supplier(ctx, two, 'name') >> Optional.empty()
        1 * spied._
        0 * _

        expect:
        offer == new EqualNames.Offer(property('name'), [one.over.get()])
        !offer.duplicate
        new EqualNames.Offer(property('name'), [one.source, two.source]).duplicate
    }

    def 'a name that an object cannot read is said with the words of a declared source path'() {
        def person = new EqualNames.Source(['person'], [type('A'), type('B')], declared, ONLY)

        when:
        def texts = [selection.cannotRead(scope(), person, 'name'), selection.cannotRead(scope(), person, 'age')]

        then:
        1 * sourcePaths.hiddenReason(type('A'), 'name', ctx) >> Optional.empty()
        1 * sourcePaths.hiddenReason(type('B'), 'name', ctx) >> Optional.of('it is private')
        1 * sourcePaths.hiddenReason(type('A'), 'age', ctx) >> Optional.empty()
        1 * sourcePaths.hiddenReason(type('B'), 'age', ctx) >> Optional.empty()
        0 * _

        expect:
        texts == [Optional.of("cannot read 'person.name': it is private"), Optional.empty()]
    }

    def 'only an unsupplied name of an object that has an effect is said to be unreadable'() {
        ObjectSelection spied = Spy(constructorArgs: [reads, sourcePaths])
        def person = object('person')
        def home = object('home')
        def target = scope()

        when:
        def texts = spied.unreadable(target, [property('id'), property('name')], ['id'] as Set, [person, home],
                [new EqualNames.Offer(property('id'), [person])])

        then:
        1 * spied.cannotRead(target, person, 'name') >> Optional.of('cannot read it')
        1 * spied._
        0 * _

        expect:
        texts == ['@MapAll cannot read it']
    }

    def 'a member of the source that cannot be read stops the fallback to the over: rejected=#rejected'() {
        ObjectSelection spied = Spy(constructorArgs: [reads, sourcePaths])
        def mapping = layered()
        def over = mapping.over.get()
        def offers = [new EqualNames.Offer(property('name'), [over]),
                      new EqualNames.Offer(property('id'), [over]),
                      new EqualNames.Offer(property('age'), [mapping.source])]
        def target = scope(rejected)

        when:
        def blocked = spied.blocked(target, mapping, over, offers)

        then:
        1 * spied.cannotRead(target, mapping.source, 'name') >> Optional.of("cannot read 'patch.name'")
        1 * spied.cannotRead(target, mapping.source, 'id') >> Optional.empty()
        1 * spied._
        0 * _

        expect:
        blocked
        errors*.message == messages
        errors*.subject.every { it.is(declared) }

        where:
        rejected | messages
        false    | ["@MapAll cannot read 'patch.name'"]
        true     | []
    }

    def 'the refused mappings are those with an over that is blocked'() {
        ObjectSelection spied = Spy(constructorArgs: [reads, sourcePaths])
        def one = layered()
        def two = new EqualNames.Mapping(object('other', TOP), Optional.of(object('below', BELOW)))
        def target = scope()

        when:
        def refused = spied.refuseBlocked(target, [one, two], [])

        then:
        1 * spied.blocked(target, one, one.over.get(), []) >> true
        1 * spied.blocked(target, two, two.over.get(), []) >> false
        1 * spied._
        0 * _

        expect:
        refused == [one]
    }

    def 'a mapping without an over is never refused'() {
        def mapping = new EqualNames.Mapping(object('home'), Optional.empty())

        when:
        def refused = selection.refuseBlocked(scope(), [mapping], [new EqualNames.Offer(property('id'), [mapping.source])])

        then:
        0 * _

        expect:
        refused == []
    }

    def 'an excluded name has no supplier'() {
        def mapping = new EqualNames.Mapping(object('person'), Optional.empty(), true, ['name'] as Set)

        when:
        def supplier = selection.supplier(ctx, mapping, 'name')

        then:
        0 * _

        expect:
        !supplier.present
    }
}
