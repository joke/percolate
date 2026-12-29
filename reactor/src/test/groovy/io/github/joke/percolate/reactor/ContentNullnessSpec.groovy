package io.github.joke.percolate.reactor

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * The content of a {@code Flux} and of a {@code Mono} is never {@code null}, also if {@code percolate.nullness.default}
 * is {@code nullable} and the mapper has no mark. A conversion method without a mark can still return {@code null}.
 */
@Tag('integration')
class ContentNullnessSpec extends Specification {

    def 'a conversion with a @NonNull result feeds an unmarked #kind'() {
        when:
        def compilation = compile(
                'default @NonNull Integer conv(@NonNull String text) { return 1; }',
                "${kind}<Integer> map(${kind}<String> source);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(
                "return Optional.ofNullable(source).map(${name} -> ${name}.map(string -> this.conv(string))).orElse(null);")

        where:
        kind   | name
        'Mono' | 'mono'
        'Flux' | 'flux'
    }

    def 'a conversion whose result has no mark cannot feed an unmarked #kind'() {
        when:
        def compilation = compile(
                'default Integer conv(java.util.Date date) { return 1; }',
                "${kind}<Integer> map(${kind}<java.util.Date> source);")

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any { it.startsWith("'conv(…)' cannot produce ${place}") }

        where:
        kind   | place
        'Mono' | 'the return value'
        'Flux' | 'an element of the return value'
    }

    private static Compilation compile(final String... members) {
        PercolateCompiler.compileWith(['-Apercolate.nullness.default=nullable'], PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import org.jspecify.annotations.NonNull;',
                'import reactor.core.publisher.Flux;',
                'import reactor.core.publisher.Mono;',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}'))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
