package io.github.joke.percolate.processor.internal.stages.resolve

import spock.lang.Specification
import spock.lang.Tag

import java.util.function.Function

/** Which name of a target a name stands for. */
@Tag('unit')
class TargetNamesSpec extends Specification {

    TargetNames names = new TargetNames()

    def '#name among #candidates stands for #expected'() {
        expect:
        names.match(name, candidates, Function.identity()) == expected

        where:
        name   | candidates        | expected
        'name' | ['name']          | Optional.of('name')
        'Name' | ['name']          | Optional.of('name')
        'URL'  | ['uRL']           | Optional.of('uRL')
        'name' | ['Name']          | Optional.of('Name')
        'name' | ['naMe']          | Optional.empty()
        'name' | ['Name', 'name']  | Optional.of('name')
        'Name' | ['name', 'Name']  | Optional.of('Name')
        'nam'  | ['name']          | Optional.empty()
        ''     | ['name']          | Optional.empty()
    }

    def 'the first letter of a name is made a capital one'() {
        expect:
        names.capitalized('') == ''
        names.capitalized('ab') == 'Ab'
    }
}
