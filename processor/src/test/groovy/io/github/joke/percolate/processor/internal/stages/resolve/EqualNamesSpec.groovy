package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.UnmappedLevel
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.Read
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** Each open property gets the equally named property of the one source that has it. */
@Tag('unit')
class EqualNamesSpec extends Specification {

    ResolveCtx ctx = Mock()
    SourceReads reads = Mock()
    SourcePathCheck sourcePaths = Mock()
    CreationCheck creation = Mock()
    EqualNames names = new EqualNames(reads, sourcePaths, creation)

    Subject method = Mock()
    Subject first = Mock()
    Subject second = Mock()
    List<NameError> errors = []

    static Property property(final String name) {
        Property.required(name, type('String'))
    }

    static SourceReads.Found found() {
        new SourceReads.Found(null, new Read('read', 1, { it }, type('String')))
    }

    TargetCheck.Scope scope(final Map values = [:]) {
        new TargetCheck.Scope(ctx, values.subjects == null ? [:] : values.subjects, method, errors,
                values.rejected ?: false, values.inputs ?: inputs(input('person', type('Person'))), UnmappedLevel.ERROR, [])
    }

    EqualNames.Source source(final String path, final Subject subject = first) {
        new EqualNames.Source(path.split('\\.') as List, [type('Person')], subject)
    }

    def 'a mapping without a source takes the one parameter that is not ambient'() {
        expect:
        names.pathOf(scope(inputs: inputs(input('person', type('Person')), input('locale', type('L'), true))),
                new Fill([], [], [], first)) == ['person']
        names.pathOf(scope(), new Fill([], ['a', 'b'], [], first)) == ['a', 'b']
        names.pathOf(scope(inputs: inputs(input('a', type('A')), input('b', type('B')))), new Fill([], [], [], first)) == []
        names.pathOf(scope(inputs: inputs(input('a', type('A'), true))), new Fill([], [], [], first)) == []
        names.pathOf(scope(inputs: inputs(input('a', type('A'), true))), new Fill([], ['a'], [], first)) == ['a']
    }

    def 'a method without one such parameter needs a source'() {
        expect:
        names.noSource(scope(inputs: inputs(input('a', type('A')), input('b', type('B')), input('c', type('C'), true))))
                == '@MapAll needs a source, because the method has more than one parameter: a, b'
        names.noSource(scope(inputs: inputs(input('c', type('C'), true))))
                == '@MapAll needs a source, because the method has no parameter without @Ambient'
    }

    def 'a mapping without a source in a method with two parameters is an error'() {
        def two = scope(inputs: inputs(input('a', type('A')), input('b', type('B'))))

        when:
        def result = names.source(two, new Fill([], [], [], first))

        then:
        0 * _

        expect:
        result.empty
        errors*.message == ['@MapAll needs a source, because the method has more than one parameter: a, b']
        errors*.subject.every { it.is(first) }
    }

    def 'a wrong path is the error of a declared source path'() {
        def target = scope()

        when:
        def result = names.source(target, new Fill([], ['person', 'adress'], [], first))

        then:
        1 * sourcePaths.text(['person', 'adress'], target.inputs, ctx) >> Optional.of('wrong')
        0 * _

        expect:
        result.empty
        errors*.message == ['wrong']
        errors*.subject.every { it.is(first) }
    }

    def 'a path to a sequence is an error that names the sequence'() {
        def target = scope()

        when:
        def result = names.source(target, new Fill([], ['person', 'pets'], [], first))

        then:
        1 * sourcePaths.text(['person', 'pets'], target.inputs, ctx) >> Optional.empty()
        1 * sourcePaths.types(['person', 'pets'], target.inputs, ctx) >> [type('Optional')]
        1 * creation.peeled(type('Optional'), ctx) >> type('List')
        1 * reads.isSequence(type('List'), ctx) >> true
        0 * _

        expect:
        result.empty
        errors*.message == ["the source 'person.pets' is a " + type('Optional').text() + ', and @MapAll reads the'
                + ' properties of one object. Declare @MapAll on a method that converts one element']
    }

