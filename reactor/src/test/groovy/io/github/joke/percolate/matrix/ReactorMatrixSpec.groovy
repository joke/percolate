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
    private static final String THROWN = 'throws IllegalStateException'
    private static final String CONVERSION = 'default C c(A a) { return new C("" + a.id); }'
    private static final String THROWING = 'default C c(A a) { throw new IllegalStateException(); }'

    def '#source to #target of #argument gives #expected#difference'() {
        expect:
        run(source, target, argument) == (today ?: expected)

        where:
        source              | target              | argument                                             || expected                 | today
        'Flux<A>'           | 'Flux<A>'           | FLUX                                                 || '[A1, A2]'               | null
        'Flux<A>'           | 'Flux<C>'           | FLUX                                                 || '[C1, C2]'               | null
        'Flux<A>'           | 'Flux<List<C>>'     | FLUX                                                 || '[[C1], [C2]]'           | null
        'Flux<List<A>>'     | 'Flux<C>'           | 'Flux.just(List.of(new A(1)))'                       || REFUSED                  | null
        'Flux<A>'           | 'Mono<C>'           | FLUX                                                 || REFUSED                  | null
        'Flux<A>'           | 'Mono<List<C>>'     | FLUX                                                 || 'Mono[[C1, C2]]'         | null
        'Flux<A>'           | 'Mono<Set<C>>'      | FLUX                                                 || 'Mono[[C1, C2]]'         | null
        'Flux<A>'           | 'Mono<C[]>'         | FLUX                                                 || 'Mono[[C1, C2]]'         | null
        'Flux<A>'           | 'C'                 | FLUX                                                 || REFUSED                  | null
        'Flux<A>'           | 'List<C>'           | FLUX                                                 || REFUSED                  | null
        'Flux<A>'           | 'Set<C>'            | FLUX                                                 || REFUSED                  | null
        'Flux<A>'           | 'Optional<C>'       | FLUX                                                 || REFUSED                  | null
        'Mono<A>'           | 'Mono<C>'           | MONO                                                 || 'Mono[C1]'               | null
        'Mono<A>'           | 'Mono<C>'           | 'Mono.empty()'                                       || 'Mono.empty'             | null
        'Mono<A>'           | 'Mono<Optional<C>>' | MONO                                                 || 'Mono[Optional[C1]]'     | null
        'Mono<A>'           | 'Mono<Optional<C>>' | 'Mono.empty()'                                       || 'Mono[Optional.empty]'   | null
        'Mono<A>'           | 'Flux<C>'           | MONO                                                 || REFUSED                  | null
        'Mono<A>'           | 'List<C>'           | MONO                                                 || REFUSED                  | null
        'Mono<A>'           | 'Set<C>'            | MONO                                                 || REFUSED                  | null
        'Mono<A>'           | 'Optional<C>'       | MONO                                                 || REFUSED                  | null
        'Mono<A>'           | 'C'                 | MONO                                                 || REFUSED                  | null
        'Mono<A>'           | '@Nullable C'       | MONO                                                 || REFUSED                  | null
        'List<A>'           | 'Flux<C>'           | LIST                                                 || '[C1, C2]'               | null
        'Set<A>'            | 'Flux<C>'           | 'Set.of(new A(1))'                                   || '[C1]'                   | null
        'Flux<A>'           | 'Stream<C>'         | FLUX                                                 || REFUSED                  | null
        'Stream<A>'         | 'Flux<C>'           | 'Stream.of(new A(1))'                                || '[C1]'                   | null
        'List<A>'           | 'Mono<List<C>>'     | LIST                                                 || 'Mono[[C1, C2]]'         | null
        'List<A>'           | 'Mono<C>'           | LIST                                                 || REFUSED                  | null
        'Optional<A>'       | 'Mono<C>'           | 'Optional.of(new A(1))'                              || 'Mono[C1]'               | null
        'Optional<A>'       | 'Mono<C>'           | 'Optional.empty()'                                   || 'Mono.empty'             | null
        'Optional<A>'       | 'Flux<C>'           | 'Optional.of(new A(1))'                              || REFUSED                  | null
        '@Nullable A'       | 'Mono<C>'           | 'new A(1)'                                           || 'Mono[C1]'               | null
        '@Nullable A'       | 'Mono<C>'           | 'null'                                               || 'Mono.empty'             | null
        '@Nullable A'       | 'Flux<C>'           | 'new A(1)'                                           || REFUSED                  | null
        'A'                 | 'Mono<C>'           | 'new A(1)'                                           || 'Mono[C1]'               | null
        'A'                 | 'Flux<C>'           | 'new A(1)'                                           || '[C1]'                   | null
        'String'            | 'Flux<String[]>'    | '"a"'                                               || '[[a]]'                  | null
        'Flux<Optional<A>>' | 'Flux<Mono<A>>'     | 'Flux.just(Optional.of(new A(1)), Optional.empty())' || '[Mono[A1], Mono.empty]' | null

        'Optional<Mono<A>>' | 'Mono<C>'           | 'Optional.of(Mono.just(new A(1)))'                   || 'Mono[C1]'               | null
        'Optional<Mono<A>>' | 'Mono<C>'           | 'Optional.of(Mono.empty())'                          || 'Mono.empty'             | null
        'Optional<Mono<A>>' | 'Mono<C>'           | 'Optional.empty()'                                   || 'Mono.empty'             | null
        'Optional<Mono<A>>' | 'Mono<Optional<C>>' | 'Optional.of(Mono.just(new A(1)))'                   || REFUSED                  | null
        'Mono<Optional<A>>' | 'Mono<C>'           | 'Mono.just(Optional.of(new A(1)))'                   || 'Mono[C1]'               | null
        'Mono<List<A>>'     | 'Mono<List<C>>'     | 'Mono.just(List.of(new A(1)))'                       || 'Mono[[C1]]'             | null
        'Flux<List<A>>'     | 'Flux<List<C>>'     | 'Flux.just(List.of(new A(1)))'                       || '[[C1]]'                 | null
        '@Nullable Mono<A>' | 'Mono<C>'           | 'null'                                               || 'Mono.empty'             | null

        difference = today ? ", today ${today}" : ''
    }

    def '#source to #target gives each subscriber #expected#difference'() {
        expect:
        subscribedTwice(source, target, argument) == (today ?: expected)

        where:
        source              | target                    | argument                             || expected                           | today
        'List<A>'           | 'Flux<C>'                 | LIST                                 || '[[C1, C2], [C1, C2]]'             | null
        'List<A>'           | 'Flux<A>'                 | LIST                                 || '[[A1, A2], [A1, A2]]'             | null
        'Set<A>'            | 'Flux<C>'                 | 'Set.of(new A(1))'                   || '[[C1], [C1]]'                     | null
        'Set<A>'            | 'Flux<A>'                 | 'Set.of(new A(1))'                   || '[[A1], [A1]]'                     | null
        'A[]'               | 'Flux<C>'                 | 'new A[] {new A(1)}'                 || '[[C1], [C1]]'                     | null
        'A[]'               | 'Flux<A>'                 | 'new A[] {new A(1)}'                 || '[[A1], [A1]]'                     | null
        'List<List<A>>'     | 'Flux<List<C>>'           | 'List.of(List.of(new A(1)))'         || '[[[C1]], [[C1]]]'                 | null
        '@Nullable List<A>' | '@Nullable Flux<C>'       | 'List.of(new A(1))'                  || '[[C1], [C1]]'                     | null
        'A'                 | 'Flux<C>'                 | 'new A(1)'                           || '[[C1], [C1]]'                     | null
        'Stream<A>'         | 'Flux<C>'                 | 'Stream.of(new A(1))'                || THROWN                             | null

        difference = today ? ", today ${today}" : ''
    }

    def 'a #target from #source is built without a subscription, and its subscriber gets #expected'() {
        expect:
        run(source, target, argument, 'built', THROWING) == 'built'
        run(source, target, argument, 'read', THROWING) == expected

        where:
        source    | target          | argument                                  |  expected
        'List<A>' | 'Flux<C>'       | LIST                                      |  THROWN
        'List<A>' | 'Flux<A>'       | LIST                                      |  '[A1, A2]'
        'Flux<A>' | 'Flux<C>'       | 'Flux.error(new ArithmeticException())'   |  'throws ArithmeticException'
        'Flux<A>' | 'Mono<List<C>>' | 'Flux.error(new ArithmeticException())'   |  'throws ArithmeticException'
        'Mono<A>' | 'Mono<C>'       | 'Mono.error(new ArithmeticException())'   |  'throws ArithmeticException'
    }

    // Two calls of collectList().block() are two subscriptions.
    private static String subscribedTwice(String source, String target, String argument) {
        def twice = "default List<Object> twice(${source} a) { ${target} result = map(a); " +
                'return List.of(result.collectList().block(), result.collectList().block()); } '
        compileAndRun(source, target, argument, 'twice', twice + CONVERSION)
    }

    private static String run(String source, String target, String argument) {
        compileAndRun(source, target, argument, 'map', CONVERSION)
    }

    // The method built only calls map, and the method read also reads what map gives.
    private static String run(String source, String target, String argument, String method, String conversion) {
        def built = "default String built(${source} a) { map(a); return \"built\"; } "
        def read = "default Object read(${source} a) { return map(a); } "
        compileAndRun(source, target, argument, method, built + read + conversion)
    }

    private static String compileAndRun(String source, String target, String argument, String method, String members) {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); ${members} }"
        new MapperRunner().run([qualified(mapper), A, C], method, qualified(argument))
    }

    // A type annotation stands between the package and the name.
    private static String qualified(String text) {
        text.replaceAll(/(@Nullable )?\b(Flux|Mono)\b/, 'reactor.core.publisher.$1$2')
    }
}
