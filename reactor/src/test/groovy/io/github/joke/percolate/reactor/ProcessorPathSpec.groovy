package io.github.joke.percolate.reactor

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * The documented setup of a consumer: the annotation processor path has the {@code reactor} module, but no
 * reactor-core, which is only on the compile class path.
 */
@Tag('integration')
class ProcessorPathSpec extends Specification {

    private static final List<String> REACTOR_CORE = ['reactor-core', 'reactive-streams']

    def 'the processor path has no reactor-core'() {
        def path = PercolateCompiler.processorPath(REACTOR_CORE)

        when:
        path.loadClass('reactor.core.publisher.Flux')

        then:
        thrown(ClassNotFoundException)
        0 * _

        expect:
        path.loadClass(FluxContainer.name).classLoader == path
    }

    def 'a mapper from #source to #target compiles and runs'() {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); " +
                'default String text(Integer a) { return "t" + a; } }'
        def runner = new MapperRunner({ sources -> PercolateCompiler.compileIsolated(REACTOR_CORE, sources) })

        expect:
        runner.run([qualified(mapper)], 'map', qualified(argument)) == expected

        where:
        source                  | target                  | argument                 |  expected
        'List<String>'          | 'Flux<String>'          | 'List.of("a")'           |  '[a]'
        'List<Integer>'         | 'Flux<String>'          | 'List.of(1)'             |  '[t1]'
        'Integer[]'             | 'Flux<String>'          | 'new Integer[] {1}'      |  '[t1]'
        'Stream<String>'        | 'Flux<String>'          | 'Stream.of("a")'         |  '[a]'
        'String'                | 'Flux<String>'          | '"a"'                    |  '[a]'
        'String'                | 'Mono<String>'          | '"a"'                    |  'Mono[a]'
        '@Nullable String'      | 'Mono<String>'          | 'null'                   |  'Mono.empty'
        'Optional<Integer>'     | 'Mono<String>'          | 'Optional.of(1)'         |  'Mono[t1]'
        'Flux<Integer>'         | 'Flux<String>'          | 'Flux.just(1)'           |  '[t1]'
        'Flux<Integer>'         | 'Mono<Set<String>>'     | 'Flux.just(1)'           |  'Mono[[t1]]'
        'Mono<Integer>'         | 'Mono<String>'          | 'Mono.just(1)'           |  'Mono[t1]'
        'Mono<Integer>'         | 'Mono<Optional<String>>'| 'Mono.empty()'           |  'Mono[Optional.empty]'
    }

    private static String qualified(String text) {
        text.replaceAll(/(@Nullable )?\b(Flux|Mono)\b/, 'reactor.core.publisher.$1$2')
    }
}
