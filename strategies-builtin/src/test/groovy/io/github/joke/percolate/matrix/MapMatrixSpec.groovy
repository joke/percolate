package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary
import static io.github.joke.percolate.matrix.Vocabulary.A
import static io.github.joke.percolate.matrix.Vocabulary.C
import static io.github.joke.percolate.matrix.Vocabulary.CONVERSION

/**
 * A map is mapped entry by entry. The generated code compiles for Java 11 with every warning of javac as an error.
 */
@Tag('integration')
class MapMatrixSpec extends Specification {

    private static final List<String> STRICT = ['--release', '11', '-Xlint:all,-processing', '-Werror']

    private static final String NAMES = 'public class Names<T> extends java.util.AbstractMap<String, T> {' +
            ' private final java.util.Map<String, T> entries = new LinkedHashMap<>();' +
            ' @Override public T put(String key, T value) { return entries.put(key, value); }' +
            ' @Override public Set<java.util.Map.Entry<String, T>> entrySet() { return entries.entrySet(); } }'

    private static final String FACTORY = 'public class Factory<T> extends java.util.AbstractMap<String, T> {' +
            ' private Factory() {}' +
            ' public static <T> Factory<T> create() { return new Factory<>(); }' +
            ' @Override public Set<java.util.Map.Entry<String, T>> entrySet() { return Set.of(); } }'

    private static final String BOUNDED = 'public class Bounded<T extends Number> extends java.util.HashMap<String, T> {' +
            ' private static final long serialVersionUID = 1L; }'

    private static final List<String> TYPES = [
            A,
            C,
            'public enum Color { RED, GREEN }',
            'public enum Paint { RED, GREEN }',
            NAMES,
            FACTORY,
            BOUNDED,
            'public class Bean { private String id; public void setId(String id) { this.id = id; }' +
                    ' public String getId() { return id; } public String toString() { return "Bean" + id; } }',
            'public class Dto { final String id; public Dto(String id) { this.id = id; }' +
                    ' public String getId() { return id; } }',
    ]

    private static final String AS = 'linked("y", new A(2), "x", new A(1))'

    // A map whose order is the one of the arguments, which Map.of does not keep.
    private static final String LINKED = 'default <K, V> java.util.Map<K, V> linked(K one, V first, K two, V second) {' +
            ' var map = new LinkedHashMap<K, V>(); map.put(one, first); map.put(two, second); return map; }'

    def '#source to #target of #argument gives #expected'() {
        expect:
        map("${target} map(${source} a);", argument) == expected

        where:
        source                               | target                               | argument | expected
        'java.util.Map<String, A>'           | 'java.util.Map<String, C>'           | 'new java.util.TreeMap<>(java.util.Map.of("x", new A(1), "y", new A(2)))' | '{x=C1, y=C2}'
        'java.util.Map<String, Integer>'     | 'java.util.Map<Integer, Integer>'    | 'java.util.Map.of("7", 3)' | '{7=3}'
        'java.util.Map<java.util.UUID, A>'   | 'java.util.Map<String, C>'           | 'java.util.Map.of(new java.util.UUID(0, 1), new A(1))' | '{00000000-0000-0000-0000-000000000001=C1}'
        'java.util.Map<String, A>'           | 'java.util.Map<String, C>'           | 'java.util.Map.of()' | '{}'
        'java.util.HashMap<String, A>'       | 'java.util.LinkedHashMap<String, A>' | 'new java.util.HashMap<>(java.util.Map.of("x", new A(1)))' | '{x=A1}'
        'java.util.TreeMap<String, A>'       | 'java.util.Map<String, C>'           | 'new java.util.TreeMap<>(java.util.Map.of("y", new A(2), "x", new A(1)))' | '{x=C1, y=C2}'
        'Names<A>'                           | 'java.util.Map<String, C>'           | 'new Names<A>() {{ put("x", new A(1)); }}' | '{x=C1}'
        'java.util.Map<String, List<A>>'     | 'java.util.Map<String, List<C>>'     | 'java.util.Map.of("x", List.of(new A(1)))' | '{x=[C1]}'
        'java.util.Map<String, java.util.Map<String, A>>' | 'java.util.Map<String, java.util.Map<String, C>>' | 'java.util.Map.of("x", java.util.Map.of("y", new A(1)))' | '{x={y=C1}}'
        'java.util.Map<java.util.Map<String, A>, A>' | 'java.util.Map<java.util.Map<String, C>, C>' | 'java.util.Map.of(java.util.Map.of("y", new A(1)), new A(2))' | '{{y=C1}=C2}'
        'java.util.Map<Color, String>'       | 'java.util.Map<String, Paint>'       | 'java.util.Map.of(Color.RED, "GREEN")' | '{RED=GREEN}'
        'java.util.Map<Color, A>'            | 'java.util.Map<Paint, C>'            | 'java.util.Map.of(Color.RED, new A(1))' | '{RED=C1}'
        'java.util.Map<String, A>'           | 'java.util.Map<String, ? extends Object>' | 'java.util.Map.of("x", new A(1))' | '{x=A1}'
        'java.util.Map<String, Integer>'     | 'java.util.Map<String, ? extends Number>' | 'java.util.Map.of("x", 1)' | '{x=1}'
        'java.util.Map<String, ? extends A>' | 'java.util.Map<String, C>'           | 'java.util.Map.of("x", new A(1))' | '{x=C1}'
        'java.util.Map<String, Integer>'     | 'java.util.Map<String, Number>'      | 'java.util.Map.of("x", 1)' | '{x=1}'
        'java.util.Map<String, Integer>'     | 'java.util.SortedMap<Integer, Integer>' | 'java.util.Map.of("3", 3, "1", 1)' | '{1=1, 3=3}'
        'java.util.Map<String, Integer>'     | 'Bounded<? extends Integer>'         | 'java.util.Map.of("x", 1)' | '{x=1}'
        'java.util.Map<String, Integer>'     | 'Bounded<? super Integer>'           | 'java.util.Map.of("x", 1)' | '{x=1}'
        'java.util.Map<Color, A>'            | 'java.util.EnumMap<? extends Color, C>' | 'java.util.Map.of(Color.RED, new A(1))' | '{RED=C1}'
    }

