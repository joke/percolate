package io.github.joke.percolate.spi.builtins.contract

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * The contract for generated code, as an extension of a third party uses it.
 */
@Tag('integration')
class GeneratedCodeContractSpec extends Specification {

    private static final String EXTENSION = 'io.github.joke.percolate.spi.builtins.contract.'

    def 'a rule with a body can be an expression'() {
        def tally = type('Tally', '''
                public static Tally of(java.util.stream.Stream<String> texts) { return new Tally(); }''')

        when:
        def compilation = compile('Tally map(java.util.List<Integer> values);', tally)

        then:
        0 * _

        expect:
        errors(compilation).empty
        compilation.generatedSourceFile('examples.contract.MImpl').get().getCharContent(false).toString()
                .contains('Tally.of(values.stream().map(')
    }

    def 'a defect of a rule is an error that names the extension and the step: #type'() {
        when:
        def compilation = compile("$type map(String value);", type(type, ''))

        then:
        0 * _

        expect:
        errors(compilation) == [
                "map(java.lang.String): the extension ${EXTENSION}${extension} failed: $failure" as String,
        ]

        where:
        type   | extension                 | failure
        'Twin' | 'TwinNameFixtureStrategy' | "java.lang.IllegalArgumentException: the rule 'twin' has two premises with the name 'value'"
        'Typo' | 'TypoFixtureStrategy'     | "java.lang.IllegalStateException: the step 'typo' has no value with the name 'lasst'. Its premises with a value: first, last"
    }

    def 'a helper method has names of its own'() {
        def stamp = type('Stamp', 'public Stamp(String text) {}')
        def envelope = type('Envelope', 'public Envelope(Stamp stamp) {}')

        when:
        def compilation = compile('@Map(target = "stamp", source = "text") Envelope map(String text);', stamp, envelope)

        then:
        0 * _

        expect:
        errors(compilation).empty
        compilation.generatedSourceFile('examples.contract.MImpl').get().getCharContent(false).toString()
                .contains('String source_ = source;')
    }

    private static Compilation compile(final String mapper, final JavaFileObject... types) {
        PercolateCompiler.compile(*types, JavaFileObjects.forSourceString('examples.contract.M', """
                package examples.contract;
                import io.github.joke.percolate.*;
                @Mapper
                public interface M {
                    $mapper
                }
                """))
    }

    private static JavaFileObject type(final String name, final String body) {
        JavaFileObjects.forSourceString("examples.contract.$name", """
                package examples.contract;
                public final class $name { $body }
                """)
    }

    private static List<String> errors(final Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }
    }
}
