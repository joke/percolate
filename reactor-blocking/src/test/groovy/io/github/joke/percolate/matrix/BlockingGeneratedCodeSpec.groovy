package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/** What a sequence of a third party, which is created with a diamond, gives for a Flux that is blocked for. */
@Tag('integration')
class BlockingGeneratedCodeSpec extends Specification {

    def 'a sequence of a third party that is made from a blocked Flux keeps its statement: #member'() {
        when:
        def compilation = PercolateCompiler.compileWith(
                ['-Xlint:cast', '-Werror'],
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        'import java.util.List;',
                        'import reactor.core.publisher.Flux;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface M {',
                        member,
                        '}'),
                PercolateCompiler.source(
                        'm.Chest',
                        'package m;',
                        'public interface Chest<T> {',
                        'java.util.stream.Stream<T> stream();',
                        '}'),
                PercolateCompiler.source(
                        'm.ChestImpl',
                        'package m;',
                        'public final class ChestImpl<T> implements Chest<T> {',
                        'public ChestImpl(java.util.stream.Stream<T> values) {}',
                        'public java.util.stream.Stream<T> stream() { return null; }',
                        '}'))

        then:
        0 * _

        expect:
        compilation.errors()*.getMessage(Locale.ROOT) == []
        compilation.generatedSourceFile('m.MImpl').get().getCharContent(false).toString().contains(expected)

        where:
        member                                                | expected
        'List<Chest<String>> map(List<Flux<String>> source);' | '(Chest<String>) new ChestImpl<>('
        'Chest<String> map(Flux<String> source);'             | 'return new ChestImpl<>('
    }
}
