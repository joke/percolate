package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * The structure rule for {@code Flux} and {@code Mono} with {@code reactor-blocking} on the processor path.
 * {@code today} is filled only where percolate behaves differently.
 */
@Tag('integration')
class BlockingMatrixSpec extends Specification {

    private static final String A =
            'public class A { final int id; public A(int id) { this.id = id; } public String toString() { return "A" + id; } }'
    private static final String C =
            'public class C { final String id; public C(String id) { this.id = id; } public String toString() { return "C" + id; } }'
    private static final String FLUX = 'Flux.just(new A(1), new A(2))'
    private static final String MONO = 'Mono.just(new A(1))'

    def '#source to #target of #argument gives #expected#difference'() {
        expect:
        run(source, target, argument) == (today ?: expected)

        where:
        source    | target              | argument       || expected             | today
        'Flux<A>' | 'List<C>'           | FLUX           || '[C1, C2]'           | null
        'Flux<A>' | 'Set<C>'            | FLUX           || '[C1, C2]'           | null
        'Flux<A>' | 'C[]'               | FLUX           || '[C1, C2]'           | null
        'Flux<A>' | 'Stream<C>'         | FLUX           || '[C1, C2]'           | null
        'Flux<A>' | 'Optional<List<C>>' | FLUX           || 'Optional[[C1, C2]]' | null
        'Flux<A>' | 'Mono<List<C>>'     | FLUX           || 'Mono[[C1, C2]]'     | null
        'Flux<A>' | 'Flux<C>'           | FLUX           || '[C1, C2]'           | null
        'Flux<A>' | 'C'                 | FLUX           || REFUSED              | 'throws IndexOutOfBoundsException'
        'Flux<A>' | 'Optional<C>'       | FLUX           || REFUSED              | 'throws IndexOutOfBoundsException'
        'Flux<A>' | 'Mono<C>'           | FLUX           || REFUSED              | 'throws IndexOutOfBoundsException'
        'Mono<A>' | 'Optional<C>'       | MONO           || 'Optional[C1]'       | null
        'Mono<A>' | 'Optional<C>'       | 'Mono.empty()' || 'Optional.empty'     | null
        'Mono<A>' | '@Nullable C'       | MONO           || 'C1'                 | null
        'Mono<A>' | '@Nullable C'       | 'Mono.empty()' || 'null'               | 'throws NullPointerException'
        'Mono<A>' | 'C'                 | MONO           || REFUSED              | 'C1'
        'Mono<A>' | 'List<C>'           | MONO           || REFUSED              | '[C1]'
        'Mono<A>' | 'Mono<C>'           | MONO           || 'Mono[C1]'           | null
        'Mono<A>' | 'Mono<C>'           | 'Mono.empty()' || 'Mono.empty'         | null
        'Mono<A>' | 'Flux<C>'           | MONO           || REFUSED              | '[C1]'

        difference = today ? ", today ${today}" : ''
    }

    private static String run(String source, String target, String argument) {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); " +
                'default C c(A a) { return new C("" + a.id); } }'
        new MapperRunner().run([qualified(mapper), A, C], 'map', qualified(argument))
    }

    private static String qualified(String text) {
        text.replaceAll(/\b(Flux|Mono)\b/, 'reactor.core.publisher.$1')
    }
}
