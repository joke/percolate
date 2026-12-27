package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/**
 * Whether a list or set that is collected from a {@code Flux} inside of a {@code Mono} can be changed. No module that
 * permits a blocking call is on the processor path.
 */
@Tag('integration')
class ReactorModifiabilityMatrixSpec extends Specification {

    private static final String A =
            'public class A { final int id; public A(int id) { this.id = id; } public String toString() { return "A" + id; } }'
    private static final String C =
            'public class C { final String id; public C(String id) { this.id = id; } public String toString() { return "C" + id; } }'
    private static final String UNMODIFIABLE =
            '@java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE) public @interface Unmodifiable {}'

    def 'a Flux of A as #target accepts a change: #outcome'() {
        def mapper = "@Mapper public interface TheMapper { ${target} map(reactor.core.publisher.Flux<A> a);" +
                ' default C c(A a) { return new C("" + a.id); }' +
                ' default String check() { var result = map(reactor.core.publisher.Flux.just(new A(1))).block();' +
                ' try { result.add(null); return "accepted " + result; }' +
                ' catch (UnsupportedOperationException e) { return "refused " + result; } } }'

        expect:
        new MapperRunner().run([mapper, A, C, UNMODIFIABLE], 'check', '') == outcome

        where:
        target                                             | outcome
        'reactor.core.publisher.Mono<List<A>>'             | 'accepted [A1, null]'
        'reactor.core.publisher.Mono<List<C>>'             | 'accepted [C1, null]'
        'reactor.core.publisher.Mono<Set<C>>'              | 'accepted [C1, null]'
        'reactor.core.publisher.Mono<@Unmodifiable List<A>>' | 'refused [A1]'
        'reactor.core.publisher.Mono<@Unmodifiable List<C>>' | 'refused [C1]'
        'reactor.core.publisher.Mono<@Unmodifiable Set<C>>'  | 'refused [C1]'
    }

    def 'the list inside of a #source follows the mark of #target'() {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a);" +
                ' default String check() { var inner = new ArrayList<>(List.of(new A(1)));' +
                " var result = map(${argument}).${read};" +
                ' try { result.add(null); return "accepted " + (result == inner); }' +
                ' catch (UnsupportedOperationException e) { return "refused " + (result == inner); } } }'

        expect:
        new MapperRunner().run([mapper, A, UNMODIFIABLE], 'check', '') == outcome

        where:
        source                                               | target
                | argument                                | read          | outcome
        'reactor.core.publisher.Mono<List<A>>'               | 'reactor.core.publisher.Mono<@Unmodifiable List<A>>'
                | 'reactor.core.publisher.Mono.just(inner)' | 'block()'     | 'refused false'
        'reactor.core.publisher.Mono<@Unmodifiable List<A>>' | 'reactor.core.publisher.Mono<List<A>>'
                | 'reactor.core.publisher.Mono.just(inner)' | 'block()'     | 'accepted false'
        'reactor.core.publisher.Flux<List<A>>'               | 'reactor.core.publisher.Flux<@Unmodifiable List<A>>'
                | 'reactor.core.publisher.Flux.just(inner)' | 'blockFirst()' | 'refused false'
    }

    def 'a sequence that does not examine the mark compiles as without it'() {
        def mapper = '@Mapper public interface TheMapper { reactor.core.publisher.@Unmodifiable Flux<A> map(List<A> a);' +
                ' default String check() { return String.valueOf(map(List.of(new A(1))).collectList().block()); } }'

        expect:
        new MapperRunner().run([mapper, A, UNMODIFIABLE], 'check', '') == '[A1]'
    }
}
