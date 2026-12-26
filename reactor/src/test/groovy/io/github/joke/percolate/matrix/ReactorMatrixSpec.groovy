package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * The structure rule for {@code Flux} and {@code Mono}: with each other, and with {@code List}, {@code Set} and
 * {@code Optional}. No module that permits a blocking call is on the processor path. {@code today} is filled only where
 * percolate behaves differently.
 */
@Tag('integration')
class ReactorMatrixSpec extends Specification {

    private static final String A =
            'public class A { final int id; public A(int id) { this.id = id; } public String toString() { return "A" + id; } }'
    private static final String C =
            'public class C { final String id; public C(String id) { this.id = id; } public String toString() { return "C" + id; } }'
    private static final String FLUX = 'Flux.just(new A(1), new A(2))'
    private static final String LIST = 'List.of(new A(1), new A(2))'
    private static final String MONO = 'Mono.just(new A(1))'

    def '#source to #target of #argument gives #expected#difference'() {
        expect:
        run(source, target, argument) == (today ?: expected)

        where:
        source              | target              | argument                                             || expected                 | today
        'Flux<A>'           | 'Flux<A>'           | FLUX                                                 || '[A1, A2]'               | null
        'Flux<A>'           | 'Flux<C>'           | FLUX                                                 || '[C1, C2]'               | null
        'Flux<A>'           | 'Flux<List<C>>'     | FLUX                                                 || '[[C1], [C2]]'           | null
        'Flux<List<A>>'     | 'Flux<C>'           | 'Flux.just(List.of(new A(1)))'                       || REFUSED                  | '[C1]'
        'Flux<A>'           | 'Mono<C>'           | FLUX                                                 || REFUSED                  | 'throws IndexOutOfBoundsException'
        'Flux<A>'           | 'Mono<List<C>>'     | FLUX                                                 || 'Mono[[C1, C2]]'         | null
        'Flux<A>'           | 'Mono<Set<C>>'      | FLUX                                                 || 'Mono[[C1, C2]]'         | 'throws IndexOutOfBoundsException'
        'Flux<A>'           | 'Mono<C[]>'         | FLUX                                                 || 'Mono[[C1, C2]]'         | 'throws IndexOutOfBoundsException'
        'Flux<A>'           | 'C'                 | FLUX                                                 || REFUSED                  | null
        'Flux<A>'           | 'List<C>'           | FLUX                                                 || REFUSED                  | null
        'Flux<A>'           | 'Set<C>'            | FLUX                                                 || REFUSED                  | null
        'Flux<A>'           | 'Optional<C>'       | FLUX                                                 || REFUSED                  | null
        'Mono<A>'           | 'Mono<C>'           | MONO                                                 || 'Mono[C1]'               | null
        'Mono<A>'           | 'Mono<C>'           | 'Mono.empty()'                                       || 'Mono.empty'             | null
        'Mono<A>'           | 'Mono<Optional<C>>' | MONO                                                 || 'Mono[Optional[C1]]'     | null
        'Mono<A>'           | 'Mono<Optional<C>>' | 'Mono.empty()'                                       || 'Mono[Optional.empty]'   | null
        'Mono<A>'           | 'Flux<C>'           | MONO                                                 || REFUSED                  | '[C1]'
        'Mono<A>'           | 'List<C>'           | MONO                                                 || REFUSED                  | null
        'Mono<A>'           | 'Set<C>'            | MONO                                                 || REFUSED                  | null
        'Mono<A>'           | 'Optional<C>'       | MONO                                                 || REFUSED                  | null
        'Mono<A>'           | 'C'                 | MONO                                                 || REFUSED                  | null
        'Mono<A>'           | '@Nullable C'       | MONO                                                 || REFUSED                  | null
        'List<A>'           | 'Flux<C>'           | LIST                                                 || '[C1, C2]'               | null
        'Set<A>'            | 'Flux<C>'           | 'Set.of(new A(1))'                                   || '[C1]'                   | null
        'Flux<A>'           | 'Stream<C>'         | FLUX                                                 || REFUSED                  | null
        'Stream<A>'         | 'Flux<C>'           | 'Stream.of(new A(1))'                                || '[C1]'                   | null
        'List<A>'           | 'Mono<List<C>>'     | LIST                                                 || 'Mono[[C1, C2]]'         | REFUSED
        'List<A>'           | 'Mono<C>'           | LIST                                                 || REFUSED                  | 'throws IndexOutOfBoundsException'
        'Optional<A>'       | 'Mono<C>'           | 'Optional.of(new A(1))'                              || 'Mono[C1]'               | null
        'Optional<A>'       | 'Mono<C>'           | 'Optional.empty()'                                   || 'Mono.empty'             | null
        'Optional<A>'       | 'Flux<C>'           | 'Optional.of(new A(1))'                              || REFUSED                  | null
        '@Nullable A'       | 'Mono<C>'           | 'new A(1)'                                           || 'Mono[C1]'               | null
        '@Nullable A'       | 'Mono<C>'           | 'null'                                               || 'Mono.empty'             | null
        '@Nullable A'       | 'Flux<C>'           | 'new A(1)'                                           || REFUSED                  | '[C1]'
        'A'                 | 'Mono<C>'           | 'new A(1)'                                           || 'Mono[C1]'               | null
        'A'                 | 'Flux<C>'           | 'new A(1)'                                           || '[C1]'                   | null
        'Flux<Optional<A>>' | 'Flux<Mono<A>>'     | 'Flux.just(Optional.of(new A(1)), Optional.empty())' || '[Mono[A1], Mono.empty]' | null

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
