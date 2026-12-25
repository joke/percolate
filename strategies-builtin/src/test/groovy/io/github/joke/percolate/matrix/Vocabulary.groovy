package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner

/**
 * The types and arguments that the rows of the behaviour matrix share. An {@code A} is converted to a {@code C} with
 * the same label, so the text of a result shows which source element gave which target element.
 */
final class Vocabulary {

    static final String A =
            'public class A { final int id; public A(int id) { this.id = id; } public String toString() { return "A" + id; } }'
    static final String C =
            'public class C { final String id; public C(String id) { this.id = id; } public String toString() { return "C" + id; } }'
    static final String CONVERSION = 'default C c(A a) { return new C("" + a.id); }'

    static final String ONE = 'new A(1)'
    static final String FLAT = 'List.of(new A(1), new A(2))'
    static final String NESTED = 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'

    private Vocabulary() {}

    static String run(String source, String target, String more, String argument) {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); ${CONVERSION} ${more} }"
        new MapperRunner().run([mapper, A, C], 'map', argument)
    }

    /** The same pair of types as one property of an object, so that the result is the text of that property. */
    static String runProperty(String source, String target, String argument, String members = '', String methods = '') {
        def binding = "@Map(target = \"v\", source = \"a.v\"${members ? ", ${members}" : ''})"
        def mapper = "@Mapper public interface TheMapper { ${binding} T map(S a); ${CONVERSION} ${methods} }"
        def from = "public class S { final ${source} v; public S(${source} v) { this.v = v; } public ${source} getV() { return v; } }"
        def to = "public class T { final ${target} v; public T(${target} v) { this.v = v; } public String toString() { return String.valueOf(v); } }"
        new MapperRunner().run([mapper, from, to, A, C], 'map', "new S(${argument})")
    }
}
