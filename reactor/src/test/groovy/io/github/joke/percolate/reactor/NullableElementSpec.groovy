package io.github.joke.percolate.reactor

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * Reactor rejects a {@code null} element, so a {@code Flux} leaves out a {@code null} conversion result.
 */
@Tag('integration')
class NullableElementSpec extends Specification {

    def 'a Flux leaves out a null conversion result and the mapper does not call itself'() {
        def mapper = PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import org.jspecify.annotations.Nullable;',
                'import reactor.core.publisher.Flux;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                '    default @Nullable Integer conv(String text) { return null; }',
                '    Flux<Integer> map(Flux<String> source);',
                '}')

        when:
        Compilation compilation = PercolateCompiler.compile(mapper)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('Flux.fromStream(Stream.ofNullable(this.conv(')
        !generated(compilation).contains('this.map(')
        !generated(compilation).contains('requireNonNull')
    }

    private String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
