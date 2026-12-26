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
        'Flux<A>' | 'C'                 | FLUX           || REFUSED              | null
        'Flux<A>' | 'Optional<C>'       | FLUX           || REFUSED              | null
        'Flux<A>' | 'Mono<C>'           | FLUX           || REFUSED              | null
        'Mono<A>' | 'Optional<C>'       | MONO           || 'Optional[C1]'       | null
        'Mono<A>' | 'Optional<C>'       | 'Mono.empty()' || 'Optional.empty'     | null
        'Mono<A>' | '@Nullable C'       | MONO           || 'C1'                 | null
        'Mono<A>' | '@Nullable C'       | 'Mono.empty()' || 'null'               | null
        'Mono<A>' | 'C'                 | MONO           || REFUSED              | null
        'Mono<A>' | 'List<C>'           | MONO           || REFUSED              | null
        'Mono<A>' | 'Mono<C>'           | MONO           || 'Mono[C1]'           | null
        'Mono<A>' | 'Mono<C>'           | 'Mono.empty()' || 'Mono.empty'         | null
        'Mono<A>' | 'Flux<C>'           | MONO           || REFUSED              | null

        'Mono<A>' | 'C'                 | 'Mono.empty()' || REFUSED              | null

        difference = today ? ", today ${today}" : ''
    }

    def 'an empty Mono in #source to #target of #argument gives #expected#difference'() {
        expect:
        run(source, target, argument) == (today ?: expected)

        where:
        source              | target              | argument                                            || expected                    | today
        'Mono<List<A>>'     | 'List<C>'           | 'Mono.empty()'                                      || REFUSED                     | null
        'Mono<List<A>>'     | '@Nullable List<C>' | 'Mono.empty()'                                      || 'null'                      | null
        'Mono<A[]>'         | 'C[]'               | 'Mono.empty()'                                      || REFUSED                     | null
        'Mono<A[]>'         | 'C @Nullable []'    | 'Mono.just(new A[] {new A(1)})'                     || '[C1]'                      | null
        'Mono<A[]>'         | 'C @Nullable []'    | 'Mono.empty()'                                      || 'null'                      | null
        'List<Mono<A>>'     | 'List<C>'           | 'List.of(Mono.empty())'                             || REFUSED                     | null
        'List<Mono<A>>'     | 'List<@Nullable C>' | 'List.of(Mono.just(new A(1)), Mono.empty())'        || '[C1, null]'                | null
        'List<Mono<A>>'     | 'List<Optional<C>>' | 'List.of(Mono.just(new A(1)), Mono.empty())'        || '[Optional[C1], Optional.empty]' | null
        'Mono<Optional<A>>' | 'Optional<C>'       | 'Mono.just(Optional.of(new A(1)))'                  || 'Optional[C1]'              | null
        'Mono<Optional<A>>' | 'Optional<C>'       | 'Mono.just(Optional.empty())'                       || 'Optional.empty'            | null
        'Mono<Optional<A>>' | 'Optional<C>'       | 'Mono.empty()'                                      || 'Optional.empty'            | null
        'Mono<Optional<A>>' | '@Nullable C'       | 'Mono.just(Optional.of(new A(1)))'                  || 'C1'                        | null
        'Mono<Optional<A>>' | '@Nullable C'       | 'Mono.empty()'                                      || 'null'                      | null
        'Optional<Mono<A>>' | 'Optional<C>'       | 'Optional.of(Mono.empty())'                         || 'Optional.empty'            | null
        '@Nullable Mono<A>' | '@Nullable C'       | 'null'                                              || 'null'                      | null
        '@Nullable Mono<A>' | 'Optional<C>'       | 'null'                                              || 'Optional.empty'            | null
        '@Nullable Mono<A>' | 'Optional<C>'       | 'Mono.just(new A(1))'                               || 'Optional[C1]'              | null
        '@Nullable Mono<A>' | 'C'                 | 'null'                                              || REFUSED                     | null

        difference = today ? ", today ${today}" : ''
    }

    // The method d takes the value of the conversion, so the Mono feeds the argument of a method.
    def 'the argument of a method: a Mono of #argument for #target with #declaration gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { ${declaration} ${target} map(Mono<A> a); " +
                'default C c(A a) { return new C("" + a.id); } default String d(C c) { return "d" + c; } }'

        expect:
        compileAndRun(mapper, 'map', argument) == expected

        where:
        target             | declaration                            | argument               |  expected
        'String'           | ''                                     | 'Mono.empty()'         |  REFUSED
        '@Nullable String' | ''                                     | 'Mono.empty()'         |  'null'
        '@Nullable String' | ''                                     | 'Mono.just(new A(1))'  |  'dC1'
        'String'           | '@Map(source = "a", defaultValue = "x")' | 'Mono.empty()'       |  'x'
        'String'           | '@Map(source = "a", defaultValue = "x")' | 'Mono.just(new A(1))' |  'dC1'
    }

    def 'an empty Mono with a default for #target gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(source = \"a\", defaultValue = \"x\") ${target} map(Mono<String> a); }"

        expect:
        compileAndRun(mapper, 'map', argument) == expected

        where:
        target             | argument          |  expected
        'String'           | 'Mono.empty()'    |  'x'
        'String'           | 'Mono.just("y")'  |  'y'
        '@Nullable String' | 'Mono.empty()'    |  'x'
    }

    def 'a #target from #source is built without a subscription and without a blocking call'() {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); " +
                "default String built(${source} a) { map(a); return \"built\"; } " +
                'default C c(A a) { return new C("" + a.id); } }'

        expect:
        compileAndRun(mapper, 'built', argument) == 'built'

        where:
        source          | target                  | argument
        'Flux<A>'       | 'Flux<C>'               | 'Flux.error(new IllegalStateException())'
        'Flux<A>'       | 'Flux<List<C>>'         | 'Flux.error(new IllegalStateException())'
        'Flux<A>'       | 'Mono<List<C>>'         | 'Flux.error(new IllegalStateException())'
        'Flux<Mono<A>>' | 'Flux<Optional<C>>'     | 'Flux.error(new IllegalStateException())'
        'List<Flux<A>>' | 'Flux<List<C>>'         | 'List.of(Flux.error(new IllegalStateException()))'
        'Mono<A>'       | 'Mono<C>'               | 'Mono.error(new IllegalStateException())'
        'Mono<A>'       | 'Mono<Optional<C>>'     | 'Mono.error(new IllegalStateException())'
        'Mono<List<A>>' | 'Mono<List<C>>'         | 'Mono.error(new IllegalStateException())'
    }

    def 'a property #target from #source is built without a subscription and without a blocking call'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "items", source = "a.items") Out map(In a); ' +
                'default String built(In a) { map(a); return "built"; } default C c(A a) { return new C("" + a.id); } }'
        def in_ = "public class In { private final ${source} items; public In(${source} items) { this.items = items; } " +
                "public ${source} getItems() { return items; } }"
        def out = "public class Out { private final ${target} items; public Out(${target} items) { this.items = items; } " +
                "public ${target} getItems() { return items; } }"

        expect:
        new MapperRunner().run([mapper, qualified(in_), qualified(out), A, C], 'built', qualified(argument)) == 'built'

        where:
        source    | target          | argument
        'Flux<A>' | 'Flux<C>'       | 'new In(Flux.error(new IllegalStateException()))'
        'Flux<A>' | 'Mono<List<C>>' | 'new In(Flux.error(new IllegalStateException()))'
        'Mono<A>' | 'Mono<C>'       | 'new In(Mono.error(new IllegalStateException()))'
    }

    // Only a value that is made first gives these targets, so the mapper method itself blocks. The manual warns.
    def 'a #target from #source blocks when the mapper method is called'() {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); " +
                "default String built(${source} a) { map(a); return \"built\"; } " +
                'default C c(A a) { return new C("" + a.id); } }'

        expect:
        compileAndRun(mapper, 'built', argument) == 'throws IllegalStateException'

        where:
        source          | target                    | argument
        'Flux<A>'       | 'Mono<Optional<List<C>>>' | 'Flux.error(new IllegalStateException())'
        'List<Mono<A>>' | 'Mono<List<@Nullable C>>' | 'List.of(Mono.error(new IllegalStateException()))'
        'Mono<A>'       | '@Nullable Flux<C>'       | 'Mono.error(new IllegalStateException())'
    }

    private static String run(String source, String target, String argument) {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); " +
                'default C c(A a) { return new C("" + a.id); } }'
        compileAndRun(mapper, 'map', argument)
    }

    private static String compileAndRun(String mapper, String method, String argument) {
        new MapperRunner().run([qualified(mapper), A, C], method, qualified(argument))
    }

    // A type annotation stands between the package and the name.
    private static String qualified(String text) {
        text.replaceAll(/(@Nullable )?\b(Flux|Mono)\b/, 'reactor.core.publisher.$1$2')
    }
}
