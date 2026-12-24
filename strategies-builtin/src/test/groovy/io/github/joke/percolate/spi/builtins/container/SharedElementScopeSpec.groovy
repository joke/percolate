package io.github.joke.percolate.spi.builtins.container

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/**
 * Operations on the same element at one target share its scope, so the graph does not multiply with the nesting. Two
 * targets never share a scope: each one keeps its own name in an error, and the self-call rule judges its own source.
 */
@Tag('integration')
class SharedElementScopeSpec extends Specification {

    private static final String NULL_MARKED = '@org.jspecify.annotations.NullMarked'

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'import java.util.List;',
            'import org.jspecify.annotations.NullMarked;',
            'import org.jspecify.annotations.Nullable;',
            '@NullMarked',
            'public final class Types {',
            '    public static final class A {}',
            '    public static final class B {}',
            '    public interface Source { List<A> getXs(); List<A> getYs(); }',
            '    public static final class NullableYs { public NullableYs(List<B> xs, List<@Nullable B> ys) {} }',
            '    public static final class NullableXs { public NullableXs(List<@Nullable B> xs, List<B> ys) {} }',
            '    public interface Box { List<A> getItems(); }',
            '    public static final class View { public View(List<View> xs, List<View> ys) {} }',
            '}')

    def 'the error for an element of #wrong names that target, and not the other one with the same element type'() {
        when:
        Compilation compilation = compile(
                'default @Nullable B conv(A a) { return null; }',
                '@Map(target = "xs", source = "source.xs")',
                '@Map(target = "ys", source = "source.ys")',
                "${target} map(Source source);")

        then:
        0 * _

        expect:
        def messages = compilation.errors()*.getMessage(null).findAll { !it.contains('MiscError') }
        messages.size() == 1
        messages[0].startsWith(
                "'conv(…)' cannot produce an element of the target '$wrong' in map(examples.Types.Source)")

        where:
        wrong | target
        'xs'  | 'NullableYs'
        'ys'  | 'NullableXs'
    }

    // The self-call on a new list around the element is endless only for the target that reads the whole parameter.
    def 'the self-call rule refuses the call for the element of #whole, which reads the whole parameter, and not for #part'() {
        when:
        def graphs = elementGraphs(
                'default View convert(A a) { return new View(List.of(), List.of()); }',
                "@Map(target = \"${whole}\", source = \"all\")",
                "@Map(target = \"${part}\", source = \"box.items\")",
                'View map(List<A> all, @Ambient Box box);')

        then:
        0 * _

        expect:
        verifyAll {
            graphs.any { it.contains("elem[$whole]") && it.contains('"convert(…) (') }
            !graphs.any { it.contains("elem[$whole]") && it.contains('"map(…) (') }
            graphs.any { it.contains("elem[$part]") && it.contains('"map(…) (') }
        }

        where:
        whole | part
        'xs'  | 'ys'
        'ys'  | 'xs'
    }

    def 'three nested lists need less than three times the operations of two nested lists'() {
        when:
        def two = operations('List<List<Integer>> map(List<List<String>> source);')
        def three = operations('List<List<List<Integer>>> map(List<List<List<String>>> source);')

        then:
        0 * _

        expect:
        two > 0
        three < 3 * two
    }

    // Each list can be null here, so its elements are mapped in the null-safe mapping, and not also directly.
    def 'with percolate.nullness.default=nullable, each nested list adds a part and does not double the operations'() {
        when:
        def counts = [
                'List<List<Integer>> map(List<List<String>> source);',
                'List<List<List<Integer>>> map(List<List<List<String>>> source);',
                'List<List<List<List<Integer>>>> map(List<List<List<List<String>>>> source);',
        ].collect { operations(it, ['-Apercolate.nullness.default=nullable'], '') }

        then:
        0 * _

        expect:
        counts[0] > 0
        counts[2] - counts[1] < 2 * (counts[1] - counts[0])
    }

    // The number of operations in the complete graph. The debug output draws each one as a box, in the file of its scope.
    private static int operations(final String method, final List<String> options = [], final String mark = NULL_MARKED) {
        graphs(options, mapper(mark, 'default Integer conv(String text) { return 1; }', method))
                *.count('shape="box"').sum() as int
    }

    private static List<String> elementGraphs(final String... members) {
        graphs([], mapper(members)).findAll { it.contains('::elem[') }
    }

    // The debug output of the complete graph, one text for each scope.
    private static List<String> graphs(final List<String> options, final JavaFileObject mapper) {
        PercolateCompiler.compileWith(['-Apercolate.debug.graphs=true', *options], TYPES, mapper).generatedFiles()
                .findAll { it.name.endsWith('.full.dot') }
                *.getCharContent(true)*.toString()
    }

    private static JavaFileObject mapper(final String... members) {
        mapper(NULL_MARKED, members)
    }

    private static JavaFileObject mapper(final String mark, final String... members) {
        def lines = [
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Ambient;',
                'import io.github.joke.percolate.Map;',
                'import java.util.List;',
                'import org.jspecify.annotations.Nullable;',
                mark,
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}']
        PercolateCompiler.source('examples.M', lines as String[])
    }

    private static Compilation compile(final String... members) {
        PercolateCompiler.compile(TYPES, mapper(members))
    }
}
