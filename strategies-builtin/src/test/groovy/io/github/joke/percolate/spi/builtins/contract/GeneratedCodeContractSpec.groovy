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

    def 'a body that is asked two times leaves no helper method without a call'() {
        def sifted = type('Sifted', '''
                public static Sifted of(java.util.stream.Stream<String> texts) { return new Sifted(); }''')
        def probe = type('Probe', '''
                public static Probe of(java.util.stream.Stream<?> sifted) { return new Probe(); }''')

        when:
        def compilation = compile('Probe map(java.util.List<java.util.List<Integer>> values);', sifted, probe)

        then:
        0 * _

        expect:
        errors(compilation).empty
        (generated(compilation) =~ /private Sifted toSifted/).count == 1
    }

    def 'a body that is asked apart and then used as a lambda calls its helper method'() {
        def sifted = type('Sifted', '''
                public static Sifted of(java.util.stream.Stream<String> texts) { return new Sifted(); }''')
        def trial = type('Trial', '''
                public static Trial of(java.util.stream.Stream<?> sifted) { return new Trial(); }''')

        when:
        def compilation = compile('Trial map(java.util.List<java.util.List<Integer>> values);', sifted, trial)

        then:
        0 * _

        expect:
        errors(compilation).empty
        (generated(compilation) =~ /private Sifted toSifted/).count == 1
        (generated(compilation) =~ /[ .]toSifted\w*\(\w+\)/).count == 1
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
        'Pick' | 'TypoFixtureStrategy'     | "java.lang.IllegalStateException: the step 'typo' has no single value. Its premises with a value: first, last"
        'Lone' | 'TypoFixtureStrategy'     | "java.lang.IllegalStateException: the step 'typo' has no single body. Its premises with a body: none"
    }

    def 'statements for the return value are the body of the method'() {
        when:
        def compilation = compile('Stamp map(String text);', stamp())
        def content = generated(compilation)

        then:
        0 * _

        expect:
        content.contains('String source = text;')
        content.contains('return new Stamp(source);')
        !content.contains('toStamp')
    }

    def 'statements where an expression is necessary are a helper method with names of its own'() {
        def envelope = type('Envelope', 'public Envelope(Stamp stamp) {}')

        when:
        def compilation = compile(
                '@Map(target = "stamp", source = "text") Envelope map(String text);', stamp(), envelope)
        def content = generated(compilation)

        then:
        0 * _

        expect:
        content.contains('new Envelope(toStamp(text))')
        content.contains('String source_ = source;')
    }

    def 'two methods share one helper method'() {
        def envelope = type('Envelope', 'public Envelope(Stamp stamp) {}')

        when:
        def compilation = compile(
                '''@Map(target = "stamp", source = "text") Envelope map(String text);
                   @Map(target = "stamp", source = "other") Envelope again(String other);''', stamp(), envelope)
        def content = generated(compilation)

        then:
        0 * _

        expect:
        content.count('Stamp toStamp') == 1
        content.count('new Envelope(toStamp(') == 2
    }

    def 'statements for each element are the block of the lambda'() {
        when:
        def compilation = compile('java.util.List<Stamp> map(java.util.List<String> texts);', stamp())
        def content = generated(compilation)

        then:
        0 * _

        expect:
        content =~ /texts\.stream\(\)\.map\(string -> \{/
        content.contains('return new Stamp(')
        !content.contains('toStamp')
    }

    def 'elements of a list that feeds a set of #element'() {
        when:
        def compilation = compile("java.util.Set<$element> map(java.util.List<Integer> values);")
        def content = generated(compilation)

        then:
        0 * _

        expect:
        content.contains('.map(') == mapped

        where:
        element   | mapped
        'Integer' | false
        'Number'  | true
    }

    def 'the entry of a map inside of a map has a name of its own'() {
        when:
        def compilation = compile(
                '''java.util.Map<Long, java.util.Map<Long, Long>> map(
                        java.util.Map<Integer, java.util.Map<Integer, Integer>> values);''')
        def content = generated(compilation)

        then:
        0 * _

        expect:
        content.contains('entry.getValue()')
        content.contains('entry_.getValue()')
    }

    def 'the code of an operation of a container gets the source version #release'() {
        def versioned = JavaFileObjects.forSourceString('examples.contract.Versioned', '''
                package examples.contract;
                public interface Versioned<T> {
                    <R> Versioned<R> map(java.util.function.Function<T, R> mapper);
                    static <T> Versioned<T> of(String version, T value) { return null; }
                }''')

        when:
        def compilation = PercolateCompiler.compileWith(
                ['--release', release], versioned, mapper('Versioned<String> map(String value);'))
        def content = generated(compilation)

        then:
        0 * _

        expect:
        content.contains("Versioned.of(\"RELEASE_$release\", value)")

        where:
        release << ['11', '17']
    }

    def 'a container that does not state that its type is found from the place does not compile when nested'() {
        def bare = JavaFileObjects.forSourceString('examples.contract.Bare', '''
                package examples.contract;
                public interface Bare<T> {
                    <R> Bare<R> map(java.util.function.Function<T, R> mapper);
                }''')
        def impl = JavaFileObjects.forSourceString('examples.contract.BareImpl', '''
                package examples.contract;
                public final class BareImpl<T> implements Bare<T> {
                    public BareImpl(T value) {}
                    public <R> Bare<R> map(java.util.function.Function<T, R> mapper) { return null; }
                }''')

        when:
        def compilation = compile('java.util.List<java.util.Optional<Bare<String>>> map(java.util.List<String> names);', bare, impl)

        then:
        0 * _

        expect:
        compilation.errors()*.getMessage(Locale.ROOT).any { it.startsWith('incompatible types: invalid method reference') }
    }

    private static JavaFileObject stamp() {
        type('Stamp', 'public Stamp(String text) {}')
    }

    private static String generated(final Compilation compilation) {
        assert errors(compilation).empty
        compilation.generatedSourceFile('examples.contract.MImpl').get().getCharContent(false).toString()
    }

    private static JavaFileObject mapper(final String members) {
        JavaFileObjects.forSourceString('examples.contract.M', """
                package examples.contract;
                import io.github.joke.percolate.*;
                @Mapper
                public interface M {
                    $members
                }
                """)
    }

    private static Compilation compile(final String members, final JavaFileObject... types) {
        PercolateCompiler.compile(*types, mapper(members))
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