    def 'a correct path gives the source with its types'() {
        def target = scope()

        when:
        def result = names.source(target, new Fill([], ['person'], [], first))

        then:
        1 * sourcePaths.text(['person'], target.inputs, ctx) >> Optional.empty()
        1 * sourcePaths.types(['person'], target.inputs, ctx) >> [type('Person')]
        1 * creation.peeled(type('Person'), ctx) >> type('Person')
        1 * reads.isSequence(type('Person'), ctx) >> false
        0 * _

        expect:
        result.get() == source('person')
        errors.empty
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

    def 'a name that a source cannot read is said with the words of a declared source path'() {
        def person = new EqualNames.Source(['person'], [type('A'), type('B')], first)

        when:
        def texts = [names.cannotRead(scope(), person, 'name'), names.cannotRead(scope(), person, 'age')]

        then:
        1 * sourcePaths.hiddenReason(type('A'), 'name', ctx) >> Optional.empty()
        1 * sourcePaths.hiddenReason(type('B'), 'name', ctx) >> Optional.of('it is private')
        1 * sourcePaths.hiddenReason(type('A'), 'age', ctx) >> Optional.empty()
        1 * sourcePaths.hiddenReason(type('B'), 'age', ctx) >> Optional.empty()
        0 * _

        expect:
        texts == [Optional.of("cannot read 'person.name': it is private"), Optional.empty()]
    }

    def 'only an unsupplied name of a source that has an effect is said to be unreadable'() {
        def person = source('person')
        def home = source('home', second)
        EqualNames spied = Spy(constructorArgs: [reads, sourcePaths, creation])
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

    def 'a source has a property if one of its types reads the name'() {
        def person = new EqualNames.Source(['person'], [type('A'), type('B')], first)
        def home = new EqualNames.Source(['home'], [type('C')], second)

        when:
        def offer = names.offer(ctx, property('name'), [person, home])

        then:
        1 * reads.reads(type('A'), 'name', ctx) >> Stream.empty()
        1 * reads.reads(type('B'), 'name', ctx) >> Stream.of(found())
        1 * reads.reads(type('C'), 'name', ctx) >> Stream.empty()
        0 * _

        expect:
        offer == new EqualNames.Offer(property('name'), [person])
        !offer.duplicate
        new EqualNames.Offer(property('name'), [person, home]).duplicate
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
                + ' @Map(target = "in.id", source = "customer.id")']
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
        true     | [new EqualNames.Source(['a'], [], null), new EqualNames.Source(['b'], [], null)]
        false    | [new EqualNames.Source(['a'], [], null)]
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

    def 'a source without an open property has no effect'() {
        def used = source('person')
        def unused = source('home', second)
        def request = new EqualNames.Request([], [property('name')], [], 'Human')
        def target = scope()

        when:
        def idle = names.idle(target, request, [used, unused], [new EqualNames.Offer(property('name'), [used])])

        then:
        1 * sourcePaths.hiddenReason(type('Person'), 'name', ctx) >> Optional.empty()
        0 * _

        expect:
        idle*.message == ["@MapAll from 'home' has no effect: 'home' has no property with the name of an open property"
                + ' of Human']
        idle*.subject.every { it.is(second) }
    }

    def 'a source of a target without an open property says so'() {
        expect:
        names.noEffect(scope(), new EqualNames.Request([], [], [], 'Human'), source('person'))
                == "@MapAll from 'person' has no effect: Human has no property without a declaration"
    }

    def 'a source without an effect names the member that it cannot read'() {
        def request = new EqualNames.Request([], [property('id'), property('name')], [], 'Human')

        when:
        def text = names.noEffect(scope(), request, source('person'))

        then:
        1 * sourcePaths.hiddenReason(type('Person'), 'id', ctx) >> Optional.empty()
        1 * sourcePaths.hiddenReason(type('Person'), 'name', ctx) >> Optional.of('it is private')
        0 * _

        expect:
        text == "@MapAll from 'person' has no effect: it cannot read 'person.name': it is private"
    }

    def 'the open properties get the sources, without the duplicates and the repeated mappings'() {
        def fills = [new Fill([], ['person'], [], first), new Fill([], ['home'], [], second), new Fill([], ['nope'], [], second),
                     new Fill([], ['home'], [], first)]
        def request = new EqualNames.Request(fills, [property('id'), property('name'), property('age')], [], 'Human')
        def person = source('person')
        def home = source('home', second)
        def supplied = new EqualNames.Supplied(property('name'), null)
        def offered = [new EqualNames.Offer(property('id'), [person, home]),
                       new EqualNames.Offer(property('name'), [home])]
        EqualNames spied = Spy(constructorArgs: [reads, sourcePaths, creation])
        def target = scope()

        when:
        def result = spied.supply(target, request)

        then:
        4 * spied.pathOf(target) { it in fills } >> { _, Fill fill -> fill.sourcePath }
        1 * spied.source(target, fills[0]) >> Optional.of(person)
        1 * spied.source(target, fills[1]) >> Optional.of(home)
        1 * spied.source(target, fills[2]) >> Optional.empty()
        1 * spied.refuseRepeated(target, ['person'], [fills[0]]) >> {}
        1 * spied.refuseRepeated(target, ['home'], [fills[1], fills[3]]) >> {}
        1 * spied.offer(ctx, property('id'), [person, home]) >> new EqualNames.Offer(property('id'), [person, home])
        1 * spied.offer(ctx, property('name'), [person, home]) >> new EqualNames.Offer(property('name'), [home])
        1 * spied.offer(ctx, property('age'), [person, home]) >> new EqualNames.Offer(property('age'), [])
        1 * spied.duplicates(target, [], offered) >> {}
        1 * spied.isOnce([fills[0]]) >> true
        1 * spied.isOnce([fills[1], fills[3]]) >> false
        1 * spied.supplied(target, [], offered[1]) >> supplied
        1 * spied.idle(target, request, [person], offered) >> []
        1 * spied.unreadable(target, request.open, ['id', 'name'] as Set, [person, home], offered) >> ['hidden']
        1 * spied._
        0 * _

        expect:
        result.supplied == [supplied]
        result.settled == ['id', 'name'] as Set
        result.idle == []
        result.sources == [person, home]
        result.unreadable == ['hidden']
        result.broken
    }

    def 'a target without a mapping gets nothing'() {
        when:
        def result = names.supply(scope(), new EqualNames.Request([], [property('name')], [], 'Human'))

        then:
        0 * _

        expect:
        result == new EqualNames.Result([], [] as Set, [], [], [], false)
        errors.empty
    }

    def 'a mapping whose source cannot be read is broken'() {
        def fill = new Fill([], ['person'], [], first)
        def request = new EqualNames.Request([fill], [], [], 'Human')
        EqualNames spied = Spy(constructorArgs: [reads, sourcePaths, creation])
        def target = scope()

        when:
        def result = spied.supply(target, request)

        then:
        1 * spied.pathOf(target, fill) >> ['person']
        1 * spied.source(target, fill) >> Optional.empty()
        1 * spied.duplicates(target, [], []) >> {}
        1 * spied.idle(target, request, [], []) >> []
        1 * spied.unreadable(target, [], [] as Set, [], []) >> []
        1 * spied._
        0 * _

        expect:
        result.broken
    }

    def 'a mapping whose source is read is not broken'() {
        def fill = new Fill([], ['person'], [], first)
        def request = new EqualNames.Request([fill], [], [], 'Human')
        def person = source('person')
        EqualNames spied = Spy(constructorArgs: [reads, sourcePaths, creation])
        def target = scope()

        when:
        def result = spied.supply(target, request)

        then:
        1 * spied.pathOf(target, fill) >> ['person']
        1 * spied.source(target, fill) >> Optional.of(person)
        1 * spied.refuseRepeated(target, ['person'], [fill]) >> {}
        1 * spied.duplicates(target, [], []) >> {}
        1 * spied.isOnce([fill]) >> true
        1 * spied.idle(target, request, [person], []) >> []
        1 * spied.unreadable(target, [], [] as Set, [person], []) >> []
        1 * spied._
        0 * _

        expect:
        !result.broken
    }
}
