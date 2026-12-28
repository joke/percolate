package io.github.joke.percolate.spi.builtins.methodcall

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * The search ends for each type, also for a type whose supertype names deeper types than the type shows, and it does
 * not refuse such a type only because of that depth.
 */
@Tag('integration')
class SearchEndsSpec extends Specification {

    def 'the elements of a supertype can be deeper than the signature: #declaration'() {
        when:
        Compilation compilation = compile(declaration, parent)

        then:
        0 * _

        expect:
        compilation.errors().empty

        where:
        parent                                 | declaration
        'ArrayList<List<List<Integer>>>'       | 'Set<String> map(Rows rows); default String s(List<List<Integer>> x) { return ""; }'
        'ArrayList<List<List<List<Integer>>>>' | 'List<Object> map(Rows rows);'
    }

    def 'a type that is its own element ends with an error'() {
        when:
        Compilation compilation = compile('List<String> map(Rows rows);', 'ArrayList<Rows>')

        then:
        0 * _

        expect:
        !compilation.errors().empty
    }

    def 'a type whose elements are deeper at each step is not opened for one value'() {
        when:
        Compilation compilation = compile('List<String> map(Grow<String> rows);', 'ArrayList<String>')

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any { it.contains('a sequence never becomes one value') }
    }

    private static Compilation compile(final String declaration, final String parent) {
        PercolateCompiler.compile(PercolateCompiler.source(
                'examples.Rowing',
                'package examples;',
                'import io.github.joke.percolate.Mapper;',
                'import java.util.ArrayList;',
                'import java.util.List;',
                'import java.util.Set;',
                '@Mapper',
                'public interface Rowing {',
                "    final class Rows extends $parent {}",
                '    final class Grow<T> extends ArrayList<Grow<List<T>>> {}',
                "    $declaration",
                '}'))
    }
}