    def 'a wildcard in a map inside of a container: #source to #target'() {
        expect:
        map("${target} map(${source} a);", argument) == expected

        where:
        source | target | argument | expected
        'List<java.util.Map<String, A>>' | 'List<java.util.Map<String, ? extends C>>' | 'List.of(java.util.Map.of("x", new A(1)))' | '[{x=C1}]'
        'List<java.util.Map<String, A>>' | 'List<java.util.Map<? extends String, ? super C>>' | 'List.of(java.util.Map.of("x", new A(1)))' | '[{x=C1}]'
        'Optional<java.util.Map<String, A>>' | 'Optional<java.util.Map<String, ? extends C>>' | 'Optional.of(java.util.Map.of("x", new A(1)))' | 'Optional[{x=C1}]'
        'java.util.Map<String, java.util.Map<String, A>>' | 'java.util.Map<String, java.util.Map<String, ? extends C>>' | 'java.util.Map.of("x", java.util.Map.of("y", new A(1)))' | '{x={y=C1}}'
    }

    def 'a map for a target that only differs in the nullness is a new one'() {
        expect:
        run('java.util.Map<String, @Nullable String> map(java.util.Map<String, String> a);' +
                ' default boolean same() { var source = java.util.Map.of("x", "1"); return map(source) == source; }',
                'same', '', '') == 'false'
    }

    def 'an array as the value is mapped element by element'() {
        expect:
        run('java.util.Map<String, C[]> map(java.util.Map<String, A[]> a);' +
                ' default String text() { return Arrays.toString(map(java.util.Map.of("x", new A[] {new A(1)})).get("x")); }',
                'text', '') == '[C1]'
    }

    def '#source to #target in a list, an Optional and a property'() {
        expect:
        map("List<${target}> map(List<${source}> a);", 'List.of(java.util.Map.of("x", new A(1)))') == '[{x=C1}]'
        map("Optional<${target}> map(Optional<${source}> a);", 'Optional.of(java.util.Map.of("x", new A(1)))') == 'Optional[{x=C1}]'
        Vocabulary.runProperty(source, target, 'java.util.Map.of("x", new A(1))') == '{x=C1}'

        where:
        source                     | target
        'java.util.Map<String, A>' | 'java.util.Map<String, C>'
    }

    def 'a value that a method builds with setters'() {
        expect:
        map('java.util.Map<String, Bean> map(java.util.Map<String, Dto> a); @Map(target = "id", source = "dto.id") Bean bean(Dto dto);',
                'java.util.Map.of("x", new Dto("1"))') == '{x=Bean1}'
    }

    def 'an ambient value reaches the conversion of a value'() {
        expect:
        map('java.util.Map<String, C> map(java.util.Map<String, A> a, @Ambient String tag);',
                'java.util.Map.of("x", new A(1)), "t"',
                'default C c(A a, @Ambient String tag) { return new C(a.id + tag); }') == '{x=C1t}'
    }

    def 'the last entry of the source wins for keys that become equal'() {
        expect:
        run('java.util.Map<Integer, Integer> map(java.util.Map<String, Integer> a);' +
                ' default java.util.Map<Integer, Integer> merged() { var source = new LinkedHashMap<String, Integer>();' +
                ' source.put("1", 1); source.put("3", 3); source.put("01", 2); return map(source); }',
                'merged', '', '') == '{1=2, 3=3}'
    }

