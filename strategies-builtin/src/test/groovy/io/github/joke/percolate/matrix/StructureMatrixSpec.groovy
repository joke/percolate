package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Vocabulary.FLAT
import static io.github.joke.percolate.matrix.Vocabulary.NESTED
import static io.github.joke.percolate.matrix.Vocabulary.ONE
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * The structure of a mapping: containers, {@code Optional} and the methods of the mapper that could take over a part of
 * it. {@code expected} is the intended behaviour. {@code today} is filled only where percolate behaves differently.
 */
@Tag('integration')
class StructureMatrixSpec extends Specification {

    private static final String JOIN = 'default C join(List<A> a) { return new C("j" + a.size()); }'
    private static final String TWICE = 'default List<C> twice(A a) { return List.of(c(a), c(a)); }'
    private static final String FIRST = 'default C first(List<A> a) { return c(a.get(0)); }'
    private static final String ALL = 'List<C> all(List<A> a);'
    private static final String OTHER = 'Set<Long> other(List<Integer> a);'
    private static final String LENGTH = 'default int length(String s) { return s.length(); }'
    private static final String REVERSED = 'default List<A> reversed(List<A> a) { ' +
            'var r = new java.util.ArrayList<A>(a); java.util.Collections.reverse(r); return r; }'
    private static final String NEXT = 'default A next(A a) { return new A(a.id + 1); }'
    private static final String TEXT_OF = 'default String text(A a) { return "t" + a.id; }'
    private static final String NUMBER_OF = 'default int number(A a) { return a.id; }'
    private static final String SORTED = 'default List<A> sorted(@Nullable List<A> a) { return List.of(); }'
    private static final String SORTED_PRESENT = 'default List<A> sorted(List<A> a) { return List.of(); }'
    private static final String TEXT_METHOD = 'default String raw(String s) { return "method"; }'
    private static final String WIDENED = 'default Long wide(Integer i) { return 9L; }'
    private static final String DEEP = 'List.of(List.of(List.of(new A(1))), List.of(List.of(new A(2)), List.of(new A(3))))'

    private static final String JOIN_ARRAY = 'default C join(A[] a) { return new C("j" + a.length); }'
    private static final String JOIN_STREAM = 'default C join(Stream<A> a) { return new C("j" + a.count()); }'
    private static final String FIRST_ARRAY = 'default C first(A[] a) { return c(a[0]); }'

    private static final String STREAM = 'Stream.of(new A(1), new A(2))'
    private static final String ARRAY = 'new A[] {new A(1), new A(2)}'
    private static final String NESTED_ARRAY = 'new A[][] {{new A(1)}, {new A(2), new A(3)}}'
    private static final String NESTED_STREAM = 'Stream.of(Stream.of(new A(1)), Stream.of(new A(2), new A(3)))'
    private static final String SET = 'new LinkedHashSet<>(List.of(new A(1), new A(2)))'
    private static final String OPTIONAL = 'Optional.of(new A(1))'
    private static final String OPTIONAL_LIST = 'Optional.of(List.of(new A(1)))'

