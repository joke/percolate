package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A missing conversion names a method of the mapper that would give it and that the generated class cannot call.
 */
@Tag('integration')
class UnusableMethodSpec extends Specification {

    def 'a #kind method is named with the reason'() {
        def compilation = PercolateCompiler.compile(PercolateCompiler.source(
                'examples.M',
                'package examples;',
                '@io.github.joke.percolate.Mapper',
                'public abstract class M {',
                '    public abstract String map(java.util.Date a);',
                "    ${modifiers} String conv(java.util.Date a) { return \"\" + a; }",
                '}'))

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }.every {
            it.contains("The method 'conv(java.util.Date)' is ${kind}, so percolate does not call it")
        }
        !compilation.errors().empty

        where:
        kind      | modifiers
        'private' | 'private'
        'static'  | 'static'
    }
}
