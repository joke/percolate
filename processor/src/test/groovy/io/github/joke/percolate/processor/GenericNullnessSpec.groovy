package io.github.joke.percolate.processor

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A method position of a generic base type is nullable by its declaration or by its type argument. A nullable source
 * for a non-null position is an error, which shows what the processor read.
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
        compilation.errors().any { it.getMessage(null).contains('can be null') } == contradiction
        compilation.errors().empty != contradiction

        where:
        declared    | argument    | contradiction | nullness
        '@Nullable' | ''          | false         | 'nullable'
        ''          | '@Nullable' | false         | 'nullable'
        ''          | ''          | true          | 'non-null'
        '@NonNull'  | '@Nullable' | true          | 'non-null'
    }

    def 'the parameter position is #nullness when the declaration is "#declared" and the type argument is "#argument"'() {
        when:
        Compilation compilation = compile("R map(${declared} A value);",
                "${argument} String, String")

        then:
        0 * _

        expect:
        compilation.errors().any { it.getMessage(null).contains('can be null') } == contradiction
        compilation.errors().empty != contradiction

        where:
        declared    | argument    | contradiction | nullness
        '@Nullable' | ''          | true          | 'nullable'
        ''          | '@Nullable' | true          | 'nullable'
        ''          | ''          | false         | 'non-null'
        '@NonNull'  | '@Nullable' | false         | 'non-null'
    }

    private static Compilation compile(String method, String typeArguments) {
        def base = PercolateCompiler.source(
                'examples.Base',
                'package examples;',
                'import org.jspecify.annotations.NonNull;',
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
}
