package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/**
 * Whether a list or set that is collected from a {@code Flux} with a blocking call can be changed.
 */
@Tag('integration')
class BlockingModifiabilityMatrixSpec extends Specification {

    private static final String A =
            'public class A { final int id; public A(int id) { this.id = id; } public String toString() { return "A" + id; } }'
    private static final String C =
            'public class C { final String id; public C(String id) { this.id = id; } public String toString() { return "C" + id; } }'
    private static final String UNMODIFIABLE =
            '@java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE) public @interface Unmodifiable {}'

    def 'a Flux of A as #target accepts a change: #outcome'() {
        def mapper = "@Mapper public interface TheMapper { ${target} map(reactor.core.publisher.Flux<A> a);" +
                ' default C c(A a) { return new C("" + a.id); }' +
                ' default String check() { var result = map(reactor.core.publisher.Flux.just(new A(1)));' +
                ' try { result.add(null); return "accepted " + result; }' +
                ' catch (UnsupportedOperationException e) { return "refused " + result; } } }'

        expect:
        new MapperRunner().run([mapper, A, C, UNMODIFIABLE], 'check', '') == outcome

        where:
        target                  | outcome
        'List<A>'               | 'accepted [A1, null]'
        'List<C>'               | 'accepted [C1, null]'
        'Set<C>'                | 'accepted [C1, null]'
        '@Unmodifiable List<A>' | 'refused [A1]'
        '@Unmodifiable List<C>' | 'refused [C1]'
        '@Unmodifiable Set<C>'  | 'refused [C1]'
    }
}
