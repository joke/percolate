package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.matrix.Vocabulary.A
import static io.github.joke.percolate.matrix.Vocabulary.C
import static io.github.joke.percolate.matrix.Vocabulary.CONVERSION

/**
 * The marks for modifiability: which results refuse a change, when a source is passed on, and that a mark never makes a
 * mapping fail. Each mapper compiles with every warning as an error, so no row gives a diagnostic.
 */
@Tag('integration')
class UnmodifiableMatrixSpec extends Specification {

    private static final List<String> STRICT = ['--release', '11', '-Xlint:all,-processing', '-Werror']

    private static final List<String> MARKS =
            ['Unmodifiable', 'Unmutable', 'Immutable', 'UnmodifiableView', 'Modifiable', 'Mutable'].collect {
                '@java.lang.annotation.Target({java.lang.annotation.ElementType.TYPE_USE}) ' +
                        "public @interface ${it} {}"
            }

    // Permitted only at a method, so it describes what the method returns.
    private static final String METHOD_MARK =
            '@java.lang.annotation.Target(java.lang.annotation.ElementType.METHOD) public @interface Immutable {}'

    def 'a #source feeds an unmodifiable #target that refuses a change'() {
        expect:
        change(source, "@Unmodifiable ${target}", argument, add(target)) == 'refused'

        and:
        change(source, target, argument, add(target)) == 'accepted'

        where:
        source           | target           | argument
        'List<A>'        | 'List<A>'        | 'List.of(new A(1))'
        'List<A>'        | 'List<C>'        | 'List.of(new A(1))'
        'A'              | 'List<A>'        | 'new A(1)'
        'A'              | 'List<C>'        | 'new A(1)'
        'Set<A>'         | 'Set<A>'         | 'Set.of(new A(1))'
        'Set<A>'         | 'Set<C>'         | 'Set.of(new A(1))'
        'A'              | 'Set<A>'         | 'new A(1)'
        'A'              | 'Set<C>'         | 'new A(1)'
        'Collection<A>'  | 'Collection<A>'  | 'List.of(new A(1))'
        'List<A>'        | 'Collection<A>'  | 'List.of(new A(1))'
        'Map<String, A>' | 'Map<String, A>' | 'java.util.Map.of("x", new A(1))'
        'Map<String, A>' | 'Map<String, C>' | 'java.util.Map.of("x", new A(1))'
    }

    def 'a later change of the source does not change a #source as an unmodifiable #target'() {
        expect:
        run(qualified("@Unmodifiable ${target} map(${source} a);"),
                "var source = ${argument}; var result = map(source); ${change}; return result.toString();") == outcome

        where:
        source           | target           | argument                                        | change                  | outcome
        'List<A>'        | 'List<A>'        | 'new ArrayList<>(List.of(new A(1)))'            | 'source.clear()'        | '[A1]'
        'List<A>'        | 'List<C>'        | 'new ArrayList<>(List.of(new A(1)))'            | 'source.clear()'        | '[C1]'
        'Set<A>'         | 'Set<A>'         | 'new LinkedHashSet<>(List.of(new A(1)))'        | 'source.clear()'        | '[A1]'
        'Map<String, A>' | 'Map<String, A>' | 'new java.util.HashMap<>(java.util.Map.of("x", new A(1)))' | 'source.clear()' | '{x=A1}'
    }

    def 'a later change of the source does not change a result without a mark: #type'() {
        expect:
        run("${type} map(${type} a);",
                'var source = new ArrayList<>(List.of(new A(1))); var result = map(source); source.clear();' +
                        ' return result.toString();') == '[A1]'

        where:
        type << ['List<A>', 'Collection<A>']
    }

