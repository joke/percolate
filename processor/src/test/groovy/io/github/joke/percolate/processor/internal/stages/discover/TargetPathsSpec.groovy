package io.github.joke.percolate.processor.internal.stages.discover


import io.github.joke.percolate.spi.conversion.Goal
import spock.lang.Specification
import spock.lang.Tag

/** How two target paths relate. */
@Tag('unit')
class TargetPathsSpec extends Specification {

    TargetPaths paths = new TargetPaths()

    def '#whole starts with #start: #starts, and they overlap: #overlap'() {
        expect:
        paths.startsWith(whole, start) == starts
        paths.overlap(whole, start) == overlap

        where:
        whole      | start      | starts | overlap
        ['a', 'b'] | []         | true   | true
        ['a', 'b'] | ['a']      | true   | true
        ['a', 'b'] | ['a', 'b'] | true   | true
        ['a']      | ['a', 'b'] | false  | true
        ['a']      | ['b']      | false  | false
    }

    def 'a path below a parameter, and the argument of a target'() {
        expect:
        paths.below('dto', ['a', 'b']) == ['dto', 'a', 'b']
        paths.argument(['a']) == ['a', Goal.ARGUMENT]
    }

    def 'a target is described as #text'() {
        expect:
        paths.described(target) == text

        where:
        target     | text
        []         | 'the return value'
        ['a', 'b'] | "'a.b'"
    }
}
