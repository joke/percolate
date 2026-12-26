package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * A binding that names its method with {@code using}: the method always gives the value. The source is converted before
 * the call and the result after it, and null, the default and containers apply to the argument.
 */
@Tag('integration')
class NamedMethodMatrixSpec extends Specification {

    private static final String UPPER = 'default String upper(String s) { return s.toUpperCase(); }'
    private static final String TWO = 'default String a(UUID u) { return "a"; } default String b(UUID u) { return "b"; }'
    private static final String TEXTS = 'default String text(UUID u) { return "uuid"; } ' +
            'default String text(Integer i) { return "integer"; }'
    private static final String SUPERS = 'default String text(Number n) { return "number"; } ' +
            'default String text(Object o) { return "object"; }'
    private static final String LENGTH = 'default int length(String s) { return s.length(); }'
    private static final String SHOW = 'default String show(Long l) { return "long " + l; }'
    private static final String SHOW_C = 'default C show(C c) { return new C("shown " + c.id); } ' +
            Vocabulary.CONVERSION
    private static final String NAMES = 'default List<String> names(List<A> a) { ' +
            'return a.stream().map(Object::toString).collect(Collectors.toList()); }'
    private static final String NAME = 'default String name(A a) { return a.toString(); }'
    private static final String FIRST = 'default A first(List<A> a) { return a.get(0); }'
    private static final String ACCEPTING = 'default String orNone(@Nullable String s) { return s == null ? "none" : s; }'
    private static final String MAYBE = 'default @Nullable String maybe(String s) { return s.isEmpty() ? null : s + "!"; }'
    private static final String OPTIONAL = 'default String all(Optional<String> s) { return "all " + s; }'
    private static final String KEEP = 'default String kind(List<A> a) { return a.getClass().getSimpleName(); }'
    private static final String LIST = 'new ArrayList<>(List.of(new A(1)))'
    private static final String ID = 'UUID.fromString("00000000-0000-0000-0000-000000000001")'
    private static final String OVER = 'default String over(UUID u) { return "u"; } default int over(Integer i) { return i; }'
    private static final String NEAR = 'default String near(Long l) { return "long"; } ' +
            'default String near(UUID u) { return "uuid"; }'
    private static final String EITHER = 'default String near(Long l) { return "long"; } ' +
            'default String near(String s) { return "string"; }'
    private static final String MAYBE_EMPTY = 'default Optional<String> wrapped(String s) { return Optional.of(s + "?"); }'
    private static final String NOTHING = 'default @Nullable String nothing(String s) { return null; }'
    private static final String PREFERRED = 'default String box(Object o) { return "object"; } default String box(long l) { return "long"; }'
    private static final String UNRELATED = 'default String both(java.io.Serializable s) { return "s"; } ' +
            'default String both(Comparable<?> c) { return "c"; }'

