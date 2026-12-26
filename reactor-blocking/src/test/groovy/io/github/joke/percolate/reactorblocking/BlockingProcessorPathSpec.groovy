package io.github.joke.percolate.reactorblocking

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * The documented setup of a consumer: the annotation processor path has the {@code reactor} and
 * {@code reactor-blocking} modules, but no reactor-core, which is only on the compile class path.
 */
@Tag('integration')
class BlockingProcessorPathSpec extends Specification {

    private static final List<String> REACTOR_CORE = ['reactor-core', 'reactive-streams']

    def 'the processor path has no reactor-core'() {
        def path = PercolateCompiler.processorPath(REACTOR_CORE)

        when:
        path.loadClass('reactor.core.publisher.Flux')

        then:
        thrown(ClassNotFoundException)
        0 * _

        expect:
        path.loadClass(BlockingFlux.name).classLoader == path
    }

    def 'a mapper from #source to #target compiles and runs'() {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); " +
                'default String text(Integer a) { return "t" + a; } }'
        def runner = new MapperRunner({ sources -> PercolateCompiler.compileIsolated(REACTOR_CORE, sources) })

        expect:
        runner.run([qualified(mapper)], 'map', qualified(argument)) == expected

        where:
        source          | target             | argument       |  expected
        'Flux<Integer>' | 'List<String>'     | 'Flux.just(1)' |  '[t1]'
        'Flux<Integer>' | 'String[]'         | 'Flux.just(1)' |  '[t1]'
        'Mono<Integer>' | 'Optional<String>' | 'Mono.just(1)' |  'Optional[t1]'
        'Mono<Integer>' | '@Nullable String' | 'Mono.empty()' |  'null'
        'List<Integer>' | 'Flux<String>'     | 'List.of(1)'   |  '[t1]'
    }

    private static String qualified(String text) {
        text.replaceAll(/(@Nullable )?\b(Flux|Mono)\b/, 'reactor.core.publisher.$1$2')
    }
}
