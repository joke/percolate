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
 * Which results of a mapper can be changed. Each row adds an element to the returned collection, so the outcome is
 * {@code accepted} or {@code refused}.
 */
@Tag('integration')
class ModifiabilityMatrixSpec extends Specification {

    private static final List<String> STRICT = ['--release', '11', '-Xlint:all,-processing', '-Werror']

    def '#source to #target accepts a change: #outcome'() {
        expect:
        change(source, target, argument) == outcome

        where:
        source             | target             | argument                                  | outcome
        'List<A>'          | 'List<A>'          | 'List.of(new A(1))'                       | 'accepted'
        'List<A>'          | 'List<C>'          | 'List.of(new A(1))'                       | 'accepted'
        'A'                | 'List<A>'          | 'new A(1)'                                | 'accepted'
        'A'                | 'List<C>'          | 'new A(1)'                                | 'accepted'
        'Set<A>'           | 'Set<A>'           | 'Set.of(new A(1))'                        | 'accepted'
        'Set<A>'           | 'Set<C>'           | 'Set.of(new A(1))'                        | 'accepted'
        'A'                | 'Set<A>'           | 'new A(1)'                                | 'accepted'
        'A'                | 'Set<C>'           | 'new A(1)'                                | 'accepted'
        'Collection<A>'    | 'Collection<A>'    | 'List.of(new A(1))'                       | 'accepted'
        'List<A>'          | 'Collection<A>'    | 'List.of(new A(1))'                       | 'accepted'
        'List<Integer>'    | 'List<Integer>'    | 'List.of(1, 2)'                           | 'accepted'
        'Map<String, A>'   | 'Map<String, A>'   | 'java.util.Map.of("x", new A(1))'         | 'accepted'
        'Map<String, A>'   | 'Map<String, C>'   | 'java.util.Map.of("x", new A(1))'         | 'accepted'
    }

    def 'a created set keeps the order of its source: #source to #target'() {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); ${CONVERSION}" +
                " default String order(${source} a) { return String.valueOf(map(a)); } }"

        expect:
        new MapperRunner().run([mapper, A, C], 'order', argument) == outcome

