package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.processor.internal.graph.MethodInputs
import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.spi.Read
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** Each segment of a declared source path must exist. */
@Tag('unit')
class SourcePathCheckSpec extends Specification {

    ResolveCtx ctx = Mock()
    SourceReads reads = Mock()
    Suggestions suggestions = Mock()
    HiddenMembers hidden = Mock()
    SourcePathCheck check = new SourcePathCheck(reads, suggestions, hidden)

    def people = inputs(input('person', type('Person')), input('pet', type('Pet')))

    static SourceReads.Found found(final String result) {
        new SourceReads.Found(null, Read.withoutMember('x', 1, null, type(result)))
    }

    def 'a binding without a source has no error'() {
        expect:
        check.check(new Bind(['a'], [], Subjects.none()), people, ctx).empty
    }

    def 'the error of a path stands at its binding'() {
        when:
        def error = check.check(new Bind(['a'], ['', 'b'], Subjects.none()), people, ctx)

        then:
        0 * _

        expect:
        error.get().subject == Subjects.none()
        error.get().message == "the source '.b' is not a path. A path is names with a dot between them"
    }

    def 'a path whose segments all exist has no error'() {
        when:
        def text = check.text(['person', 'address', 'city'], people, ctx)

        then:
        1 * reads.isSequence(type('Person'), ctx) >> false
        1 * reads.reads(type('Person'), 'address', ctx) >> Stream.of(found('Address'), found('Address'))
        1 * reads.isSequence(type('Address'), ctx) >> false
        1 * reads.reads(type('Address'), 'city', ctx) >> Stream.of(found('String'))
        0 * _

        expect:
        text.empty
    }

    def 'a path cannot go into a sequence'() {
        when:
        def text = check.walk(['person', 'pets', 'name'], [type('List')], 2, ctx)

        then:
        1 * reads.isSequence(type('List'), ctx) >> true
        0 * _

        expect:
        text.get() == ("the source 'person.pets.name' continues after 'person.pets', which is a " + type('List').text()
                + ". A path cannot go into a sequence. Read 'person.pets', and add a method that converts one element")
    }

    def 'an unknown segment names the type, its properties and a similar one'() {
        def parent = type('Person')

        when:
        def text = check.walk(['person', 'nmae'], [parent], 1, ctx)

        then:
        1 * reads.isSequence(parent, ctx) >> false
        1 * reads.reads(parent, 'nmae', ctx) >> Stream.empty()
        1 * hidden.reason(ctx) { it != null } >> Optional.empty()
        1 * reads.properties(parent, ctx) >> ['name']
        1 * ctx.simpleName(parent) >> 'Person'
        1 * suggestions.properties('Person', ['name']) >> 'Person has name.'
        1 * suggestions.proposal('person.', 'nmae', ['name']) >> ' Did you mean?'
        0 * _

        expect:
        text.get() == "the source 'person.nmae' does not exist. Person has name. Did you mean?"
    }

    def 'a first segment that is a property of a parameter proposes the whole path'() {
        when:
        def text = check.text(['name'], people, ctx)

        then:
        1 * reads.reads(type('Person'), 'name', ctx) >> Stream.empty()
        1 * reads.reads(type('Pet'), 'name', ctx) >> Stream.of(found('String'))
        0 * _

        expect:
        text.get() == ("the source 'name' does not exist. A source starts with a parameter: person, pet."
                + " Did you mean 'pet.name'?")
    }

    def 'a first segment that no parameter has is compared with the parameter names'() {
        when:
        def text = check.unknownRoot(['persn', 'age'], people, ctx)

        then:
        1 * reads.reads(type('Person'), 'persn', ctx) >> Stream.empty()
        1 * reads.reads(type('Pet'), 'persn', ctx) >> Stream.empty()
        1 * suggestions.similar('persn', ['person', 'pet']) >> Optional.of('person')
        0 * _

        expect:
        text == ("the source 'persn.age' does not exist. A source starts with a parameter: person, pet. Did you mean"
                + " 'person.age'?")
    }

    def 'a method without parameters says so'() {
        when:
        def text = check.unknownRoot(['a'], inputs(), ctx)

        then:
        1 * suggestions.similar('a', []) >> Optional.empty()
        0 * _

        expect:
        text == "the source 'a' does not exist. A source starts with a parameter, and the method has none."
    }

    def 'a segment that only an unusable member answers to says why it cannot be read'() {
        def parent = type('Person')

        when:
        def text = check.unknown(['person', 'name'], parent, 1, ctx)

        then:
        1 * hidden.reason(ctx) { it != null } >> Optional.of('getName() is not accessible')
        0 * _

        expect:
        text == "the source 'person.name' cannot be read: getName() is not accessible"
    }

    def 'the reason for a hidden segment is asked for one type and segment'() {
        when:
        def reason = check.hiddenReason(type('Person'), 'name', ctx)

        then:
        1 * hidden.reason(ctx) { it != null } >> Optional.of('it is private')
        0 * _

        expect:
        reason == Optional.of('it is private')
    }

    def 'the question for a hidden segment is whether a read finds it'() {
        def parent = type('Person')
        ResolveCtx revealed = Mock()
        def questions = []

        when:
        check.unknown(['person', 'name'], parent, 1, ctx)
        def answer = questions.first().test(revealed)

        then:
        1 * hidden.reason(ctx) { questions.add(it) } >> Optional.of('hidden')
        1 * reads.reads(parent, 'name', revealed) >> Stream.of(found('String'))
        0 * _

        expect:
        answer
    }

    def 'no read of the segment answers the question for a hidden segment with no'() {
        def parent = type('Person')
        ResolveCtx revealed = Mock()
        def questions = []

        when:
        check.hiddenReason(parent, 'name', ctx)
        def answer = questions.first().test(revealed)

        then:
        1 * hidden.reason(ctx) { questions.add(it) } >> Optional.empty()
        1 * reads.reads(parent, 'name', revealed) >> Stream.empty()
        0 * _

        expect:
        !answer
    }

    def 'the types at the end of a path are those of each read on the way'() {
        when:
        def types = check.types(['person', 'name'], people, ctx)

        then:
        1 * reads.reads(type('Person'), 'name', ctx) >> Stream.of(found('String'), found('String'), found('Text'))
        0 * _

        expect:
        types == [type('String'), type('Text')]
    }

    def 'a path without a parameter has no type'() {
        expect:
        check.types(['nobody'], people, ctx) == []
        check.types([], people, ctx) == []
    }

    def 'an unknown first segment of a method without names says so'() {
        def unnamed = new MethodInputs([input('arg0', type('Person')).withUnnamed(Optional.of('no names'))])

        when:
        def text = check.text(['person', 'name'], unnamed, ctx)

        then:
        0 * _

        expect:
        text == Optional.of('no names')
    }
}
