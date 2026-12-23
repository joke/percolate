package io.github.joke.percolate.spi.builtins.value

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A mapper without null marking declares nothing about a type, so a value that can be absent passes through as
 * {@code null}. Only a target that cannot hold {@code null} is an error.
 */
@Tag('integration')
class UnmarkedMapperSpec extends Specification {

    def 'an absent value becomes null for #target'() {
        when:
        Compilation compilation = compile(method)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(body)

        where:
        target              | method                                      | body
        'a value'           | 'String t(Optional<String> s);'             | 'return s.orElse(null);'
        'an element'        | 'List<String> t(List<Optional<String>> s);' | '.map(optional -> optional.orElse(null))'
        'a nullable source' | 'String t(@Nullable String s);'             | 'return s;'
    }

    def 'a target that cannot hold #absent is an error'() {
        when:
        Compilation compilation = compile(method)

        then:
        0 * _

        expect:
        compilation.errors()*.getMessage(null).any {
            it.startsWith('the source of the return value in t(') && it.contains("can be ${absent}, but")
        }

        where:
        absent  | method
        'null'  | 'int t(@Nullable Integer s);'
        'empty' | 'List<String> t(Optional<String> s);'
    }

    private static Compilation compile(final String method) {
        PercolateCompiler.compile(PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import java.util.*;',
                'import org.jspecify.annotations.Nullable;',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                method,
                '}'))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