    def '#source as #target is passed on: #passed'() {
        expect:
        run("${target} List<A> map(${source} List<A> a);",
                'var source = new ArrayList<>(List.of(new A(1))); return String.valueOf(map(source) == source);') ==
                String.valueOf(passed)

        where:
        source              | target              | passed
        ''                  | ''                  | false
        ''                  | '@Unmodifiable'     | false
        ''                  | '@UnmodifiableView' | false
        '@Unmodifiable'     | ''                  | false
        '@Unmodifiable'     | '@Unmodifiable'     | true
        '@Unmodifiable'     | '@Immutable'        | true
        '@Unmodifiable'     | '@UnmodifiableView' | true
        '@UnmodifiableView' | ''                  | false
        '@UnmodifiableView' | '@Unmodifiable'     | false
        '@UnmodifiableView' | '@UnmodifiableView' | false
    }

    def 'an unmodifiable source of an unmodifiable target of the same type is passed on: #type'() {
        expect:
        run(qualified("@Unmodifiable ${type} map(@Unmodifiable ${type} a);"),
                "var source = ${argument}; return String.valueOf(map(source) == source);") == 'true'

        where:
        type                               | argument
        'Set<A>'                           | 'Set.of(new A(1))'
        'Collection<A>'                    | 'List.of(new A(1))'
        'Map<String, A>'                   | 'java.util.Map.of("x", new A(1))'
        'SortedMap<String, A>'             | 'new java.util.TreeMap<String, A>()'
    }

    def 'a nullable unmodifiable source is passed on to a nullable target'() {
        expect:
        run('@Unmodifiable @Nullable List<A> map(@Unmodifiable @Nullable List<A> a);',
                'var source = List.of(new A(1)); return (map(source) == source) + " " + map(null);') == 'true null'
    }

    def 'the name @#name gives a result that refuses a change'() {
        expect:
        change('List<A>', "@${name} List<A>", 'List.of(new A(1))', 'result.add(null)') == outcome

        where:
        name               | outcome
        'Unmodifiable'     | 'refused'
        'Unmutable'        | 'refused'
        'Immutable'        | 'refused'
        'UnmodifiableView' | 'refused'
        'Modifiable'       | 'accepted'
        'Mutable'          | 'accepted'
    }

    def 'contradicting marks have no effect'() {
        expect:
        change('List<A>', '@Modifiable @Unmodifiable List<A>', 'List.of(new A(1))', 'result.add(null)') == 'accepted'
    }

    def 'an annotation of the method describes what it returns'() {
        def result = new MapperRunner(strict()).run(
                [mapper('@Immutable List<C> map(List<A> a);',
                        'var result = map(List.of()); try { result.add(null); return "accepted"; }' +
                                ' catch (UnsupportedOperationException e) { return "refused"; }'),
                 A, C, METHOD_MARK], 'check', '')

        expect:
        result == 'refused'
    }

    def 'an unmodifiable #target of the same type is a new map that refuses a change'() {
        expect:
        run("java.util.@Unmodifiable ${target} map(java.util.${source} a);",
                'var source = new java.util.TreeMap<String, A>(); source.put("x", new A(1));' +
                        ' var result = map(source); source.clear();' +
                        ' try { result.put("y", null); return "accepted"; }' +
                        ' catch (UnsupportedOperationException e) { return "refused " + result; }') == 'refused {x=A1}'

        where:
        source                    | target
        'Map<String, A>'          | 'Map<String, A>'
        'SortedMap<String, A>'    | 'SortedMap<String, A>'
        'NavigableMap<String, A>' | 'NavigableMap<String, A>'
        'TreeMap<String, A>'      | 'SortedMap<String, A>'
        'SortedMap<String, A>'    | 'Map<String, A>'
    }

    def 'a converted unmodifiable #target refuses a change'() {
        expect:
        run("java.util.@Unmodifiable ${target} map(java.util.Map<String, A> a);",
                'var result = map(java.util.Map.of("x", new A(1)));' +
                        ' try { result.put("y", null); return "accepted"; }' +
                        ' catch (UnsupportedOperationException e) { return "refused " + result; }') == 'refused {x=C1}'

        where:
        target << ['Map<String, C>', 'SortedMap<String, C>', 'NavigableMap<String, C>']
    }

