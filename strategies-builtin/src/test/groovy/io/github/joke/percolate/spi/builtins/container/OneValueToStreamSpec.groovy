package io.github.joke.percolate.spi.builtins.container

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/** One value becomes a Stream as in handwritten code, and never through a List, a Set or an Optional of one element. */
@Tag('integration')
class OneValueToStreamSpec extends Specification {

    def 'a value of type #source becomes a stream with #expected'() {
        when:
        Compilation compilation = compile("Stream<String> map(${source} source);",
                'default String conv(UUID id) { return id.toString(); }',
                'default @Nullable String maybe(Long number) { return null; }')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${expected};")

        where:
        source             | expected
        'String'           | 'Stream.of(source)'
        'UUID'             | 'Stream.of(this.conv(source))'
    }

    // An empty stream does not stand for an absent value.
    def 'a value of type #source for a stream is refused'() {
        when:
        Compilation compilation = compile("Stream<String> map(${source} source);",
                'default String conv(UUID id) { return id.toString(); }',
                'default @Nullable String maybe(Long number) { return null; }')

        then:
        0 * _

        expect:
        compilation.errors().any { it.getMessage(null).contains('can be null, but the target is not @Nullable') }

        where:
        source << ['@Nullable String', '@Nullable UUID', '@Nullable Long']
    }

    def 'a nullable conversion result of #method gives no empty stream, so no element can disappear'() {
        when:
        Compilation compilation = compile(method, 'default @Nullable String maybe(java.util.Date date) { return null; }')

        then:
        0 * _

        expect:
        !compilation.errors().empty

        where:
        method << [
                'Stream<String> map(java.util.Date source);',
                'List<String> map(java.util.Date source);',
                'Stream<String> map(Stream<java.util.Date> source);',
                'List<String> map(List<java.util.Date> source);',
        ]
    }

    def 'each element of an array becomes an array of one element'() {
        when:
        Compilation compilation = compile('Stream<String[]> map(String[] source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return Arrays.stream(source).map(string -> new String[] {string});')
    }

    private static Compilation compile(final String... members) {
        def lines = [
                'package examples;',
                'import java.util.List;',
                'import java.util.UUID;',
                'import java.util.stream.Stream;',
                'import org.jspecify.annotations.Nullable;',
                'import io.github.joke.percolate.Map;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}']
        PercolateCompiler.compile(PercolateCompiler.source('examples.M', lines as String[]))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString().replaceAll(/\n\s*/, '')
    }
}
