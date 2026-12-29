package io.github.joke.percolate.processor.internal.stages.resolve

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The words about a sequence.
 */
@Tag('unit')
class SequenceTextsSpec extends Specification {

    @Subject
    SequenceTexts texts = new SequenceTexts()

    def 'a path into a sequence names its part, and a fill of a sequence its target'() {
        def list = type('List')

        expect:
        texts.of('the return value', list, 'a') == texts.into(list, 'a')
        texts.of('the return value', list, '') == texts.filled('the return value', list)
        texts.into(list, 'a') == "the target 'a' is a property of one element of " + list.text() +
                ', and a path cannot go into a sequence. Declare this @Map on a method that creates one element'
        texts.filled('the return value', list) == 'the return value is a ' + list.text() +
                ', and @MapAll fills the properties of one object. Declare @MapAll on a method that creates one element'
    }
}
