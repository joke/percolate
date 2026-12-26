package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/**
 * One method that two super-interfaces declare is one method of the mapper.
 */
@Tag('integration')
class InheritedMethodMatrixSpec extends Specification {

    def 'a method that two interfaces declare with #declarations is implemented once'() {
        def mapper = '@Mapper public interface TheMapper extends First, Second {' +
                ' default String text(@Nullable Integer i) { return "n" + i; } }'

        expect:
        new MapperRunner().run(
                [mapper,
                 "public interface First { ${first} map(${firstParameter} i); }",
                 "public interface Second { ${second} map(${secondParameter} i); }"],
                'map', '1') == 'n1'

        where:
        declarations                  | first              | second             | firstParameter      | secondParameter
        'one return type'             | 'String'           | 'String'           | 'Integer'           | 'Integer'
        'a return type below another' | 'CharSequence'     | 'String'           | 'Integer'           | 'Integer'
        'a return type above another' | 'String'           | 'CharSequence'     | 'Integer'           | 'Integer'
        'a nullable result in one'    | '@Nullable String' | 'String'           | 'Integer'           | 'Integer'
        'a nullable parameter in one' | 'String'           | 'String'           | '@Nullable Integer' | 'Integer'
    }

    // The implementation throws only what each declaration lets it throw.
    def 'of two declarations, the one that throws less is implemented: #first, #second'() {
        def mapper = '@Mapper public interface TheMapper extends First, Second {' +
                ' default String text(Integer i) { return "n" + i; }' +
                ' default String call() throws Exception { return map(1); } }'

        expect:
        new MapperRunner().run(
                [mapper,
                 "public interface First { String map(Integer i) ${first}; }",
                 "public interface Second { String map(Integer i) ${second}; }"],
                'call', '') == expected

        where:
        first                        | second                            | expected
        'throws java.io.IOException' | ''                                | 'n1'
        ''                           | 'throws java.io.IOException'      | 'n1'
        'throws Exception'           | 'throws java.io.IOException'      | 'n1'
        'throws java.io.IOException' | 'throws InterruptedException'     | MapperRunner.REFUSED
    }

    // Percolate reads the annotations of one declaration, so it does not choose between different ones.
    def 'declarations with different annotations of percolate are refused: #second'() {
        expect:
        new MapperRunner().run(
                ['@Mapper public interface TheMapper extends First, Second { }',
                 'public interface First { @Map(target = "name", source = "box.name") Named map(Box box); }',
                 "public interface Second { ${second} Named map(Box box); }",
                 'public class Box { public String getName() { return "x"; } public String getTitle() { return "t"; } }',
                 'public class Named { private final String name; public Named(String name) { this.name = name; }' +
                         ' public String toString() { return name; } }'],
                'map', 'new Box()') == MapperRunner.REFUSED

        where:
        second << ['', '@Map(target = "name", source = "box.title")']
    }

    def 'a raw result does not satisfy a parameterised one'() {
        def mapper = '@Mapper public interface TheMapper extends First, Second {' +
                ' default String text(Integer i) { return "n" + i; } }'
        def compiler = { sources ->
            io.github.joke.percolate.test.PercolateCompiler.compileWith(
                    ['-Xlint:unchecked', '-Werror'], sources as javax.tools.JavaFileObject[])
        }

        expect:
        new MapperRunner(compiler).run(
                [mapper,
                 'public interface First { List map(Integer i); }',
                 'public interface Second { List<String> map(Integer i); }'],
                'map', '1') == '[n1]'
    }

    // No one declaration satisfies both, so percolate cannot choose.
    def 'nullness that no declaration satisfies is refused'() {
        def mapper = '@Mapper public interface TheMapper extends First, Second {' +
                ' default String text(Integer i) { return "n" + i; } }'

        expect:
        new MapperRunner().run(
                [mapper,
                 'public interface First { String map(Integer i); }',
                 'public interface Second { @Nullable String map(@Nullable Integer i); }'],
                'map', '1') == MapperRunner.REFUSED
    }

    // The two abstract methods are one method, so a call of it is not ambiguous.
    def 'a method that two interfaces declare is one conversion for the elements'() {
        def mapper = '@Mapper public interface TheMapper extends First, Second {' +
                ' List<Named> all(List<Box> boxes); }'

        expect:
        new MapperRunner().run(
                [mapper,
                 'public interface First { @Map(target = "name", source = "box.name") Named map(Box box); }',
                 'public interface Second { @Map(target = "name", source = "box.name") Named map(Box box); }',
                 'public class Box { public String getName() { return "x"; } }',
                 'public class Named { private final String name; public Named(String name) { this.name = name; }' +
                         ' public String toString() { return name; } }'],
                'all', 'List.of(new Box())') == '[x]'
    }
}