    def 'a target of #target gets a #created with the entries #entries'() {
        expect:
        run("${target} map(java.util.Map<${key}, A> a);" +
                " default String kind() { var result = map(${argument}); return result.getClass().getSimpleName() + result; }" +
                " ${LINKED}", 'kind', '') == created + entries

        where:
        key      | target                                            | argument | created                 | entries
        'String' | 'java.util.Map<String, C>'                        | AS       | 'LinkedHashMap'         | '{y=C2, x=C1}'
        'String' | 'java.util.SortedMap<String, C>'                  | AS       | 'TreeMap'               | '{x=C1, y=C2}'
        'String' | 'java.util.NavigableMap<String, C>'               | AS       | 'TreeMap'               | '{x=C1, y=C2}'
        'String' | 'java.util.concurrent.ConcurrentMap<String, C>'   | AS       | 'ConcurrentHashMap'     | '{x=C1, y=C2}'
        'String' | 'java.util.concurrent.ConcurrentNavigableMap<String, C>' | AS | 'ConcurrentSkipListMap' | '{x=C1, y=C2}'
        'String' | 'java.util.LinkedHashMap<String, C>'              | AS       | 'LinkedHashMap'         | '{y=C2, x=C1}'
        'String' | 'java.util.HashMap<String, C>'                    | AS       | 'HashMap'               | '{x=C1, y=C2}'
        'String' | 'java.util.TreeMap<String, C>'                    | AS       | 'TreeMap'               | '{x=C1, y=C2}'
        'String' | 'java.util.concurrent.ConcurrentHashMap<String, C>' | AS     | 'ConcurrentHashMap'     | '{x=C1, y=C2}'
        'String' | 'Names<C>'                                        | AS       | 'Names'                 | '{y=C2, x=C1}'
        'Color'  | 'java.util.EnumMap<Color, C>'                     | 'linked(Color.GREEN, new A(2), Color.RED, new A(1))' | 'EnumMap' | '{RED=C1, GREEN=C2}'
    }

    def 'the sorted result has the natural order of its keys, and not the comparator of the source'() {
        expect:
        map('java.util.SortedMap<String, C> map(java.util.TreeMap<String, A> a);',
                'new java.util.TreeMap<String, A>(java.util.Comparator.reverseOrder()) {{ put("a", new A(1)); put("b", new A(2)); }}') ==
                '{a=C1, b=C2}'
    }

    def 'a null key and a null value stay null: #source to #target'() {
        expect:
        run("${target} map(${source} a);" +
                " default String entries() { return map(linked(${argument})).toString(); } ${LINKED}",
                'entries', '') == expected

        where:
        source | target | argument | expected
        'java.util.Map<String, @Nullable Integer>' | 'java.util.Map<String, @Nullable Long>' | '"x", null, "y", 2' | '{x=null, y=2}'
        'java.util.Map<@Nullable Integer, @Nullable String>' | 'java.util.Map<@Nullable Long, @Nullable Long>' | 'null, null, 2, "3"' | '{null=null, 2=3}'
        'java.util.Map<@Nullable Integer, @Nullable A>' | 'java.util.Map<@Nullable Long, @Nullable C>' | 'null, null, 2, new A(3)' | '{null=null, 2=C3}'
        'java.util.Map<String, String>' | 'java.util.Map<String, @Nullable String>' | '"x", "1", "y", "2"' | '{x=1, y=2}'
    }

    def 'a nullable content for a target that is never null is an error: #source to #target'() {
        expect:
        map("${target} map(${source} a);", 'java.util.Map.of()') == MapperRunner.REFUSED

        where:
        source | target
        'java.util.Map<@Nullable String, @Nullable String>' | 'java.util.Map<String, String>'
        'java.util.Map<@Nullable String, String>' | 'java.util.Map<String, String>'
        'java.util.Map<String, @Nullable A>' | 'java.util.Map<String, C>'
    }

    def 'a map that can be null: #argument gives #expected'() {
        expect:
        map('java.util.@Nullable Map<String, C> map(java.util.@Nullable Map<String, A> a);', argument) == expected

        where:
        argument | expected
        'null' | 'null'
        'java.util.Map.of("x", new A(1))' | '{x=C1}'
    }

    def 'a null value in code without null marking stays null where the default is nullable'() {
        def compilation = PercolateCompiler.compileWith(
                ['-Apercolate.nullness.default=nullable'],
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        'import java.util.Map;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface M { Map<String, Long> map(Map<String, Integer> a); }'))
        def code = compilation.generatedSourceFile('m.MImpl').orElseThrow().getCharContent(false).toString()

