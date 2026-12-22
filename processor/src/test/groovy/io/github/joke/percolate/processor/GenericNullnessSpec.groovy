package io.github.joke.percolate.processor

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A method position of a generic base type is nullable by its declaration or by its type argument. A nullable source
 * that feeds a non-null position is guarded with {@code requireNonNull}, which shows what the processor read.
 */
@Tag('integration')
class GenericNullnessSpec extends Specification {

    def 'the return position is #nullness when the declaration is "#declared" and the type argument is "#argument"'() {
        when:
        Compilation compilation = compile("${declared} R map(A value);",
                "@Nullable String, ${argument} String")

        then:
        0 * _

        expect:
        compilation.errors().empty
        sourceOf(compilation).contains('requireNonNull') == guarded

        where:
        declared    | argument    | guarded | nullness
        '@Nullable' | ''          | false   | 'nullable'
        ''          | '@Nullable' | false   | 'nullable'
        ''          | ''          | true    | 'non-null'
    }

    def 'the parameter position is #nullness when the declaration is "#declared" and the type argument is "#argument"'() {
        when:
        Compilation compilation = compile("R map(${declared} A value);",
                "${argument} String, String")

        then:
        0 * _

        expect:
        compilation.errors().empty
        sourceOf(compilation).contains('requireNonNull') == guarded

        where:
        declared    | argument    | guarded | nullness
        '@Nullable' | ''          | true    | 'nullable'
        ''          | '@Nullable' | true    | 'nullable'
        ''          | ''          | false   | 'non-null'
    }

    private static Compilation compile(String method, String typeArguments) {
        def base = PercolateCompiler.source(
                'examples.Base',
                'package examples;',
                'import org.jspecify.annotations.NullMarked;',
                'import org.jspecify.annotations.Nullable;',
                '@NullMarked',
                'public interface Base<A, R> {',
                "    ${method}",
                '}')
        def mapper = PercolateCompiler.source(
                'examples.TextMapper',
                'package examples;',
                'import org.jspecify.annotations.Nullable;',
                '@io.github.joke.percolate.Mapper',
                "public interface TextMapper extends Base<${typeArguments}> {}")
        PercolateCompiler.compile(base, mapper)
    }

    private static String sourceOf(Compilation compilation) {
        compilation.generatedSourceFile('examples.TextMapperImpl').get().getCharContent(true)
    }
}
