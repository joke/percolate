package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Vocabulary.A
import static io.github.joke.percolate.matrix.Vocabulary.C
import static io.github.joke.percolate.matrix.Vocabulary.CONVERSION

/**
 * One pair of types at each place that can hold it. The place must not change the converted value. A primitive type
 * cannot be the element of a list or the content of an {@code Optional}, so those rows are not in the product.
 * The column {@code todayAt} names the places where percolate behaves differently today.
 */
@Tag('integration')
class PlaceMatrixSpec extends Specification {

    private static final List<String> DECLARATIONS = [
            A,
            C,
            'public enum Kind { ONE }',
            'public enum Other { ONE }',
    ]

    // An enum without a declared method crashes the generator wherever it is a property.
    private static final Map<String, String> CRASHES_AS_PROPERTY = [
            'constructor property': MapperRunner.CRASH,
            'setter property'     : MapperRunner.CRASH,
            'nested property'     : MapperRunner.CRASH,
    ]

    def '#source to #target as #place gives #expected#difference'() {
        expect:
        run(source, target, argument, place) == (today ?: expected)

        where:
        source    | target          | argument            | value                  | todayAt
        'Integer' | 'Long'          | '1'                 | '1' | [:]
        'int'     | 'long'          | '1'                 | '1' | [:]
        'Instant' | 'ZonedDateTime' | 'Instant.EPOCH'     | '1970-01-01T00:00Z' | [:]
        'A'       | 'C'             | 'new A(1)'          | 'C1' | [:]
        'List<A>' | 'List<C>'       | 'List.of(new A(1))' | '[C1]' | [:]
        'Kind'    | 'Other'         | 'Kind.ONE'          | 'ONE' | CRASHES_AS_PROPERTY

        combined:
        place << ['return value', 'constructor property', 'setter property', 'nested property', 'list element', 'content of an Optional']

        expected = wrapped(value, place)
        today = todayAt[place]
        difference = today ? ", today ${today}" : ''

        filter:
        !(source == 'int' && place in ['list element', 'content of an Optional'])
    }

    private static String wrapped(String value, String place) {
        switch (place) {
            case 'list element':
                return "[${value}]"
            case 'content of an Optional':
                return "Optional[${value}]"
            default:
                return value
        }
    }

    private static String run(String source, String target, String argument, String place) {
        switch (place) {
            case 'return value':
                return compile("${target} map(${source} a);", [], argument)
            case 'list element':
                return compile("List<${target}> map(List<${source}> a);", [], "List.of(${argument})")
            case 'content of an Optional':
                return compile("Optional<${target}> map(Optional<${source}> a);", [], "Optional.of(${argument})")
            case 'constructor property':
                return compile(
                        '@Map(target = "v", source = "a.v") T map(S a);',
                        [from(source), constructed(target)],
                        "new S(${argument})")
            case 'setter property':
                return compile(
                        '@Map(target = "v", source = "a.v") T map(S a);',
                        [from(source), set(target)],
                        "new S(${argument})")
            default:
                return compile(
                        '@Map(target = "inner.v", source = "a.inner.v") Outer map(Holder a);',
                        [
                                from(source),
                                constructed(target),
                                'public class Holder { final S inner; public Holder(S inner) { this.inner = inner; } public S getInner() { return inner; } }',
                                'public class Outer { final T inner; public Outer(T inner) { this.inner = inner; } public String toString() { return inner.toString(); } }',
                        ],
                        "new Holder(new S(${argument}))")
        }
    }

    private static String compile(String method, List<String> types, String argument) {
        def mapper = "@Mapper public interface TheMapper { ${method} ${CONVERSION} }"
        new MapperRunner().run([mapper] + DECLARATIONS + types, 'map', argument)
    }

    private static String from(String type) {
        "public class S { final ${type} v; public S(${type} v) { this.v = v; } public ${type} getV() { return v; } }"
    }

    private static String constructed(String type) {
        "public class T { final ${type} v; public T(${type} v) { this.v = v; } public String toString() { return String.valueOf(v); } }"
    }

    private static String set(String type) {
        "public class T { ${type} v; public void setV(${type} v) { this.v = v; } public String toString() { return String.valueOf(v); } }"
    }
}