    def 'a sequenced map has its wrapper on a newer release: #source'() {
        def compiler = { sources ->
            PercolateCompiler.compileWith(['-Xlint:all,-processing', '-Werror'], sources as JavaFileObject[])
        }

        expect:
        new MapperRunner(compiler).run(
                [mapper("java.util.@Unmodifiable SequencedMap<String, ${value}> map(java.util.${source} a);",
                        'var result = map(new java.util.LinkedHashMap<>(java.util.Map.of("x", new A(1))));' +
                                ' try { result.put("y", null); return "accepted"; }' +
                                ' catch (UnsupportedOperationException e) { return "refused " + result; }'),
                 A, C, *MARKS], 'check', '') == outcome

        where:
        source                    | value | outcome
        'SequencedMap<String, A>' | 'A'   | 'refused {x=A1}'
        'Map<String, A>'          | 'C'   | 'refused {x=C1}'
    }

    def 'a map without a wrapper is created as without the mark: #target'() {
        expect:
        run("${target} map(java.util.Map<String, A> a);",
                'var result = map(java.util.Map.of("x", new A(1))); result.put("y", result.get("x"));' +
                        ' return String.valueOf(result.size());') == '2'

        where:
        target << ['java.util.concurrent.@Unmodifiable ConcurrentMap<String, C>',
                   'java.util.@Unmodifiable HashMap<String, C>']
    }

    def 'a part follows its mark: #source to #target'() {
        def result = run("${qualified(target)} map(${qualified(source)} a);",
                "${qualified(source)} source = ${argument}; var result = map(source);" +
                        " var part = ${part}; var same = (Object) part == ${sourcePart};" +
                        ' try { part.add(null); return "accepted " + same; }' +
                        ' catch (UnsupportedOperationException e) { return "refused " + same; }')

        expect:
        result == outcome

        where:
        source                        | target                        | argument                                  | part              | sourcePart              | outcome
        'List<List<A>>'               | 'List<@Unmodifiable List<A>>' | 'List.of(new ArrayList<>(List.of(new A(1))))' | 'result.get(0)' | 'source.get(0)'     | 'refused false'
        'List<@Unmodifiable List<A>>' | 'List<List<A>>'               | 'List.of(List.of(new A(1)))'              | 'result.get(0)'   | 'source.get(0)'         | 'accepted false'
        'List<@Unmodifiable List<A>>' | 'List<@Unmodifiable List<A>>' | 'List.of(List.of(new A(1)))'              | 'result.get(0)'   | 'source.get(0)'         | 'refused true'
        'List<List<A>>'               | 'List<List<A>>'               | 'List.of(new ArrayList<>(List.of(new A(1))))' | 'result.get(0)' | 'source.get(0)'     | 'accepted true'
        'List<@UnmodifiableView List<A>>' | 'List<@UnmodifiableView List<A>>' | 'List.of(List.of(new A(1)))'    | 'result.get(0)'   | 'source.get(0)'         | 'refused false'
        'List<List<A>>'               | 'List<@Unmodifiable List<C>>' | 'List.of(List.of(new A(1)))'              | 'result.get(0)'   | 'source.get(0)'         | 'refused false'
        'List<List<A>>'               | '@Unmodifiable List<List<A>>' | 'List.of(new ArrayList<>(List.of(new A(1))))' | 'result.get(0)' | 'source.get(0)'     | 'accepted true'
        'Map<String, List<A>>'        | 'Map<String, @Unmodifiable List<A>>' | 'java.util.Map.of("x", new ArrayList<>(List.of(new A(1))))' | 'result.get("x")' | 'source.get("x")' | 'refused false'
        'List<List<List<A>>>'         | 'List<List<@Unmodifiable List<A>>>' | 'List.of(List.of(List.of(new A(1))))' | 'result.get(0).get(0)' | 'source.get(0).get(0)' | 'refused false'
    }