    def '#source to #target with [#more] gives #expected#difference'() {
        expect:
        Vocabulary.run(source, target, more, argument) == (today ?: expected)

        where:
        source                    | target              | more   | argument                       || expected                           | today
        'List<A>'                 | 'List<A>'           | ''     | FLAT                           || '[A1, A2]'                         | null
        'List<A>'                 | 'List<C>'           | ''     | FLAT                           || '[C1, C2]'                         | null
        'Set<A>'                  | 'List<C>'           | ''     | SET                            || '[C1, C2]'                         | null
        'List<A>'                 | 'C[]'               | ''     | FLAT                           || '[C1, C2]'                         | null
        'List<A>'                 | 'List<C>'           | JOIN   | FLAT                           || '[C1, C2]'                         | null
        'List<A>'                 | 'List<Optional<C>>' | ''     | FLAT                           || '[Optional[C1], Optional[C2]]'     | null
        'List<A>'                 | 'List<List<C>>'     | ''     | FLAT                           || '[[C1], [C2]]'                     | null
        'List<A>'                 | 'List<List<A>>'     | ''     | FLAT                           || '[[A1], [A2]]'                     | null
        'List<A>'                 | 'List<List<C>>'     | TWICE  | FLAT                           || '[[C1, C1], [C2, C2]]'             | null
        'List<List<A>>'           | 'List<List<C>>'     | ''     | NESTED                         || '[[C1], [C2, C3]]'                 | null
        '@Nullable List<List<A>>' | 'List<List<C>>'     | ''     | NESTED                         || REFUSED                            | null
        '@Nullable List<List<A>>' | '@Nullable List<List<C>>' | '' | NESTED                       || '[[C1], [C2, C3]]'                 | null
        'List<List<A>>'           | 'List<C>'           | ''     | NESTED                         || REFUSED                            | null
        'List<List<A>>'           | 'List<C>'           | FIRST  | NESTED                         || '[C1, C2]'                         | null
        'List<List<A>>'           | 'List<C>'           | ALL    | NESTED                         || REFUSED                            | null
        'List<List<A>>'           | 'Optional<Set<C>>'  | ''     | NESTED                         || REFUSED                            | null
        'List<A>'                 | 'Optional<List<C>>' | ''     | FLAT                           || 'Optional[[C1, C2]]'               | null
        'List<A>'                 | 'C'                 | ''     | FLAT                           || REFUSED                            | null
        'List<A>'                 | 'Optional<C>'       | ''     | FLAT                           || REFUSED                            | null
        'A'                       | 'List<C>'           | ''     | ONE                            || '[C1]'                             | null
        'A'                       | 'Optional<C>'       | ''     | ONE                            || 'Optional[C1]'                     | null
        'Optional<A>'             | 'Optional<C>'       | ''     | OPTIONAL                       || 'Optional[C1]'                     | null
        'Optional<A>'             | 'Optional<List<C>>' | ''     | OPTIONAL                       || 'Optional[[C1]]'                   | null
        'Optional<A>'             | 'List<C>'           | ''     | OPTIONAL                       || REFUSED                            | null
        'Optional<List<A>>'       | 'List<C>'           | ''     | OPTIONAL_LIST                  || REFUSED                            | null
        'List<Optional<A>>'       | 'List<C>'           | ''     | 'List.of(Optional.of(new A(1)))' || REFUSED                          | null
        'Set<Integer>'            | 'List<Long>'        | OTHER  | 'Set.of(1)'                    || '[1]'                              | null
        '@Nullable Integer'       | '@Nullable Optional<Long>' | '' | '1'                         || 'Optional[1]'                      | null
        'int'                     | 'Number'            | ''     | '1'                            || '1'                                | null
        'String'                  | 'Object'            | LENGTH | '"abc"'                        || 'abc'                              | null
        'Stream<A>'               | 'List<C>'           | ''     | STREAM                         || '[C1, C2]'                         | null
        'A[]'                     | 'List<C>'           | ''     | ARRAY                          || '[C1, C2]'                         | null
        'List<A>'                 | 'Stream<C>'         | ''     | FLAT                           || '[C1, C2]'                         | null
        'Stream<A>'               | 'Stream<C>'         | ''     | STREAM                         || '[C1, C2]'                         | null
        'A[]'                     | 'C[]'               | ''     | ARRAY                          || '[C1, C2]'                         | null
        'A[]'                     | 'A[]'               | ''     | ARRAY                          || '[A1, A2]'                         | null
        'List<A>'                 | 'A[]'               | ''     | FLAT                           || '[A1, A2]'                         | null
        'A[][]'                   | 'C[][]'             | ''     | NESTED_ARRAY                   || '[[C1], [C2, C3]]'                 | null
        'Stream<Stream<A>>'       | 'List<List<C>>'     | ''     | NESTED_STREAM                  || '[[C1], [C2, C3]]'                 | null
        'List<List<A>>'           | 'Stream<Stream<C>>' | ''     | NESTED                         || '[[C1], [C2, C3]]'                 | null
        'List<A>'                 | 'C[][]'             | ''     | FLAT                           || '[[C1], [C2]]'                     | null
        'A[]'                     | 'List<List<C>>'     | ''     | ARRAY                          || '[[C1], [C2]]'                     | null
        'Stream<A>'               | 'List<List<C>>'     | ''     | STREAM                         || '[[C1], [C2]]'                     | null
        'A[][]'                   | 'List<C>'           | ''     | NESTED_ARRAY                   || REFUSED                            | null
        'Stream<Stream<A>>'       | 'List<C>'           | ''     | NESTED_STREAM                  || REFUSED                            | null
        'List<List<A>>'           | 'C[]'               | ''     | NESTED                         || REFUSED                            | null
        'List<List<A>>'           | 'Stream<C>'         | ''     | NESTED                         || REFUSED                            | null
        'A'                       | 'Stream<C>'         | ''     | ONE                            || '[C1]'                             | null
        'A'                       | 'C[]'               | ''     | ONE                            || '[C1]'                             | null
        'Stream<A>'               | 'C'                 | ''     | STREAM                         || REFUSED                            | null
        'A[]'                     | 'C'                 | ''     | ARRAY                          || REFUSED                            | null
        'Stream<A>'               | 'Optional<C>'       | ''     | STREAM                         || REFUSED                            | null
        'Stream<A>'               | 'Optional<List<C>>' | ''     | STREAM                         || 'Optional[[C1, C2]]'               | null
        'A[]'                     | 'Optional<C[]>'     | ''     | ARRAY                          || 'Optional[[C1, C2]]'               | null
        'Optional<A>'             | 'Stream<C>'         | ''     | OPTIONAL                       || REFUSED                            | null
        'Optional<A>'             | 'C[]'               | ''     | OPTIONAL                       || REFUSED                            | null
        'List<Optional<A>>'       | 'C[]'               | ''     | 'List.of(Optional.of(new A(1)))' || REFUSED                          | null
        'A[]'                     | 'C[]'               | JOIN_ARRAY | ARRAY                      || '[C1, C2]'                         | null
        'Stream<A>'               | 'List<C>'           | JOIN_STREAM | STREAM                    || '[C1, C2]'                         | null
        'A[][]'                   | 'C[]'               | FIRST_ARRAY | NESTED_ARRAY              || '[C1, C2]'                         | null
        'Set<Integer>'            | 'List<Long>'        | ''     | 'Set.of(1)'                    || '[1]'                              | null
        'String'                  | 'Object'            | ''     | '"abc"'                        || 'abc'                              | null
        'A[][]'                   | 'C[]'               | ''     | NESTED_ARRAY                   || REFUSED                            | null

        'A'                       | 'A'                 | NEXT   | ONE                            || 'A1'                               | null
        'List<A>'                 | 'List<A>'           | REVERSED | FLAT                         || '[A1, A2]'                         | null
        'List<List<List<A>>>'     | 'List<List<List<C>>>' | ''   | DEEP                           || '[[[C1]], [[C2], [C3]]]'           | null
        'List<List<List<A>>>'     | 'List<List<C>>'     | ''     | DEEP                           || REFUSED                            | null
        'List<List<List<A>>>'     | 'List<C>'           | ''     | DEEP                           || REFUSED                            | null

        // The content of a wrapper in a lambda has the declared type, also if the value has a subtype of it.
        '@Nullable A'             | '@Nullable List<Object>'         | '' | ONE                       || '[A1]'                             | null
        '@Nullable A'             | '@Nullable Set<Object>'          | '' | ONE                       || '[A1]'                             | null
        '@Nullable A'             | '@Nullable Stream<Object>'       | '' | ONE                       || '[A1]'                             | null
        '@Nullable A'             | '@Nullable Optional<Object>'     | '' | ONE                       || 'Optional[A1]'                     | null
        'Optional<A>'             | '@Nullable List<Object>'         | '' | OPTIONAL                  || '[A1]'                             | null
        '@Nullable A'             | '@Nullable List<List<Object>>'   | '' | ONE                       || '[[A1]]'                           | null
        '@Nullable A'             | '@Nullable List<CharSequence>'   | TEXT_OF   | ONE                || '[t1]'                             | null
        '@Nullable A'             | '@Nullable List<List<CharSequence>>' | TEXT_OF | ONE              || '[[t1]]'                           | null
        '@Nullable A'             | '@Nullable List<Number>'         | NUMBER_OF | ONE                || '[1]'                              | null
        '@Nullable Integer'       | '@Nullable List<Number>'         | '' | '1'                       || '[1]'                              | null

        // Equal types: no method is called, also not for a copy that a value can be absent for.
        '@Nullable List<A>'       | '@Nullable List<A>' | SORTED         | FLAT                        || '[A1, A2]'                         | null
        '@Nullable List<A>'       | '@Nullable List<A>' | SORTED         | 'null'                      || 'null'                             | null
        '@Nullable List<A>'       | '@Nullable List<A>' | SORTED_PRESENT | FLAT                        || '[A1, A2]'                         | null
        'List<A>'                 | '@Nullable List<A>' | SORTED_PRESENT | FLAT                        || '[A1, A2]'                         | null
        '@Nullable A[]'           | '@Nullable A[]'     | ''             | ARRAY                       || '[A1, A2]'                         | null

        // A supertype of the source takes the value itself before a method that only fits.
        'A'                       | 'Object'            | ''             | ONE                         || 'A1'                               | null
        'String'                  | 'CharSequence'      | TEXT_METHOD    | '"raw"'                     || 'raw'                              | null
        'Integer'                 | 'Number'            | WIDENED        | '1'                         || '1'                                | null

        // An absent value gives null for a container that can be null, not an empty container.
        '@Nullable A'             | '@Nullable List<C>'     | ''         | 'null'                      || 'null'                             | null
        '@Nullable A'             | '@Nullable Set<C>'      | ''         | 'null'                      || 'null'                             | null
        '@Nullable A'             | '@Nullable Optional<C>' | ''         | 'null'                      || 'null'                             | null
        'Optional<A>'             | '@Nullable Stream<C>'   | ''         | 'Optional.empty()'          || 'null'                             | null

        difference = today ? ", today ${today}" : ''
    }
}