        expect:
        compilation.errors().empty
        code.contains('Optional.ofNullable(entry.getValue())')
    }

    def 'a target that percolate cannot create is refused: #target'() {
        def compilation = PercolateCompiler.compile(
                PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;'),
                PercolateCompiler.source('m.Own', 'package m;', 'public interface Own extends java.util.Map<String, Integer> {}'),
                PercolateCompiler.source(
                        'm.Factory',
                        'package m;',
                        'import java.util.*;',
                        FACTORY),
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        '@io.github.joke.percolate.Mapper',
                        "public interface M { ${target} map(java.util.Map<String, Long> a); }"))

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }.every { it.contains('percolate cannot create') && it.contains('Add a method') }
        !compilation.errors().empty

        where:
        target << [
                'Own',
                'Factory<Integer>',
                'java.util.AbstractMap<String, Integer>',
        ]
    }

    def 'a wildcard that the class does not accept is refused: #target'() {
        def compilation = PercolateCompiler.compile(
                PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;'),
                PercolateCompiler.source('m.Bounded', 'package m;', BOUNDED),
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        '@io.github.joke.percolate.Mapper',
                        "public interface M { ${target} map(java.util.Map<String, Long> a); }"))
        def errors = compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }

        expect:
        errors.size() == 1
        errors.first().contains('percolate cannot create')
        errors.first().contains('write a type argument in place of each wildcard')

        where:
        target << [
                'Bounded<?>',
                'Bounded<? extends Object>',
                'java.util.EnumMap<?, Long>',
                'java.util.EnumMap<? extends Enum<?>, Long>',
        ]
    }

    def 'a method that gives the complete map is called: #target'() {
        expect:
        map("${target} map(java.util.Map<String, A> a); ${method}", 'java.util.Map.of("x", new A(1))') == expected

        where:
        target                     | method                                                                                         | expected
        'java.util.Map<String, C>' | 'default java.util.Map<String, C> all(java.util.Map<String, A> a) { return java.util.Map.of("own", new C("9")); }' | '{own=C9}'
        'java.util.Map<String, C>' | ''                                                                                             | '{x=C1}'
        'Factory<C>'               | 'default Factory<C> all(java.util.Map<String, A> a) { return Factory.create(); }'            | '{}'
    }

    def 'a chain of two methods for the complete map is not called: #conversion'() {
        def chain = 'default java.util.Map<String, Integer> first(java.util.Map<String, A> a) { return java.util.Map.of(); }' +
                ' default java.util.Map<String, C> second(java.util.Map<String, Integer> a) { return java.util.Map.of(); }'

        expect:
        map("java.util.Map<String, C> map(java.util.Map<String, A> a); ${chain}", 'java.util.Map.of("x", new A(1))',
                conversion) == expected

        where:
        conversion | expected
        CONVERSION | '{x=C1}'
        ''         | MapperRunner.REFUSED
    }

    def 'a raw map is not mapped entry by entry: #source to #target'() {
        expect:
        new MapperRunner().run(
                ["@Mapper public interface TheMapper { ${target} map(${source} a); ${CONVERSION} }".toString()] + TYPES,
                'map', 'java.util.Map.of()') == MapperRunner.REFUSED

        where:
        source                     | target
        'java.util.Map'            | 'java.util.Map<String, C>'
        'java.util.Map<String, A>' | 'java.util.LinkedHashMap'
    }

    def 'a type of a third party with keys and values has them converted by the engine'() {
        def table = 'package tables; public class Table<K, V> {' +
                ' private final java.util.Map<K, V> cells; public Table(java.util.Map<K, V> cells) { this.cells = cells; }' +
                ' public java.util.Map<K, V> cells() { return cells; } public String toString() { return cells.toString(); } }'
        def mapper = '@Mapper public interface TheMapper { Table<Integer, Table<String, C>> map(Table<String, Table<String, A>> a); ' +
                "${CONVERSION} }"

        expect:
        new MapperRunner().run([mapper.toString(), table] + TYPES, 'map',
                'new Table<>(java.util.Map.of("7", new Table<>(java.util.Map.of("x", new A(1)))))') == '{7={x=C1}}'
    }

    private static String run(String methods, String method, String argument, String conversion = CONVERSION) {
        def mapper = "@Mapper public interface TheMapper { ${methods} ${conversion} }".toString()
        def runner = new MapperRunner({ sources -> PercolateCompiler.compileWith(STRICT, *sources) })
        runner.run([mapper] + TYPES, method, argument)
    }

    private static String map(String methods, String argument, String conversion = CONVERSION) {
        run(methods, 'map', argument, conversion)
    }
}
