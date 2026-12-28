package io.github.joke.percolate.reactor

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * Reactor rejects a {@code null} element, and a {@code Flux} never leaves out an element without an error.
 */
@Tag('integration')
class NullableElementSpec extends Specification {

    private static final String CONV = 'default Integer conv(String text) { return 1; }'

    def 'a null conversion result for a Flux of non-null elements is an error that names the conversion'() {
        when:
        Compilation compilation = compile(
                'default @Nullable Integer conv(java.util.Date date) { return null; }',
                'Flux<Integer> map(Flux<java.util.Date> source);')

        then:
        0 * _

        expect:
        compilation.errors().any {
            summary(it.getMessage(null)).startsWith("'conv(…)' cannot produce an element of the return value in map(")
        }
    }

    def 'a #source source that is absent gives an empty Mono, and the conversion is not called'() {
        when:
        Compilation compilation = compile(CONV, "Mono<Integer> map(${source} source);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${expected};")

        where:
        source             | expected
        'Optional<String>' | 'Mono.justOrEmpty(source.map(string -> this.conv(string)))'
        '@Nullable String' | 'Mono.justOrEmpty(source).map(string -> this.conv(string))'
    }

    def 'a source that can be absent is refused for a Flux: #method'() {
        when:
        Compilation compilation = compile(conv, method)

        then:
        0 * _

        expect:
        compilation.errors().any {
            summary(it.getMessage(null)).startsWith('the source of the return value in map(') &&
                    it.getMessage(null).contains('can be null')
        }

        where:
        conv                                                     | method
        CONV                                                     | 'Flux<Integer> map(@Nullable String source);'
        ''                                                       | 'Flux<String> map(@Nullable String source);'
        'default Integer conv(@Nullable String t) { return 1; }' | 'Flux<Integer> map(@Nullable String source);'
    }

    def 'one value of type #source becomes a #target directly'() {
        when:
        Compilation compilation = compile("${target} map(${source} source);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${expected};")

        where:
        source                       | target                   | expected
        'String'                     | 'Mono<String>'           | 'Mono.just(source)'
        'String'                     | 'Flux<String>'           | 'Flux.just(source)'
        '@Nullable String'           | 'Mono<String>'           | 'Mono.justOrEmpty(source)'
        '@Nullable Optional<String>' | 'Mono<Optional<String>>' | 'Mono.justOrEmpty(Optional.ofNullable(source))'
    }

    def 'an empty Optional does not disappear from a Flux: #method'() {
        when:
        Compilation compilation = compile(CONV, method)

        then:
        0 * _

        expect:
        compilation.errors().any {
            summary(it.getMessage(null)).startsWith("the source of ${place} in map(") && it.getMessage(null).contains('can be empty')
        }

        where:
        method                                               | place
        'Flux<String> map(Flux<Optional<String>> source);'   | 'an element of the return value'
        'Flux<Integer> map(Flux<Optional<String>> source);'  | 'an element of the return value'
        'Flux<String> map(Optional<String> source);'         | 'the return value'
    }

    def 'a declared Mono element keeps an empty Optional as an empty Mono'() {
        when:
        Compilation compilation = compile('Flux<Mono<String>> map(Flux<Optional<String>> source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('source.map(optional -> Mono.justOrEmpty(optional))')
    }

    def 'a Flux with nullable elements is an error if null can reach it: #source'() {
        when:
        Compilation compilation = compile(
                'default @Nullable Integer conv(String text) { return null; }',
                "Flux<@Nullable Integer> map(${source} source);")

        then:
        0 * _

        expect:
        compilation.errors().any {
            summary(it.getMessage(null)).startsWith('the elements of the return value in map(')
                    && it.getMessage(null).contains('cannot contain null')
        }

        where:
        source << ['Flux<String>', 'List<String>']
    }

    def 'an element conversion that gives a Mono does not feed a Flux, because the elements are not flattened'() {
        when:
        Compilation compilation = compile(
                'default Mono<Integer> conv(java.util.Date date) { return Mono.just(1); }',
                'Flux<Integer> map(Flux<java.util.Date> source);')

        then:
        0 * _

        expect:
        compilation.errors().any {
            it.getMessage(null).contains(': no conversion from java.util.Date to java.lang.Integer for an element of the return value')
        }
    }

    private static Compilation compile(final String... members) {
        PercolateCompiler.compile(PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import java.util.List;',
                'import java.util.Optional;',
                'import org.jspecify.annotations.Nullable;',
                'import reactor.core.publisher.Flux;',
                'import reactor.core.publisher.Mono;',
                '@org.jspecify.annotations.NullMarked',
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
