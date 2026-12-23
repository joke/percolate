package io.github.joke.percolate.spi.builtins.temporal

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/** A pattern converts between a text and an Instant in one step, which uses the zone of the binding. */
@Tag('integration')
class InstantFormatSpec extends Specification {

    def '#method generates #expected'() {
        when:
        Compilation compilation = compile("@Map(source = \"source\", format = \"yyyy\"${zone})", method)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(expected)

        where:
        method                        | zone             | expected
        'String map(Instant source);' | ''               | '.withZone(ZoneId.systemDefault()).format(source)'
        'String map(Instant source);' | ', zone = "UTC"' | '.withZone(ZoneId.of("UTC")).format(source)'
        'Instant map(String source);' | ''               | '.withZone(ZoneId.systemDefault()).parse(source, Instant::from)'
        'Instant map(String source);' | ', zone = "UTC"' | '.withZone(ZoneId.of("UTC")).parse(source, Instant::from)'
    }

    private static Compilation compile(final String... members) {
        def lines = [
                'package examples;',
                'import java.time.Instant;',
                'import io.github.joke.percolate.Map;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}']
        PercolateCompiler.compile(PercolateCompiler.source('examples.M', lines as String[]))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString().replaceAll(/\n\s*/, '')
    }
}
