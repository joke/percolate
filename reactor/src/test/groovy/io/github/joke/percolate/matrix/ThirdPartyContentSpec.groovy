package io.github.joke.percolate.matrix

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * The content of a presence type and of a sequence without null elements is never {@code null}, also for the containers
 * of a third party, and also if {@code percolate.nullness.default} is {@code nullable} and the mapper has no mark.
 */
@Tag('integration')
class ThirdPartyContentSpec extends Specification {

    def 'a conversion with a @NonNull result feeds an unmarked #kind'() {
        when:
        def compilation = compile(
                'default @NonNull Integer conv(@NonNull String text) { return 1; }',
                "${kind}<Integer> map(${kind}<String> source);")

        then:
        0 * _

        expect:
        compilation.errors().empty

        where:
        kind << ['Box', 'Bag']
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
        kind  | place
        'Box' | 'the return value'
        'Bag' | 'an element of the return value'
    }

    private static Compilation compile(final String... members) {
        PercolateCompiler.compileWith(
                ['-Apercolate.nullness.default=nullable'],
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        'import org.jspecify.annotations.NonNull;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface M {',
                        *members,
                        '}'),
                PercolateCompiler.source(
                        'm.Box',
                        'package m;',
                        'public final class Box<T> {',
                        'public static <T> Box<T> of(T value) { return new Box<>(); }',
                        'public static <T> Box<T> ofNullable(T value) { return new Box<>(); }',
                        'public T orNull() { return null; }',
                        'public <R> Box<R> map(java.util.function.Function<T, R> mapper) { return new Box<>(); }',
                        '}'),
                PercolateCompiler.source(
                        'm.Bag',
                        'package m;',
                        'public final class Bag<T> {',
                        'public static <T> Bag<T> from(java.util.stream.Stream<T> values) { return new Bag<>(); }',
                        'public java.util.stream.Stream<T> stream() { return java.util.stream.Stream.empty(); }',
                        '}'))
    }
}