    def '#source to #target using #using gives #expected'() {
        expect:
        run(source, target, using, methods, argument) == expected

        where:
        source                       | target                       | using    | methods   | argument                        |  expected
        'String'                     | 'String'                     | 'upper'  | UPPER     | '"x"'                           |  'X'
        'UUID'                       | 'String'                     | 'b'      | TWO       | ID                              |  'b'
        'UUID'                       | 'String'                     | 'text'   | TEXTS     | ID                              |  'uuid'
        'Integer'                    | 'String'                     | 'text'   | TEXTS     | '1'                             |  'integer'
        'Integer'                    | 'String'                     | 'text'   | SUPERS    | '1'                             |  'number'
        'String'                     | 'Long'                       | 'length' | LENGTH    | '"abc"'                         |  '3'
        'int'                        | 'String'                     | 'show'   | SHOW      | '2'                             |  'long 2'
        'Integer'                    | 'String'                     | 'show'   | SHOW      | '2'                             |  'long 2'
        'A'                          | 'C'                          | 'show'   | SHOW_C    | 'new A(1)'                      |  'Cshown 1'
        'A'                          | 'List<C>'                    | 'show'   | SHOW_C    | 'new A(1)'                      |  '[Cshown 1]'
        'UUID'                       | 'Optional<String>'           | 'b'      | TWO       | ID                              |  'Optional[b]'
        'List<A>'                    | 'List<String>'               | 'names'  | NAMES     | 'List.of(new A(1))'             |  '[A1]'
        'Set<A>'                     | 'List<String>'               | 'names'  | NAMES     | 'Set.of(new A(1))'              |  '[A1]'
        'List<A>'                    | 'List<String>'               | 'name'   | NAME      | 'List.of(new A(1))'             |  REFUSED
        'List<A>'                    | 'A'                          | 'first'  | FIRST     | 'List.of(new A(1))'             |  'A1'
        'List<A>'                    | 'String'                     | 'kind'   | KEEP      | LIST                            |  'ArrayList'
        '@Nullable List<A>'          | '@Nullable String'           | 'kind'   | KEEP      | LIST                            |  'ArrayList'
        'UUID'                       | 'String'                     | 'over'   | OVER      | ID                              |  'u'
        'Integer'                    | 'String'                     | 'near'   | NEAR      | '1'                             |  'long'
        'Integer'                    | 'String'                     | 'near'   | EITHER    | '1'                             |  REFUSED
        'Integer'                    | 'String'                     | 'both'   | UNRELATED | '1'                             |  REFUSED
        '@Nullable String'           | '@Nullable String'           | 'upper'  | UPPER     | '"x"'                           |  'X'
        '@Nullable String'           | '@Nullable String'           | 'upper'  | UPPER     | 'null'                          |  'null'
        '@Nullable String'           | 'String'                     | 'upper'  | UPPER     | '"x"'                           |  REFUSED
        '@Nullable String'           | 'Optional<String>'           | 'upper'  | UPPER     | '"x"'                           |  'Optional[X]'
        '@Nullable String'           | 'Optional<String>'           | 'upper'  | UPPER     | 'null'                          |  'Optional.empty'
        'Optional<String>'           | 'Optional<String>'           | 'upper'  | UPPER     | 'Optional.of("x")'              |  'Optional[X]'
        'Optional<String>'           | 'Optional<String>'           | 'upper'  | UPPER     | 'Optional.empty()'              |  'Optional.empty'
        'Optional<String>'           | '@Nullable String'           | 'upper'  | UPPER     | 'Optional.empty()'              |  'null'
        'Optional<String>'           | 'String'                     | 'upper'  | UPPER     | 'Optional.of("x")'              |  REFUSED
        'Optional<String>'           | 'String'                     | 'all'    | OPTIONAL  | 'Optional.empty()'              |  'all Optional.empty'
        '@Nullable String'           | 'String'                     | 'orNone' | ACCEPTING | 'null'                          |  'none'
        '@Nullable String'           | '@Nullable String'           | 'orNone' | ACCEPTING | 'null'                          |  'none'
        '@Nullable String'           | '@Nullable String'           | 'maybe'  | MAYBE     | '""'                            |  'null'
        '@Nullable String'           | '@Nullable String'           | 'maybe'  | MAYBE     | '"x"'                           |  'x!'
        'String'                     | '@Nullable String'           | 'maybe'  | MAYBE     | '""'                            |  'null'
        'String'                     | 'String'                     | 'maybe'  | MAYBE     | '"x"'                           |  REFUSED
        'int'                        | 'String'                     | 'box'     | PREFERRED   | '1'                             |  'long'
        '@Nullable String'           | 'Optional<String>'           | 'wrapped' | MAYBE_EMPTY | '"x"'                           |  'Optional[x?]'
        '@Nullable String'           | 'Optional<String>'           | 'wrapped' | MAYBE_EMPTY | 'null'                          |  'Optional.empty'
        '@Nullable String'           | 'Optional<String>'           | 'nothing' | NOTHING     | '"x"'                           |  'Optional.empty'
        '@Nullable String'           | 'Optional<String>'           | 'nothing' | NOTHING     | 'null'                          |  'Optional.empty'
    }

    def 'a default for #source with using #using and #argument gives #expected'() {
        expect:
        run(source, target, using, methods, argument, ', defaultValue = "d"') == expected

        where:
        source             | target             | using    | methods   | argument           |  expected
        '@Nullable String' | 'String'           | 'upper'  | UPPER     | '"x"'              |  'X'
        '@Nullable String' | 'String'           | 'upper'  | UPPER     | 'null'             |  'D'
        '@Nullable String' | '@Nullable String' | 'upper'  | UPPER     | 'null'             |  'D'
        '@Nullable String' | 'String'           | 'orNone' | ACCEPTING | 'null'             |  'd'
        'Optional<String>' | 'String'           | 'upper'  | UPPER     | 'Optional.empty()' |  'D'
        '@Nullable String' | 'Long'             | 'length' | LENGTH    | 'null'             |  '1'
        'String'           | 'String'           | 'upper'  | UPPER     | '"x"'              |  'X'
    }

    def 'a binding without using keeps the usual selection'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v", source = "a.v", using = "upper") ' +
                '@Map(target = "w", source = "a.v") T map(S a); ' + UPPER + ' }'
        def from = 'public class S { public String getV() { return "x"; } }'
        def to = 'public class T { final String v; final String w; public T(String v, String w) { this.v = v; this.w = w; } ' +
                'public String toString() { return v + w; } }'

        expect:
        new MapperRunner().run([mapper, from, to], 'map', 'new S()') == 'Xx'
    }

    def 'using on the return value gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(source = \"a\", using = \"upper\") String map(String a); ${UPPER} }"

        expect:
        new MapperRunner().run([mapper], 'map', '"x"') == 'X'
    }

    private static String run(String source, String target, String using, String methods, String argument, String more = '') {
        def binding = "@Map(target = \"v\", source = \"a.v\", using = \"${using}\"${more})"
        def mapper = "@Mapper public interface TheMapper { ${binding} T map(S a); ${methods} }"
        def from = "public class S { final ${source} v; public S(${source} v) { this.v = v; } public ${source} getV() { return v; } }"
        def to = "public class T { final ${target} v; public T(${target} v) { this.v = v; } public String toString() { return String.valueOf(v); } }"
        new MapperRunner().run([mapper, from, to, Vocabulary.A, Vocabulary.C], 'map', "new S(${argument})")
    }
}