    def 'a class with a type argument keeps its use'() {
        def box = 'public class Box<T> { public final T value; public Box(T value) { this.value = value; } }'

        expect:
        new MapperRunner(strict()).run(
                [mapper('Box<@Unmodifiable List<A>> map(Box<List<A>> a);',
                        'var source = new Box<List<A>>(new ArrayList<>()); return String.valueOf(map(source) == source);'),
                 A, C, box, *MARKS], 'check', '') == 'true'
    }

    def 'the wrapped result compiles with every warning as an error: #source to #target, locals.var=#var'() {
        expect:
        new MapperRunner(strict("-Apercolate.locals.var=$var" as String)).run(
                [mapper("${target} map(${source} a);", "return String.valueOf(map(${argument}));"), A, C, *MARKS],
                'check', '') == outcome

        where:
        source | target | argument | outcome
        'List<A>' | '@Unmodifiable List<C>' | 'List.of(new A(1))' | '[C1]'
        'List<Integer>' | '@Unmodifiable List<? extends Number>' | 'List.of(1)' | '[1]'
        'List<? extends Number>' | '@Unmodifiable List<? extends Number>' | 'List.of(1)' | '[1]'
        'Set<? extends Number>' | '@Unmodifiable Set<? extends Number>' | 'Set.of(1)' | '[1]'
        'List<Integer>' | 'List<@Unmodifiable List<Integer>>' | 'List.of()' | '[]'
        'A' | '@Unmodifiable List<C>' | 'new A(1)' | '[C1]'
        'A' | '@Unmodifiable Set<Object>' | 'new A(1)' | '[A1]'
        'A' | 'List<@Unmodifiable List<C>>' | 'new A(1)' | '[[C1]]'
        'A' | 'Optional<@Unmodifiable List<C>>' | 'new A(1)' | 'Optional[[C1]]'
        'Optional<List<A>>' | 'Optional<@Unmodifiable List<C>>' | 'Optional.of(List.of(new A(1)))' | 'Optional[[C1]]'
        'List<A>' | 'Optional<@Unmodifiable List<A>>' | 'List.of(new A(1))' | 'Optional[[A1]]'
        '@Nullable List<A>' | '@Unmodifiable @Nullable List<A>' | 'List.of(new A(1))' | '[A1]'
        '@Nullable List<A>' | '@Unmodifiable @Nullable List<C>' | 'null' | 'null'
        'List<@Nullable A>' | '@Unmodifiable List<@Nullable C>' | 'Arrays.asList(new A(1), null)' | '[C1, null]'
        'java.util.Map<String, ? extends Number>' | 'java.util.@Unmodifiable Map<String, ? extends Number>' | 'java.util.Map.of("x", 1)' | '{x=1}'
        'List<A>' | '@Unmodifiable Object' | 'List.of(new A(1))' | '[A1]'

        combined:
        var << [false, true]
    }