        where:
        source         | target        | argument                                    | outcome
        'Set<Integer>' | 'Set<String>' | 'new LinkedHashSet<>(List.of(3, 1, 2))'     | '[3, 1, 2]'
        'Set<A>'       | 'Set<C>'      | 'new LinkedHashSet<>(List.of(new A(3), new A(1), new A(2)))' | '[C3, C1, C2]'
    }

    def 'the new collection compiles with every warning as an error: #source to #target'() {
        expect:
        strict([], "${target} map(${source} a);", argument) == outcome

        where:
        source                      | target                                  | argument                              | outcome
        'List<A>'                   | 'List<Optional<List<C>>>'               | 'List.of(new A(1))'                   | '[Optional[[C1]]]'
        'List<Optional<List<A>>>'   | 'List<Optional<List<C>>>'               | 'List.of(Optional.of(List.of(new A(1))))' | '[Optional[[C1]]]'
        'List<Set<A>>'              | 'List<Optional<Set<C>>>'                | 'List.of(Set.of(new A(1)))'           | '[Optional[[C1]]]'
        'List<Integer>'             | 'List<? extends Number>'                | 'List.of(1)'                          | '[1]'
        'List<List<Integer>>'       | 'List<List<? extends Number>>'          | 'List.of(List.of(1))'                 | '[[1]]'
        'List<int[]>'               | 'List<int[]>'                           | 'List.of(new int[] {1})'              | '[[1]]'
        'String[]'                  | 'Set<String>'                           | 'new String[] {"b", "a"}'             | '[a, b]'
        'Set<String[]>'             | 'List<String[]>'                        | 'Set.of()'                            | '[]'
        'List<@Nullable A>'         | 'List<@Nullable C>'                     | 'Arrays.asList(new A(1), null)'       | '[C1, null]'
        '@Nullable A'               | '@Nullable List<C>'                     | 'new A(1)'                            | '[C1]'
    }

    // A sequence is never wrapped, so an array or null as the one value comes from a method of the author.
    def 'a new collection takes an array and null as one value: #target'() {
        expect:
        strict([], "${target} map(A a); ${method}", 'new A(1)') == outcome

        where:
        target               | method                                               | outcome
        'List<int[]>'        | 'default int[] ids(A a) { return new int[] {a.id}; }' | '[[1]]'
        'Set<String[]>'      | 'default String[] names(A a) { return new String[0]; }' | '[[]]'
        'List<@Nullable C>'  | 'default @Nullable C none(A a) { return null; }'      | '[null]'
    }

    def 'one value in a new collection keeps its type with locals.var=#var: #source to #target'() {
        expect:
        strict(["-Apercolate.locals.var=$var" as String], "${target} map(${source} a);", argument) == outcome

        where:
        source                   | target                                   | argument                              | outcome
        'A'                      | 'List<C>'                                | 'new A(1)'                            | '[C1]'
        'List<A>'                | 'List<List<C>>'                          | 'List.of(new A(1))'                   | '[[C1]]'
        'List<A>'                | 'Set<Set<C>>'                            | 'List.of(new A(1))'                   | '[[C1]]'
        'List<List<A>>'          | 'List<List<Set<C>>>'                     | 'List.of(List.of(new A(1)))'          | '[[[C1]]]'
        'A'                      | 'Optional<List<C>>'                      | 'new A(1)'                            | 'Optional[[C1]]'
        '@Nullable A'            | '@Nullable List<C>'                      | 'new A(1)'                            | '[C1]'
        'A'                      | 'List<List<C>>'                          | 'new A(1)'                            | '[[C1]]'
        'java.util.Map<String, A>' | 'java.util.Map<String, List<C>>'       | 'java.util.Map.of("x", new A(1))'     | '{x=[C1]}'
        'A'                      | 'List<Object>'                           | 'new A(1)'                            | '[A1]'
        'A'                      | 'Object'                                 | 'new A(1)'                            | 'A1'

        combined:
        var << [false, true]
    }

    def 'two new collections in local variables keep their types with locals.var=#var'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v", source = "a.v")' +
                ' @Map(target = "w", source = "a.v") T map(S a); C c(A a); }'
        def from = 'public class S { public A getV() { return new A(1); } }'
        def to = 'public class T { final List<C> v; final Set<C> w; public T(List<C> v, Set<C> w) { this.v = v; this.w = w; }' +
                ' public String toString() { v.add(null); w.add(null); return v + " " + w; } }'
        def compiler = { sources ->
            PercolateCompiler.compileWith(STRICT + ["-Apercolate.locals.var=$var" as String],
                    sources as JavaFileObject[])
        }

        expect:
        new MapperRunner(compiler).run(
                [mapper.replace('C c(A a);', CONVERSION), from, to, A, C], 'map', 'new S()') == '[C1, null] [C1, null]'

        where:
        var << [false, true]
    }

    private static String strict(List<String> options, String method, String argument) {
        def compiler = { sources ->
            PercolateCompiler.compileWith(STRICT + options, sources as JavaFileObject[])
        }
        new MapperRunner(compiler).run(
                ["@Mapper public interface TheMapper { ${method} ${CONVERSION} }".toString(), A, C], 'map', argument)
    }

    private static String change(String source, String target, String argument) {
        def type = target.replaceAll('java.util.', '')
        def add = type.contains('Map<') ? 'result.put("added", null)' : 'result.add(null)'
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); ${CONVERSION}" +
                " default String change(${source} a) { var result = map(a);" +
                " try { ${add}; return \"accepted\"; }" +
                ' catch (UnsupportedOperationException e) { return "refused"; } } }'
        new MapperRunner().run([mapper.toString().replaceAll('(?<![\\w.])Map<', 'java.util.Map<'), A, C], 'change', argument)
    }
}
