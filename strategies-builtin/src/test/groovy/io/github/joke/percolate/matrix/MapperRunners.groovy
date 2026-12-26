package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner

/** The types and mappers of the rows for texts and numbers. */
final class MapperRunners {

    private static final List<String> TYPES = [
            Vocabulary.A,
            'public enum Status { ACTIVE, CLOSED; @Override public String toString() { return "status " + name(); } }',
            'public enum Other { CLOSED }',
            'public class Money { final String text; public Money(String text) { this.text = text; } public String toString() { return text; } }',
            'public class Name { final String value; public Name(String value) { this.value = value; } }',
            'public class Cents { final int value; public Cents(int value) { this.value = value; } }',
    ]

    private MapperRunners() {}

    /** The outcome of the method {@code map} of a mapper with {@code methods}. */
    static String map(String methods, String argument) {
        new MapperRunner().run(["@Mapper public interface TheMapper { ${methods} }".toString()] + TYPES, 'map', argument)
    }

    /** The same pair of types as one property of an object, whose text is the outcome. */
    static String mapProperty(String source, String target, String argument, String members) {
        def binding = "@Map(target = \"v\", source = \"a.v\"${members ? ", ${members}" : ''})"
        def mapper = "@Mapper public interface TheMapper { ${binding} T map(S a); }".toString()
        def from = "public class S { final ${source} v; public S(${source} v) { this.v = v; } public ${source} getV() { return v; } }"
        def to = "public class T { final ${target} v; public T(${target} v) { this.v = v; } public String toString() { return String.valueOf(v); } }"
        new MapperRunner().run([mapper, from.toString(), to.toString()] + TYPES, 'map', "new S(${argument})")
    }
}
