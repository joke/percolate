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
        'List<A>'                 | 'List<C>'           | JOIN   | FLAT                           || '[C1, C2]'                         | '[Cj2]'
        'List<A>'                 | 'List<Optional<C>>' | ''     | FLAT                           || '[Optional[C1], Optional[C2]]'     | null
        'List<A>'                 | 'List<List<C>>'     | ''     | FLAT                           || '[[C1], [C2]]'                     | REFUSED
        'List<A>'                 | 'List<List<A>>'     | ''     | FLAT                           || '[[A1], [A2]]'                     | '[[A1, A2]]'
        'List<A>'                 | 'List<List<C>>'     | TWICE  | FLAT                           || '[[C1, C1], [C2, C2]]'             | null
        'List<List<A>>'           | 'List<List<C>>'     | ''     | NESTED                         || '[[C1], [C2, C3]]'                 | null
        '@Nullable List<List<A>>' | 'List<List<C>>'     | ''     | NESTED                         || REFUSED                            | '[[C1, C2, C3]]'
        '@Nullable List<List<A>>' | '@Nullable List<List<C>>' | '' | NESTED                       || '[[C1], [C2, C3]]'                 | null
        'List<List<A>>'           | 'List<C>'           | ''     | NESTED                         || REFUSED                            | '[C1, C2, C3]'
        'List<List<A>>'           | 'List<C>'           | FIRST  | NESTED                         || '[C1, C2]'                         | null
        'List<List<A>>'           | 'List<C>'           | ALL    | NESTED                         || REFUSED                            | null
        'List<List<A>>'           | 'Optional<Set<C>>'  | ''     | NESTED                         || REFUSED                            | 'Optional[[C1, C2, C3]]'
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
        'Set<Integer>'            | 'List<Long>'        | OTHER  | 'Set.of(1)'                    || '[1]'                              | REFUSED
        '@Nullable Integer'       | '@Nullable Optional<Long>' | '' | '1'                         || 'Optional[1]'                      | REFUSED
        'int'                     | 'Number'            | ''     | '1'                            || '1'                                | REFUSED
        'String'                  | 'Object'            | LENGTH | '"abc"'                        || 'abc'                              | '3'

        difference = today ? ", today ${today}" : ''
    }
}
