package io.github.joke.percolate.reactor

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/** A reactive mapper method never calls itself, or another one, on a publisher rebuilt from its own elements. */
@Tag('integration')
class ReactorSelfCallSpec extends Specification {

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'import org.jspecify.annotations.NullMarked;',
            '@NullMarked',
            'public final class Types {',
            '    public static final class A {}',
            '    public static final class B {}',
            '}')

    def 'a Flux without a conversion of its elements is an error that names the missing conversion'() {
        when:
        def messages = errors('Flux<B> map(Flux<A> source);')

        then:
        0 * _

        expect:
        messages.any { it.contains('examples.Types.B') }
        !messages.any { it.contains('self-call') }
    }

    def 'a Flux and a Mono method do not call each other: each names the conversion that it misses'() {
        when:
        def messages = errors('Flux<B> many(Flux<A> source);', 'Mono<B> single(Mono<A> source);')

        then:
        0 * _

        expect:
        !messages.any { it.contains('call each other') }
        messages.any { it.contains(': no conversion from examples.Types.A to examples.Types.B for an element of the return value') }
        messages.any { it.contains(': no conversion from reactor.core.publisher.Mono<examples.Types.A>') }
    }

    def 'two sequences that cannot be mapped give one error'() {
        when:
        def messages = errors('java.util.List<A> map(Flux<A> source);')

        then:
        0 * _

        expect:
        messages.size() == 1
        messages.first().contains('percolate cannot map these sequences element by element')
    }

    private List<String> errors(final String... members) {
        Compilation compilation = PercolateCompiler.compile(TYPES, PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Mapper;',
                'import org.jspecify.annotations.NullMarked;',
                'import reactor.core.publisher.Flux;',
                'import reactor.core.publisher.Mono;',
                '@NullMarked',
                '@Mapper',
                'public interface M {',
                *members,
                '}'))
        compilation.errors().collect { summary(it.getMessage(null)) }
    }
}
