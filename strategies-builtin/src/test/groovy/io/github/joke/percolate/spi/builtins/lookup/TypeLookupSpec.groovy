package io.github.joke.percolate.spi.builtins.lookup

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/** A type that an extension finds by its name, and a type with other arguments, as the compiler makes them. */
@Tag('integration')
class TypeLookupSpec extends Specification {

    def 'a type is found by its name, and takes other arguments'() {
        when:
        def compilation = compile('Answer')

        then:
        0 * _

        expect:
        compilation.errors().empty
        compilation.generatedSourceFile('examples.lookup.MImpl').get().getCharContent(false).toString()
                .contains('"java.util.Optional<@Nullable java.lang.String> | java.util.Map 0 | false | '
                        + 'examples.lookup.Outer.Nested<java.lang.Long> | examples.lookup.Outer.Inner | '
                        + 'examples.lookup.Outer<java.lang.String>.Inner<java.lang.Long>"')
    }

    def 'a wrong number of arguments is an error of the extension'() {
        when:
        def compilation = compile('Wrong')

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [
                'map(java.lang.String): the extension io.github.joke.percolate.spi.builtins.lookup.LookupFixtureConversion'
                        + ' failed: java.lang.IllegalArgumentException: java.util.Map does not take the type arguments'
                        + ' [java.lang.String!]',
        ]
    }

    private static Compilation compile(final String target) {
        PercolateCompiler.compile(
                type('Answer', '''public Answer(String text) {}
                    public Outer<String>.Inner<Integer> inner() { return null; }'''),
                type('Wrong', ''),
                type('Outer<T>', '''public class Inner<U> {}
                    public static class Nested<U> {}'''),
                PercolateCompiler.source(
                        'examples.lookup.M',
                        'package examples.lookup;',
                        '@org.jspecify.annotations.NullMarked',
                        '@io.github.joke.percolate.Mapper',
                        'public interface M {',
                        "    ${target} map(String value);",
                        '}'))
    }

    private static JavaFileObject type(final String name, final String body) {
        PercolateCompiler.source(
                "examples.lookup.${name - ~/<.*/}",
                'package examples.lookup;',
                '@org.jspecify.annotations.NullMarked',
                "public class ${name} {",
                body,
                '}')
    }
}
