package io.github.joke.percolate.spi.builtins.container

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * The content of an {@code Optional} is never {@code null}, also if {@code percolate.nullness.default} is
 * {@code nullable} and the mapper has no mark.
 */
@Tag('integration')
class NonNullContentSpec extends Specification {

    def 'the content of an unmarked Optional gets to a parameter that is not nullable'() {
        when:
        def compilation = compile(
                'default @NonNull Integer conv(@NonNull String text) { return 1; }',
                'Optional<Integer> map(Optional<String> source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(
                'return Optional.ofNullable(source).map(optional -> optional.map(string -> this.conv(string))).orElse(null);')
    }

    private static Compilation compile(final String... members) {
        PercolateCompiler.compileWith(['-Apercolate.nullness.default=nullable'], PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import java.util.Optional;',
                'import org.jspecify.annotations.NonNull;',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}'))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
