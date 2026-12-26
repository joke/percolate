package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * Each form of construction with all properties, with a forgotten property and with {@code @Unset}. The class decides
 * how it is built: {@code b} has a default of its own where the form permits one.
 */
@Tag('integration')
class ConstructionMatrixSpec extends Specification {

    private static final String FIELDS = 'String a = "-"; String b = "-"; '
    private static final String TEXT = 'public String toString() { return a + "," + b; } '

    private static final List<String> TYPES = [
            'public class Src { public String getA() { return "1"; } public String getB() { return "2"; } ' +
                    'public String getC() { return "3"; } }',
            'public record Rec(String a, String b) { public String toString() { return a + "," + b; } }',
            'public record Rec2(String a, String b) { public Rec2(String a) { this(a, "d"); } ' +
                    'public String toString() { return a + "," + b; } }',
            "public class OneCtor { final String a; final String b; public OneCtor(String a, String b) { this.a = a; this.b = b; } ${TEXT}}",
            "public class TwoCtors { final String a; final String b; public TwoCtors(String a) { this(a, \"d\"); } " +
                    "public TwoCtors(String a, String b) { this.a = a; this.b = b; } ${TEXT}}",
            "public class Mixed { final String a; String b = \"-\"; public Mixed(String a) { this.a = a; } " +
                    "public void setB(String b) { this.b = b; } ${TEXT}}",
            "public class Bean { ${FIELDS}public void setA(String a) { this.a = a; } public void setB(String b) { this.b = b; } ${TEXT}}",
            "public class Chained { ${FIELDS}public Chained setA(String a) { this.a = a; return this; } " +
                    "public Chained setB(String b) { this.b = b; return this; } ${TEXT}}",
            builderType('Fluent', 'builder', '', 'Fluent(String a, String b)'),
            builderType('Proto', 'newBuilder', 'set', 'Proto(String a, String b)'),
            builderType('With', 'builder', 'with', 'With(String a, String b)'),
            "public class Side { final String a; final String b; Side(String a, String b) { this.a = a; this.b = b; } ${TEXT}}",
            "public class SideBuilder { ${FIELDS}public SideBuilder a(String a) { this.a = a; return this; } " +
                    'public SideBuilder b(String b) { this.b = b; return this; } public Side build() { return new Side(a, b); } }',
            "public class Lomboked { final String a; final String b; Lomboked(String a, String b) { this.a = a; this.b = b; } " +
                    'public static Builder builder() { return new Builder(); } ' +
                    "public static class Builder { ${FIELDS}public Builder a(String a) { this.a = a; return this; } " +
                    'public Builder b(String b) { this.b = b; return this; } public Lomboked build() { return new Lomboked(a, b); } } ' +
                    "${TEXT}}",
            'public interface Face { static Builder builder() { return new Builder(); } ' +
                    "class Builder { ${FIELDS}public Builder a(String a) { this.a = a; return this; } " +
                    'public Builder b(String b) { this.b = b; return this; } public Face build() { ' +
                    'String text = a + "," + b; return new Face() { public String toString() { return text; } }; } } }',
    ]

    def 'all properties of #type give #expected'() {
        expect:
        run(type, '@Map(target = "a", source = "s.a") @Map(target = "b", source = "s.b")') == expected

        where:
        type       || expected
        'Rec'      || '1,2'
        'Rec2'     || '1,2'
        'OneCtor'  || '1,2'
        'TwoCtors' || REFUSED
        'Mixed'    || '1,2'
        'Bean'     || '1,2'
        'Chained'  || '1,2'
        'Fluent'   || '1,2'
        'Proto'    || '1,2'
        'With'     || '1,2'
        'Side'     || '1,2'
        'Lomboked' || '1,2'
        'Face'     || '1,2'
    }

    def 'a forgotten property of #type gives #expected'() {
        expect:
        run(type, '@Map(target = "a", source = "s.a")') == expected

        where:
        type       || expected
        'Rec'      || REFUSED
        'Rec2'     || REFUSED
        'OneCtor'  || REFUSED
        'TwoCtors' || REFUSED
        'Mixed'    || REFUSED
        'Bean'     || REFUSED
        'Chained'  || REFUSED
        'Fluent'   || REFUSED
        'Proto'    || REFUSED
        'With'     || REFUSED
        'Side'     || REFUSED
        'Lomboked' || REFUSED
        'Face'     || REFUSED
    }

    def 'an unset b of #type gives #expected'() {
        expect:
        run(type, '@Map(target = "a", source = "s.a") @Unset("b")') == expected

        where:
        type       || expected
        'Rec'      || REFUSED
        'Rec2'     || REFUSED
        'OneCtor'  || REFUSED
        'TwoCtors' || REFUSED
        'Mixed'    || '1,-'
        'Bean'     || '1,-'
        'Chained'  || '1,-'
        'Fluent'   || '1,-'
        'Proto'    || '1,-'
        'With'     || '1,-'
        'Side'     || '1,-'
        'Lomboked' || '1,-'
        'Face'     || '1,-'
    }

    private static String run(String type, String declarations) {
        def mapper = "@Mapper public interface TheMapper { ${declarations} ${type} map(Src s); }"
        new MapperRunner().run([mapper] + TYPES, 'map', 'new Src()')
    }

    private static String builderType(String name, String entry, String prefix, String constructor) {
        def a = prefix ? "${prefix}A" : 'a'
        def b = prefix ? "${prefix}B" : 'b'
        "public class ${name} { final String a; final String b; ${constructor} { this.a = a; this.b = b; } " +
                "public static Builder ${entry}() { return new Builder(); } " +
                "public static class Builder { ${FIELDS}public Builder ${a}(String a) { this.a = a; return this; } " +
                "public Builder ${b}(String b) { this.b = b; return this; } public ${name} build() { return new ${name}(a, b); } } " +
                "${TEXT}}"
    }
}
