package io.github.joke.percolate.matrix

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * Generated code that needs a free name or a cast, with built-in containers and with a container of a third party.
 */
@Tag('integration')
class GeneratedCodeSpec extends Specification {

    def 'a mapping with a lambda takes a name that no parameter has'() {
        when:
        def compilation = compile([], 'Mono<Set<String>> map(Flux<Integer> collected);')

        then:
        0 * _

        expect:
        errors(compilation).empty
    }

    def 'a container with a diamond gets its type in a nested mapping'() {
        when:
        def compilation = compile([], 'Mono<Optional<Crate<String>>> map(Mono<String> value);')

        then:
        0 * _

        expect:
        errors(compilation).empty
    }

    def 'no cast stands where the expression has its type already'() {
        when:
        def compilation = compile(
                ['-Xlint:cast', '-Werror'],
                'List<Optional<List<String>>> lists(List<String> source);',
                'List<Optional<@Unmodifiable List<String>>> fixedLists(List<String> source);',
                'List<Optional<List<String>>> copies(List<List<String>> source);',
                'List<Optional<Set<String>>> sets(List<String> source);',
                'List<Optional<Map<String, String>>> maps(List<Map<String, String>> source);',
                'List<Optional<Crate<String>>> crates(List<String> source);')

        then:
        0 * _

        expect:
        errors(compilation).empty
    }

    private static List<String> errors(final Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }
    }

    private static Compilation compile(final List<String> options, final String... members) {
        PercolateCompiler.compileWith(
                options,
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        'import java.util.*;',
                        'import reactor.core.publisher.Flux;',
                        'import reactor.core.publisher.Mono;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface M {',
                        *members,
                        '}'),
                PercolateCompiler.source(
                        'm.Unmodifiable',
                        'package m;',
                        '@java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)',
                        'public @interface Unmodifiable {}'),
                PercolateCompiler.source(
                        'm.Crate',
                        'package m;',
                        'public interface Crate<T> {',
                        'default <R> Crate<R> map(java.util.function.Function<T, R> mapper) { return null; }',
                        '}'),
                PercolateCompiler.source(
                        'm.CrateImpl',
                        'package m;',
                        'public final class CrateImpl<T> implements Crate<T> {',
                        'public CrateImpl(T value) {}',
                        'public static <T> Crate<T> ofNullable(T value) { return null; }',
                        '}'))
    }
}