    def 'two targets that differ only in a mark get their own collections: #open and #closed'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "open", source = "a.v")' +
                ' @Map(target = "closed", source = "a.v") T map(S a);' + CONVERSION +
                ' default String check() { var result = map(new S()); result.open.add(null);' +
                ' return result.closed() + " " + result.open; } }'
        def from = 'public class S { public List<A> getV() { return List.of(new A(1)); } }'
        def to = "public class T { public final ${open} open; public final ${closed} closed;" +
                " public T(${open} open, ${closed} closed) { this.open = open; this.closed = closed; }" +
                ' public String closed() { try { closed.clear(); return "accepted"; }' +
                ' catch (UnsupportedOperationException e) { return "refused"; } } }'

        expect:
        new MapperRunner(strict()).run([mapper, from, to, A, C, *MARKS], 'check', '') == outcome

        where:
        open            | closed                                  | outcome
        'List<C>'       | '@Unmodifiable List<C>'                 | 'refused [C1, null]'
        'List<C>'       | '@Modifiable List<C>'                   | 'accepted [C1, null]'
    }

    def 'two targets that differ only in the mark of an inner list get their own collections'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "open", source = "a.v")' +
                ' @Map(target = "closed", source = "a.v") T map(S a);' + CONVERSION +
                ' default String check() { var result = map(new S()); result.open.get(0).add(null);' +
                ' try { result.closed.get(0).add(null); return "accepted"; }' +
                ' catch (UnsupportedOperationException e) { return "refused " + result.open; } } }'
        def from = 'public class S { public List<List<A>> getV() { return List.of(List.of(new A(1))); } }'
        def to = 'public class T { public final List<List<C>> open; public final List<@Unmodifiable List<C>> closed;' +
                ' public T(List<List<C>> open, List<@Unmodifiable List<C>> closed) {' +
                ' this.open = open; this.closed = closed; } }'

        expect:
        new MapperRunner(strict()).run([mapper, from, to, A, C, *MARKS], 'check', '') == 'refused [[C1, null]]'
    }

    def 'a method of the author is used as it is for a marked target'() {
        expect:
        run('@Unmodifiable List<C> map(List<A> a); default List<C> all(List<A> a) { return new ArrayList<>(); }',
                'var result = map(List.of(new A(1))); result.add(null); return result.toString();') == '[null]'
    }

    def 'a mark at a type that cannot be wrapped has no effect: #method'() {
        expect:
        run(method, "return String.valueOf(map(${argument}) != null);") == 'true'

        where:
        method                                                       | argument
        '@Unmodifiable ArrayList<A> map(ArrayList<A> a);'            | 'new ArrayList<>()'
        'A @Unmodifiable [] map(A[] a);'                             | 'new A[0]'
        '@Unmodifiable Optional<C> map(Optional<A> a);'              | 'Optional.of(new A(1))'
        '@Unmodifiable Stream<C> map(Stream<A> a);'                  | 'Stream.of(new A(1))'
        '@Unmodifiable C map(A a);'                                  | 'new A(1)'
        'List<@Unmodifiable C> map(List<A> a);'                      | 'List.of(new A(1))'
        'List<String> map(List<@Unmodifiable String> a);'            | 'List.of("a")'
    }

    def 'a modifiable mark changes no code: #mark'() {
        expect:
        generated("${mark} List<C> map(List<A> a);") == generated('List<C> map(List<A> a);')

        where:
        mark << ['@Modifiable', '@Mutable']
    }

    def 'two unmodifiable sides of the same type are passed on as they are'() {
        expect:
        generated('@Unmodifiable List<String> map(@Unmodifiable List<String> s);').contains('return s;')
    }

    def 'a property that is set by a #kind gets a list that refuses a change'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v", source = "a.v") T map(S a);' +
                CONVERSION + ' default String check() { var result = map(new S());' +
                ' try { result.v.add(null); return "accepted"; }' +
                ' catch (UnsupportedOperationException e) { return "refused " + result.v; } } }'
        def from = 'public class S { public List<A> getV() { return List.of(new A(1)); } }'

        expect:
        new MapperRunner(strict()).run([mapper, from, to, A, C, *MARKS], 'check', '') == 'refused [C1]'

        where:
        kind             | to
        'setter'         | 'public class T { List<C> v; public List<C> getV() { return v; }' +
                ' public void setV(@Unmodifiable List<C> v) { this.v = v; } }'
        'builder method' | 'public class T { final List<C> v; private T(List<C> v) { this.v = v; }' +
                ' public static B builder() { return new B(); }' +
                ' public static final class B { private List<C> v;' +
                ' public B v(@Unmodifiable List<C> v) { this.v = v; return this; }' +
                ' public T build() { return new T(v); } } }'
    }

    def 'a nullable source gives a list that refuses a change, not only null'() {
        expect:
        run('@Unmodifiable @Nullable List<C> map(@Nullable List<A> a);',
                'var result = map(List.of(new A(1))); try { result.add(null); return "accepted"; }' +
                        ' catch (UnsupportedOperationException e) { return "refused " + result + " " + map(null); }') ==
                'refused [C1] null'
    }

    def 'a method for equal lists is not called for a marked target'() {
        expect:
        run('@Unmodifiable List<A> map(List<A> a); default List<A> sorted(List<A> a) { return new ArrayList<>(); }',
                'var result = map(List.of(new A(1))); try { result.add(null); return "accepted"; }' +
                        ' catch (UnsupportedOperationException e) { return "refused " + result; }') == 'refused [A1]'
    }

    def 'a mark at a part that percolate cannot map has no effect: #source to #target'() {
        expect:
        run("${target} map(${source} a);",
                'var inner = new ArrayList<>(List.of(new A(1)));' +
                        ' return String.valueOf(map(List.of(inner)).iterator().next() == inner);') == 'true'

        where:
        source                | target
        'List<List<A>>'       | 'Iterable<@Unmodifiable List<A>>'
        'Collection<List<A>>' | 'Collection<@Unmodifiable List<A>>'
        'List<List<A>>'       | 'List<? extends @Unmodifiable List<A>>'
    }

    def 'a part of a value that can be absent follows its mark: #source to #target'() {
        expect:
        run("${target} map(${source} a);",
                'var inner = new ArrayList<>(List.of(new A(1))); var result = map(' + argument + ');' +
                        " var part = ${part};" +
                        ' try { part.add(null); return "accepted " + (part == inner); }' +
                        ' catch (UnsupportedOperationException e) { return "refused " + (part == inner); }') == outcome

        where:
        source                              | target                                          | argument                      | part                    | outcome
        'Optional<List<A>>'                 | 'Optional<@Unmodifiable List<A>>'               | 'Optional.of(inner)'          | 'result.get()'          | 'refused false'
        'Optional<@Unmodifiable List<A>>'   | 'Optional<List<A>>'                             | 'Optional.of(inner)'          | 'result.get()'          | 'accepted false'
        '@Nullable Optional<List<A>>'       | '@Nullable Optional<@Unmodifiable List<A>>'     | 'Optional.of(inner)'          | 'result.get()'          | 'refused false'
        'List<Optional<List<A>>>'           | 'List<Optional<@Unmodifiable List<A>>>'         | 'List.of(Optional.of(inner))' | 'result.get(0).get()'   | 'refused false'
        '@Nullable List<List<A>>'           | '@Nullable List<@Unmodifiable List<A>>'         | 'List.of(inner)'              | 'result.get(0)'         | 'refused false'
        'List<@Nullable List<A>>'           | 'List<@Unmodifiable @Nullable List<A>>'         | 'List.of(inner)'              | 'result.get(0)'         | 'refused false'
        'java.util.Map<String, List<A>>'    | 'java.util.Map<String, ? extends @Unmodifiable List<A>>' | 'java.util.Map.of("x", inner)' | '(List<A>) result.get("x")' | 'refused false'
    }

    def 'a mark at a part without a wrapper changes no code: #source to #target'() {
        expect:
        generated("${target} map(${source} a);") == generated("${unmarked(target)} map(${unmarked(source)} a);")

        where:
        source                         | target
        'List<C>'                      | 'List<@Immutable C>'
        'List<@Unmodifiable C>'        | 'List<C>'
        'List<String>'                 | 'List<@Immutable String>'
        'List<A[]>'                    | 'List<A @Unmodifiable []>'
        'List<int[]>'                  | 'List<int @Unmodifiable []>'
        'java.util.Map<String, C>'     | 'java.util.Map<String, @Immutable C>'
        'java.util.SortedMap<String, C>' | 'java.util.SortedMap<String, @Immutable C>'
    }

    def 'two unmodifiable arrays give a copy'() {
        expect:
        run('int @Unmodifiable [] map(int @Unmodifiable [] a);',
                'var source = new int[] {1}; return String.valueOf(map(source) == source);') == 'false'
    }

    def 'a mark at one side of a sorted map gives a copy: #source to #target'() {
        expect:
        run("${target} map(${source} a);",
                'var source = new java.util.TreeMap<String, A>(Comparator.reverseOrder());' +
                        ' source.put("a", new A(1)); source.put("b", new A(2)); var result = map(source);' +
                        ' var same = (Object) result == source; source.clear();' +
                        ' try { result.put("c", null); } catch (UnsupportedOperationException e) { return "refused " + same; }' +
                        ' return "accepted " + same + " " + result;') == outcome

        where:
        source                                                  | target                                     | outcome
        'java.util.@Unmodifiable SortedMap<String, A>'          | 'java.util.SortedMap<String, A>'           | 'accepted false {c=null, b=A2, a=A1}'
        'java.util.@Unmodifiable NavigableMap<String, A>'       | 'java.util.NavigableMap<String, A>'        | 'accepted false {c=null, b=A2, a=A1}'
        'java.util.@UnmodifiableView SortedMap<String, A>'      | 'java.util.SortedMap<String, A>'           | 'accepted false {c=null, b=A2, a=A1}'
        'java.util.@Unmodifiable @Nullable SortedMap<String, A>' | 'java.util.@Nullable SortedMap<String, A>' | 'accepted false {c=null, b=A2, a=A1}'
        'java.util.SortedMap<String, A>'                        | 'java.util.SortedMap<String, A>'           | 'accepted true {c=null}'
    }

    def 'a marked sorted map with a wildcard key compiles and keeps its order: #type, locals.var=#var'() {
        def mapper = mapper("@Unmodifiable ${type} map(${type} a);".replace('@Unmodifiable java.util.', 'java.util.@Unmodifiable '),
                'var source = new java.util.TreeMap<String, A>(Comparator.reverseOrder());' +
                        ' source.put("a", new A(1)); source.put("b", new A(2)); var result = map(source);' +
                        ' try { result.clear(); return "accepted"; }' +
                        ' catch (UnsupportedOperationException e) { return "refused " + result; }')

        expect:
        new MapperRunner(strict("-Apercolate.locals.var=$var" as String)).run([mapper, A, C, *MARKS], 'check', '') ==
                'refused {b=A2, a=A1}'

        where:
        [type, var] << [['java.util.SortedMap<? extends String, A>', 'java.util.NavigableMap<? extends String, ? extends A>'],
                        [false, true]].combinations()
    }

    private static String add(String target) {
        target.startsWith('Map<') ? 'result.put("added", null)' : 'result.add(null)'
    }

    private static String qualified(String type) {
        type.replaceAll('(@\\w+ )?(?<![\\w.])Map<') { all, mark -> "java.util.${mark ?: ''}Map<" }
    }

    private static String change(String source, String target, String argument, String add) {
        run("${qualified(target)} map(${qualified(source)} a);",
                "var result = map(${argument}); try { ${add}; return \"accepted\"; }" +
                        ' catch (UnsupportedOperationException e) { return "refused"; }')
    }

    private static String unmarked(String type) {
        type.replaceAll('@(Unmodifiable|Immutable) ?', '')
    }

    private static String generated(String methods) {
        def compilation = null
        new MapperRunner({ sources -> compilation = strict().call(sources) })
                .run([mapper(methods, 'return "";'), A, C, *MARKS], 'check', '')
        assert compilation.errors().empty
        compilation.generatedSourceFiles().first().getCharContent(false).toString()
    }

    private static String mapper(String methods, String body) {
        "@Mapper public interface TheMapper { ${methods} ${CONVERSION} default String check() { ${body} } }"
    }

    private static Closure strict(String... options) {
        { sources -> PercolateCompiler.compileWith(STRICT + options.toList(), sources as JavaFileObject[]) }
    }

    private static String run(String methods, String body) {
        new MapperRunner(strict()).run([mapper(methods, body), A, C, *MARKS], 'check', '')
    }
}
