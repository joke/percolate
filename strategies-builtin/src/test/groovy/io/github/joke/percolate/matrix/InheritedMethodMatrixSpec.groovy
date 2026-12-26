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
