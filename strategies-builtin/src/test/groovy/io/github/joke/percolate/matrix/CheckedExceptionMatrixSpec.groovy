package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * A method with a checked exception is called only where the generated code compiles; else the mapper is refused.
 */
@Tag('integration')
class CheckedExceptionMatrixSpec extends Specification {

    private static final String THROWING =
            'default String conv(Integer a) throws java.io.IOException { return "" + a; }'

    def '#method with a conversion that throws gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { ${method} ${THROWING} }"

        expect:
        new MapperRunner().run([mapper], 'run', '') == expected

        where:
        method                                                                                                   | expected
        'String map(Integer a) throws java.io.IOException; default String run() throws java.io.IOException { return map(1); }' | '1'
        'String map(Integer a) throws Exception; default String run() throws Exception { return map(1); }'        | '1'
        'String map(Integer a); default String run() { return map(1); }'                                          | REFUSED
        'List<String> map(List<Integer> a) throws java.io.IOException; default String run() { return ""; }'      | REFUSED
        'Optional<String> map(Optional<Integer> a) throws java.io.IOException; default String run() { return ""; }' | REFUSED
    }

    def 'a refusal names the method, the exception and the place: #place'() {
        def compilation = PercolateCompiler.compile(PercolateCompiler.source(
                'examples.M',
                'package examples;',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                "    ${method};",
                '    default String conv(Integer a) throws java.io.IOException { return "" + a; }',
                '}'))

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [message]

        where:
        place         | method                                   | message
        'at the root' | 'String map(Integer a)'                  | "map(java.lang.Integer): 'conv(java.lang.Integer)' declares the checked exception java.io.IOException, which map(java.lang.Integer) does not declare. Catch the exception inside of the method, or declare it on map"
        'in a lambda' | 'java.util.List<String> map(java.util.List<Integer> a)' | "map(java.util.List<java.lang.Integer>): 'conv(java.lang.Integer)' declares the checked exception java.io.IOException, and the generated code calls it in a lambda, which cannot throw it. Catch the exception inside of the method"
    }

    def 'at a property, and for a default text that is converted in a lambda'() {
        def property = '@Mapper public interface TheMapper { @Map(target = "v", source = "in.v") Out map(In in); ' +
                THROWING + ' }'
        def fallback = '@Mapper public interface TheMapper { ' +
                '@Map(target = "v", source = "in.v", defaultValue = "x") Sum map(In in) throws java.io.IOException; ' +
                'default Money parse(String text) throws java.io.IOException { return new Money(); } ' +
                'default Money of(Integer a) { return new Money(); } }'
        def in_ = 'public class In { public Integer getV() { return 1; } }'
        def out = 'public class Out { public Out(String v) { } }'
        def sum = 'public class Sum { public Sum(Money v) { } }'
        def money = 'public class Money { }'

        expect:
        new MapperRunner().run([property, in_, out], 'map', 'new In()') == REFUSED
        new MapperRunner().run([fallback, in_, sum, money], 'map', 'new In()') == REFUSED
    }
}
