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

    def 'an operation of a container keeps its statement inside of other code: #member'() {
        when:
        def compilation = compile(['-Xlint:cast', '-Werror'], member)
        def content = errors(compilation).empty
                ? compilation.generatedSourceFile('m.MImpl').get().getCharContent(false).toString()
                : ''

        then:
        0 * _

        expect:
        errors(compilation).empty
        content.contains(expected)

        where:
        member                                                        | expected
        'List<Mono<Chest<String>>> map(List<Flux<String>> source);'    | '(Chest<String>) new ChestImpl<>('
        'List<Crate<String>> map(List<@Nullable String> source);'      | '(Crate<String>) new CrateImpl<>('
        'List<Crate<String>> map(List<Optional<String>> source);'      | '(Crate<String>) new CrateImpl<>('
    }

    def 'a container has its cast only where the place gives no type: #member'() {
        when:
        def compilation = compile(['-Xlint:cast', '-Werror'], member)
        def content = errors(compilation).empty
                ? compilation.generatedSourceFile('m.MImpl').get().getCharContent(false).toString()
                : ''

        then:
        0 * _

        expect:
        errors(compilation).empty
        content.contains(expected)

        where:
        member                                                                     | expected
        'Crate<String> map(@Nullable String source);'                              | 'return new CrateImpl<>('
        'Crate<String> map(Optional<String> source);'                              | 'return new CrateImpl<>('
        'List<Crate<String>> map(List<@Nullable String> source);'                  | '(Crate<String>) new CrateImpl<>('
        'List<Crate<String>> map(List<Optional<String>> source);'                  | '(Crate<String>) new CrateImpl<>('
        'List<Crate<Integer>> map(List<@Nullable String> source);'                 | 'new CrateImpl<>('
        'List<Crate<Integer>> map(List<Optional<String>> source);'                 | 'new CrateImpl<>('
        'List<Crate<@Unmodifiable List<String>>> map(List<@Nullable List<String>> s);' | 'new CrateImpl<>('
        'List<Crate<List<String>>> map(List<@Nullable List<String>> source);'          | 'new CrateImpl<>('
        'Parcel<String> map(@Nullable String source);'                                | 'return new Parcel<>('
        'Parcel<String> map(Optional<String> source);'                                | 'return new Parcel<>('
        'List<Parcel<String>> map(List<@Nullable String> source);'                    | 'new Parcel<>('
        'List<Parcel<String>> map(List<Optional<String>> source);'                    | 'new Parcel<>('
        'List<Parcel<Integer>> map(List<@Nullable String> source);'                   | 'new Parcel<>('
    }

    def 'a container takes a value whose read states no type: #member'() {
        when:
        def compilation = compile(['-Xlint:cast', '-Werror'], member)
        def content = errors(compilation).empty
                ? compilation.generatedSourceFile('m.MImpl').get().getCharContent(false).toString()
                : ''

        then:
        0 * _

        expect:
        errors(compilation).empty
        content.contains(expected)

        where:
        member                                                   | expected
        'Mono<String> map(Tin<String> source);'                  | '.justOrEmpty((Optional<String>) Tins.optional('
        'List<Mono<String>> map(List<Tin<String>> source);'      | '.justOrEmpty((Optional<String>) Tins.optional('
        'List<Mono<String>> map(List<Tin<Integer>> source);'     | '.justOrEmpty((Optional<String>) Tins.optional('
        'Parcel<String> map(Tin<String> source);'                | 'new Parcel<>((String) Tins.read('
        'List<Parcel<String>> map(List<Tin<String>> source);'    | 'new Parcel<>((String) Tins.read('
        'List<Parcel<String>> map(List<Tin<Integer>> source);'   | 'new Parcel<>((String) Tins.read('
        'Mono<String> map(Tin<Optional<String>> source);'        | '(Optional<Optional<String>>) Tins.optional('
    }

    def 'a pinned method for a content of an equal type gives no cast without a need: #member'() {
        when:
        def compilation = compile(
                ['-Xlint:cast', '-Werror', '-Apercolate.locals.var=true'],
                member + ' default String upper(String s) { return s; }')

        then:
        0 * _

        expect:
        errors(compilation).empty

        where:
        member << [
                '@io.github.joke.percolate.Map(target = "value", source = "source.name", using = "upper") ' +
                        'CrateBean map(Named source);',
                '@io.github.joke.percolate.Map(target = "value", source = "source.name", using = "upper") ' +
                        'TinBean map(Named source);',
                '@io.github.joke.percolate.Map(target = "value", source = "source.name", using = "upper") ' +
                        'DeepBean map(Named source);',
                '@io.github.joke.percolate.Map(target = "value", source = "source.maybe", using = "upper") ' +
                        'DeepBean map(Named source);',
                '@io.github.joke.percolate.Map(target = "value", source = "source.name", using = "upper") ' +
                        'Optional<CrateBean> map(Optional<Named> source);',
                '@io.github.joke.percolate.Map(target = "value", source = "source.name", using = "upper") ' +
                        'Optional<TinBean> map(Optional<Named> source);',
                '@io.github.joke.percolate.Map(target = "a", source = "source.name", using = "upper") ' +
                        '@io.github.joke.percolate.Map(target = "b", source = "source.name", using = "upper") ' +
                        'TwoBean map(Named source);',
        ]
    }

    def 'a default and a read of a third party compile where their place gives no type: #member'() {
        when:
        def compilation = compile(['-Xlint:cast', '-Werror'], member)

        then:
        0 * _

        expect:
        errors(compilation).empty

        where:
        member << [
                '@io.github.joke.percolate.Map(target = "value", source = "source.value", defaultValue = "x") ' +
                        'TinBean map(Source source);',
        ]
    }

    def 'a presence type whose value cannot be read gives no mapping to a @Nullable target'() {
        when:
        def compilation = compile([], '@Nullable String map(Mono<String> source);')

        then:
        0 * _

        expect:
        errors(compilation).size() == 1
        !errors(compilation).first().contains('failed')
    }

    def 'no cast stands where the expression has its type already'() {
        when:
        def compilation = compile(
                ['-Xlint:cast', '-Werror'],
                'List<Optional<List<String>>> lists(List<String> source);',
                'List<Optional<@Unmodifiable List<String>>> fixedLists(List<String> source);',
                'List<Optional<List<String>>> copies(List<List<String>> source);',
                'List<Optional<Set<String>>> sets(List<String> source);',
                'List<Optional<@Unmodifiable Set<String>>> fixedSets(List<String> source);',
                'List<Optional<@Unmodifiable Map<String, String>>> fixedMaps(List<Map<String, String>> source);',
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
                        'import org.jspecify.annotations.Nullable;',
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
                        'm.Chest',
                        'package m;',
                        'public interface Chest<T> {',
                        'java.util.stream.Stream<T> stream();',
                        '}'),
                PercolateCompiler.source(
                        'm.ChestImpl',
                        'package m;',
                        'public final class ChestImpl<T> implements Chest<T> {',
                        'public ChestImpl(java.util.stream.Stream<T> values) {}',
                        'public java.util.stream.Stream<T> stream() { return null; }',
                        '}'),
                PercolateCompiler.source(
                        'm.Crate',
                        'package m;',
                        'public interface Crate<T> {',
                        'default <R> Crate<R> map(java.util.function.Function<T, R> mapper) { return null; }',
                        '}'),
                PercolateCompiler.source(
                        'm.Parcel',
                        'package m;',
                        'public final class Parcel<T> {',
                        'public Parcel(T value) {}',
                        'public <R> Parcel<R> map(java.util.function.Function<T, R> mapper) { return null; }',
                        '}'),
                PercolateCompiler.source(
                        'm.Tin',
                        'package m;',
                        'public interface Tin<T> {',
                        'default <R> Tin<R> map(java.util.function.Function<T, R> mapper) { return null; }',
                        '}'),
                PercolateCompiler.source(
                        'm.Tins',
                        'package m;',
                        'public final class Tins {',
                        'public static <R> R read(Tin<?> tin) { return null; }',
                        'public static <R> R optional(Tin<?> tin) { return null; }',
                        '}'),
                PercolateCompiler.source(
                        'm.TinImpl',
                        'package m;',
                        'public final class TinImpl<T> implements Tin<T> {',
                        'public TinImpl(T value) {}',
                        '}'),
                PercolateCompiler.source(
                        'm.TinBean',
                        'package m;',
                        'public final class TinBean {',
                        'public TinBean(Tin<String> value) {}',
                        '}'),
                PercolateCompiler.source(
                        'm.Source',
                        'package m;',
                        'public final class Source {',
                        'public @org.jspecify.annotations.Nullable Tin<String> getValue() { return null; }',
                        '}'),
                PercolateCompiler.source(
                        'm.Named',
                        'package m;',
                        'public final class Named {',
                        'public @org.jspecify.annotations.Nullable String getName() { return null; }',
                        'public java.util.Optional<@org.jspecify.annotations.Nullable String> getMaybe() { return null; }',
                        '}'),
                PercolateCompiler.source(
                        'm.CrateBean',
                        'package m;',
                        'public final class CrateBean {',
                        'public CrateBean(Crate<String> value) {}',
                        '}'),
                PercolateCompiler.source(
                        'm.TwoBean',
                        'package m;',
                        'public final class TwoBean {',
                        'public TwoBean(Crate<String> a, Crate<String> b) {}',
                        '}'),
                PercolateCompiler.source(
                        'm.DeepBean',
                        'package m;',
                        'public final class DeepBean {',
                        'public DeepBean(java.util.Optional<Crate<String>> value) {}',
                        '}'),
                PercolateCompiler.source(
                        'm.CrateImpl',
                        'package m;',
                        'public final class CrateImpl<T> implements Crate<T> {',
                        'public CrateImpl(T value) {}',
                        '}'))
    }
}
