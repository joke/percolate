package io.github.joke.percolate.reactor

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A {@code Flux} and a {@code Mono} have the rules of each other container for a {@code null} element, and their own
 * content is never {@code null}.
 */
@Tag('integration')
class ElementNullnessSpec extends Specification {

    private static final String CONV = 'default Integer conv(String s) { return 1; }'
    private static final String SAFE = 'default Integer conv(@Nullable String s) { return 1; }'

    def 'a #source for a #target generates #code'() {
        when:
        def compilation = compile('@NullMarked', [], member, "${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${code};")

        where:
        source                         | target                          | member | code
        'Flux<List<@Nullable String>>' | 'Flux<List<@Nullable Integer>>' | CONV   | 's.map(list -> list.stream().map(string -> Optional.ofNullable(string).map(string_ -> this.conv(string_)).orElse(null)).<List<Integer>>collect(ArrayList::new, List::add, List::addAll))'
        'List<@Nullable String>'       | 'Flux<Integer>'                 | SAFE   | 'Flux.fromIterable(s).map(string -> this.conv(string))'
        'List<String>'                 | 'Flux<String>'                  | ''     | 'Flux.fromIterable(s)'
        'Mono<@Nullable Mono<String>>' | 'Mono<String>'                  | ''     | 's.flatMap(mono -> mono)'
    }

    def 'a #source for a #target is an error, because an element would disappear or be null'() {
        when:
        def compilation = compile('@NullMarked', [], member, "${target} map(${source} s);")

        then:
        0 * _

        expect:
        !compilation.errors().empty

        where:
        source                         | target          | member
        'List<@Nullable String>'       | 'Flux<String>'  | ''
        'List<@Nullable String>'       | 'Flux<Integer>' | CONV
        'Flux<@Nullable Flux<String>>' | 'Flux<String>'  | ''
        'Flux<@Nullable Mono<String>>' | 'Flux<String>'  | ''
    }

    def 'a list without a mark feeds a Flux only if its elements are never null: #options'() {
        when:
        def compilation = compile('', options, '', 'Flux<String> map(List<String> s);')

        then:
        0 * _

        expect:
        compilation.errors().empty == compiles

        where:
        options                                    | compiles
        []                                         | true
        ['-Apercolate.nullness.default=nullable'] | false
    }

    def 'an element of a subtype feeds its supertype: a #source for a #target generates #code'() {
        when:
        def compilation = compile('@NullMarked', [], '', "${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${code};")

        where:
        source                | target               | code
        'Flux<Integer>'       | 'Flux<Number>'       | 's.map(integer -> (Number) integer)'
        'Mono<Integer>'       | 'Mono<Number>'       | 's.map(integer -> (Number) integer)'
        'List<Integer>'       | 'Flux<Number>'       | 'Flux.fromIterable(s).map(integer -> (Number) integer)'
        'Flux<List<Integer>>' | 'Flux<List<Number>>' | 's.map(list -> list.stream().map(integer -> (Number) integer).<List<Number>>collect(ArrayList::new, List::add, List::addAll))'
        'Integer'             | 'Mono<Number>'       | 'Mono.just(s)'
    }

    private static Compilation compile(final String mark, final List<String> options, final String... members) {
        PercolateCompiler.compileWith(options, PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import java.util.List;',
                'import org.jspecify.annotations.NullMarked;',
                'import org.jspecify.annotations.Nullable;',
                'import reactor.core.publisher.Flux;',
                'import reactor.core.publisher.Mono;',
                mark,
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
