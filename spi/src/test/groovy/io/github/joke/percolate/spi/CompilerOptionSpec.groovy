package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

/**
 * A compiler option and the values that it takes.
 */
@Tag('unit')
class CompilerOptionSpec extends Specification {

    def '#kind takes "#value": #accepted'() {
        expect:
        option.accepts(value) == accepted

        where:
        kind      | option                                                  | value   | accepted
        'a text'  | CompilerOption.anyValue('o')                            | 'x'     | true
        'a text'  | CompilerOption.anyValue('o')                            | null    | true
        'a flag'  | CompilerOption.flag('o')                                | 'true'  | true
        'a flag'  | CompilerOption.flag('o')                                | 'FALSE' | true
        'a flag'  | CompilerOption.flag('o')                                | 'yes'   | false
        'a flag'  | CompilerOption.flag('o')                                | ''      | false
        'a flag'  | CompilerOption.flag('o')                                | null    | false
        'a list'  | CompilerOption.oneOf('o', 'a', 'b')                     | 'B'     | true
        'a list'  | CompilerOption.oneOf('o', 'a', 'b')                     | null    | true
        'a list'  | CompilerOption.oneOf('o', 'a', 'b')                     | 'c'     | false
        'a check' | CompilerOption.checked('o', 'x') { it == 'x' }         | 'x'     | true
        'a check' | CompilerOption.checked('o', 'x') { it == 'x' }         | ''      | true
        'a check' | CompilerOption.checked('o', 'x') { it == 'x' }         | 'y'     | false
    }

    def 'it says its values as a sentence does'() {
        expect:
        option.values == values
        option.name == 'o'

        where:
        option                                            | values
        CompilerOption.anyValue('o')                      | 'each text'
        CompilerOption.flag('o')                          | 'true or false'
        CompilerOption.oneOf('o', 'a', 'b', 'c')          | 'a, b or c'
        CompilerOption.checked('o', 'a zone') { true }   | 'a zone'
    }

    def 'each factory keeps the name and says the values'() {
        def options = [
                CompilerOption.anyValue('a'),
                CompilerOption.flag('b'),
                CompilerOption.oneOf('c', 'x', 'y', 'z'),
                CompilerOption.checked('d', 'a zone') { false },
        ]

        expect:
        options*.name == ['a', 'b', 'c', 'd']
        options*.values == ['each text', 'true or false', 'x, y or z', 'a zone']
        options*.accepts('y') == [true, false, true, false]
    }
}
