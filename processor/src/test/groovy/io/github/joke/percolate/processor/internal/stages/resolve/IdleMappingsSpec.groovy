package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.directive.UnmappedLevel
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.BELOW
import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.ONLY
import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.TOP
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** The mappings of equal names, and second objects, that supply nothing. */
@Tag('unit')
class IdleMappingsSpec extends Specification {

    ResolveCtx ctx = Mock()
    ObjectSelection selection = Mock()
    IdleMappings mappings = new IdleMappings(selection)

    Subject method = Mock()
    Subject declared = Mock()

    static Property property(final String name) {
        Property.required(name, type('String'))
    }

    TargetCheck.Scope scope() {
        new TargetCheck.Scope(ctx, [:], method, [], false, inputs(input('person', type('Person'))),
                UnmappedLevel.ERROR, [])
    }

    EqualNames.Source object(final String path, final EqualNames.Role role = ONLY) {
        new EqualNames.Source(path.split('\\.') as List, [type(path)], declared, role)
    }

    EqualNames.Request request(final List<String> open) {
        new EqualNames.Request([], open.collect { property(it) }, [], 'Human')
    }

    def 'each mapping without an effect gives one error'() {
        IdleMappings spied = Spy(constructorArgs: [selection])
        def one = new EqualNames.Mapping(object('person'), Optional.empty())
        def two = new EqualNames.Mapping(object('home'), Optional.empty())
        def error = new NameError(declared, 'idle')
        def target = scope()
        def asked = request(['name'])

        when:
        def idle = spied.idle(target, asked, [one, two], [])

        then:
        1 * spied.without(target, asked, one, []) >> Optional.empty()
        1 * spied.without(target, asked, two, []) >> Optional.of(error)
        1 * spied._
        0 * _

        expect:
        idle == [error]
    }

    def 'a source without an open property has no effect, also with an over that has one'() {
        IdleMappings spied = Spy(constructorArgs: [selection])
        def mapping = new EqualNames.Mapping(object('patch', TOP), Optional.of(object('current', BELOW)))
        def offers = [new EqualNames.Offer(property('name'), [mapping.over.get()])]
        def target = scope()
        def asked = request(['name'])

        when:
        def found = spied.without(target, asked, mapping, offers)

        then:
        1 * spied.supplies(offers, mapping.source) >> false
        1 * spied.noEffect(target, asked, mapping.source) >> 'idle'
        1 * spied._
        0 * _

        expect:
        found.get() == new NameError(declared, 'idle')
    }

    def 'an over that supplies nothing has no effect: #over'() {
        IdleMappings spied = Spy(constructorArgs: [selection])
        def mapping = new EqualNames.Mapping(object('patch', TOP), Optional.of(object('current', BELOW)))
        def target = scope()
        def asked = request(['name'])

        when:
        def found = spied.without(target, asked, mapping, [])

        then:
        1 * spied.supplies([], mapping.source) >> true
        1 * spied.supplies([], mapping.over.get()) >> over
        errors * spied.noOverEffect(target, asked, mapping, []) >> 'idle'
        1 * spied._
        0 * _

        expect:
        found.present == (errors == 1)

        where:
        over  | errors
        false | 1
        true  | 0
    }

    def 'an object supplies if an offer has it'() {
        def person = object('person')

        expect:
        mappings.supplies([new EqualNames.Offer(property('name'), [person])], person)
        !mappings.supplies([new EqualNames.Offer(property('name'), [person])], object('home'))
    }

    def 'a source of a target without an open property says so'() {
        expect:
        mappings.noEffect(scope(), request([]), object('person'))
                == "@MapAll from 'person' has no effect: Human has no property without a declaration"
    }

    def 'a source without an effect #says'() {
        def person = object('person')
        def target = scope()

        when:
        def text = mappings.noEffect(target, request(['id', 'name']), person)

        then:
        1 * selection.cannotRead(target, person, 'id') >> Optional.empty()
        1 * selection.cannotRead(target, person, 'name') >> Optional.ofNullable(hidden)
        0 * _

        expect:
        text == "@MapAll from 'person' has no effect: " + reason

        where:
        says            | hidden        | reason
        'has no name'   | null          | "'person' has no property with the name of an open property of Human"
        'cannot read it' | 'cannot read' | 'it cannot read'
    }

    def 'the error of an over names both objects, and the reason'() {
        IdleMappings spied = Spy(constructorArgs: [selection])
        def mapping = new EqualNames.Mapping(object('patch', TOP), Optional.of(object('current', BELOW)))
        def target = scope()
        def asked = request(['name'])

        when:
        def text = spied.noOverEffect(target, asked, mapping, [])

        then:
        1 * spied.overReason(target, asked, mapping, []) >> 'why'
        1 * spied._
        0 * _

        expect:
        text == "the over 'current' of @MapAll from 'patch' has no effect: why"
    }

    def 'an over with an open property is replaced by others'() {
        def mapping = new EqualNames.Mapping(object('patch', TOP), Optional.of(object('current', BELOW)))
        def target = scope()

        when:
        def reason = mappings.overReason(target, request(['name']), mapping, [])

        then:
        1 * selection.has(ctx, mapping.over.get(), 'name') >> true
        0 * _

        expect:
        reason == "'patch' or a different declaration supplies all that 'current' has for Human"
    }

    def 'an over without an open property says what it cannot read: #hidden'() {
        def mapping = new EqualNames.Mapping(object('patch', TOP), Optional.of(object('current', BELOW)))
        def over = mapping.over.get()
        def target = scope()
        def offers = [new EqualNames.Offer(property('id'), [mapping.source])]

        when:
        def reason = mappings.overReason(target, request(['id', 'name']), mapping, offers)

        then:
        1 * selection.has(ctx, over, 'id') >> false
        1 * selection.has(ctx, over, 'name') >> false
        1 * selection.cannotRead(target, over, 'name') >> Optional.ofNullable(hidden)
        0 * _

        expect:
        reason == expected

        where:
        hidden        | expected
        null          | "'current' has no property with the name of an open property of Human"
        'cannot read' | 'it cannot read'
    }
}
