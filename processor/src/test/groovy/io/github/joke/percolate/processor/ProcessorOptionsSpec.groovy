package io.github.joke.percolate.processor

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class ProcessorOptionsSpec extends Specification {

    def 'options built from the same values are equal and hash alike'() {
        when:
        def first = options(false)
        def second = options(false)

        then:
        0 * _

        expect:
        first == second
        first.hashCode() == second.hashCode()
    }

    def 'options differing in one value are not equal'() {
        when:
        def docTagged = options(true)

        then:
        0 * _

        expect:
        options(false) != docTagged
    }

    def 'toString names the option values it carries'() {
        when:
        def text = options(true).toString()

        then:
        0 * _

        expect:
        text.contains('docTags=true')
    }

    private static ProcessorOptions options(final boolean docTags) {
        ProcessorOptions.builder()
                .debugGraphs(false)
                .customNullableAnnotations([] as Set)
                .customNonNullAnnotations([] as Set)
                .nullnessDefault(io.github.joke.percolate.spi.Nullability.NON_NULL)
                .localsFinal(false)
                .localsVar(false)
                .parametersFinal(false)
                .methodsFinal(false)
                .classesFinal(false)
                .docTags(docTags)
                .raw([:])
                .build()
    }
}
