package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The inputs of a method, and how a goal finds one.
 */
@Tag('unit')
class MethodInputsSpec extends Specification {

    Input person = input('person', type('Person'))
    Input locale = new Input('locale', 'lang', type('Locale'), true)
    MethodInputs subject = inputs(person, locale)

    def 'the implicit input is the only one that no name connects'() {
        expect:
        subject.implicit() == Optional.of(person)
        inputs(locale).implicit().empty
        inputs(person, input('other', type('Person'))).implicit().empty
    }

    def 'only the ambient inputs remain for a goal below'() {
        expect:
        subject.ambient() == inputs(locale)
    }

    def 'an ambient input is found by its published name, not by its parameter'() {
        expect:
        subject.named('lang') == Optional.of(locale)
        subject.named('locale').empty
        subject.named('person').empty
    }

    def 'a source path finds an input by its published name'() {
        expect:
        subject.published('person') == Optional.of(person)
        subject.published('lang') == Optional.of(locale)
        subject.published('locale').empty
    }

    def 'a retyped input keeps the others'() {
        expect:
        subject.retyped(person, type('Other')) == inputs(input('person', type('Other')), locale)
    }

    def 'the parameter names keep their order'() {
        expect:
        subject.parameterNames() == ['person', 'locale']
    }
}
