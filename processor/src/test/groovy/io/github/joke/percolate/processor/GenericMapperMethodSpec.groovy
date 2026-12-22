package io.github.joke.percolate.processor

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/**
 * Abstract methods inherited from a generic base type are generated with the type arguments of the mapper.
 */
@Tag('integration')
class GenericMapperMethodSpec extends Specification {

    private static final JavaFileObject COLOR = PercolateCompiler.source(
            'examples.Color', 'package examples;', 'public enum Color { RED, GREEN }')

    private static final JavaFileObject COLOR_VIEW = PercolateCompiler.source(
            'examples.ColorView', 'package examples;', 'public enum ColorView { RED, GREEN }')

    private static final JavaFileObject SOURCE = PercolateCompiler.source(
            'examples.Source',
            'package examples;',
            'public class Source {',
            '    public String getName() { return "name"; }',
            '}')

    private static final JavaFileObject TARGET = PercolateCompiler.source(
            'examples.Target',
            'package examples;',
            'public class Target {',
            '    public Target(String name) {}',
            '}')

    def 'a mapper with only inherited generic methods generates what a declared method generates'() {
        def base = PercolateCompiler.source(
                'examples.BaseMapper',
                'package examples;',
                'public interface BaseMapper<I, O> { O map(I input); }')
        def inherited = PercolateCompiler.source(
                'examples.ColorMapper',
                'package examples;',
                '@io.github.joke.percolate.Mapper',
                'public interface ColorMapper extends BaseMapper<Color, ColorView> {}')
        def declared = PercolateCompiler.source(
                'examples.ColorMapper',
                'package examples;',
                '@io.github.joke.percolate.Mapper',
                'public interface ColorMapper {',
                '    ColorView map(Color input);',
                '}')

        when:
        Compilation generic = PercolateCompiler.compile(COLOR, COLOR_VIEW, base, inherited)
        Compilation plain = PercolateCompiler.compile(COLOR, COLOR_VIEW, declared)

        then:
        0 * _

        expect:
        generic.errors().empty
        sourceOf(generic, 'examples.ColorMapperImpl') == sourceOf(plain, 'examples.ColorMapperImpl')
    }

    def 'a generic abstract superclass is overridden with the resolved types'() {
        def base = PercolateCompiler.source(
                'examples.AbstractBase',
                'package examples;',
                'public abstract class AbstractBase<S, T> {',
                '    @io.github.joke.percolate.Map(target = "name", source = "source.name")',
                '    public abstract T map(S source);',
                '}')
        def mapper = PercolateCompiler.source(
                'examples.BeanMapper',
                'package examples;',
                '@io.github.joke.percolate.Mapper',
                'public abstract class BeanMapper extends AbstractBase<Source, Target> {}')

        when:
        Compilation compilation = PercolateCompiler.compile(SOURCE, TARGET, base, mapper)

        then:
        0 * _

        expect:
        compilation.errors().empty
        sourceOf(compilation, 'examples.BeanMapperImpl').contains('public Target map(Source source)')
    }

    def 'a generic method with two parameters and a generic exception declares the resolved signature'() {
        def base = PercolateCompiler.source(
                'examples.Combiner',
                'package examples;',
                'public interface Combiner<A, B, R, E extends Exception> {',
                '    @io.github.joke.percolate.Map(target = "name", source = "first.name")',
                '    R combine(A first, B second) throws E;',
                '}')
        def mapper = PercolateCompiler.source(
                'examples.BeanCombiner',
                'package examples;',
                '@io.github.joke.percolate.Mapper',
                'public interface BeanCombiner extends Combiner<Source, Color, Target, java.io.IOException> {}')

        when:
        Compilation compilation = PercolateCompiler.compile(SOURCE, TARGET, COLOR, base, mapper)

        then:
        0 * _

        expect:
        compilation.errors().empty
        sourceOf(compilation, 'examples.BeanCombinerImpl')
                .contains('public Target combine(Source first, Color second) throws IOException')
    }

    private static String sourceOf(Compilation compilation, String qualifiedName) {
        compilation.generatedSourceFile(qualifiedName).get().getCharContent(true)
    }
}
