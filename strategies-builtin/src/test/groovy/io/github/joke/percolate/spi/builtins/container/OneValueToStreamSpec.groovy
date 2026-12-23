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
        '@Nullable String' | 'Stream.ofNullable(source)'
        'UUID'             | 'Stream.of(this.conv(source))'
        '@Nullable UUID'   | 'Stream.ofNullable(Optional.ofNullable(source).map(uUID -> this.conv(uUID)).orElse(null))'
        '@Nullable Long'   | 'Stream.ofNullable(Optional.ofNullable(source).map(long_ -> this.maybe(long_)).orElse(null))'
    }

    def 'a nullable conversion result of #method gives no empty stream, so no element can disappear'() {
        when:
        Compilation compilation = compile(method, 'default @Nullable String maybe(Long number) { return null; }')

        then:
        0 * _

        expect:
        !compilation.errors().empty

        where:
        method << [
                'Stream<String> map(Long source);',
                'List<String> map(Long source);',
                'Stream<String> map(Stream<Long> source);',
                'List<String> map(List<Long> source);',
        ]
    }

    def 'an array becomes one element of the stream'() {
        when:
        Compilation compilation = compile('Stream<String[]> map(String[] source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return Stream.ofNullable(source);')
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
