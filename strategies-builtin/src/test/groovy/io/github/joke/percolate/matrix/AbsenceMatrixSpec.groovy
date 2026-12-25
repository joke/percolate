package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * Absence: a source that can be {@code null} or an empty {@code Optional}, with targets that accept the absence and
 * targets that do not. A mapper that does not compile is run with a present value only. {@code today} is filled only
 * where percolate behaves differently.
 */
@Tag('integration')
class AbsenceMatrixSpec extends Specification {

    def '#source to #target of #argument gives #expected#difference'() {
        expect:
        Vocabulary.run(source, target, '', argument) == (today ?: expected)

        where:
        source                    | target                    | argument                                                               || expected                         | today
        '@Nullable A'             | 'C'                       | 'new A(1)'                                                             || REFUSED                          | null
        '@Nullable A'             | '@Nullable C'             | 'new A(1)'                                                             || 'C1'                             | null
        '@Nullable A'             | '@Nullable C'             | 'null'                                                                 || 'null'                           | null
        '@Nullable A'             | 'Optional<C>'             | 'new A(1)'                                                             || 'Optional[C1]'                   | null
        '@Nullable A'             | 'Optional<C>'             | 'null'                                                                 || 'Optional.empty'                 | null
        'Optional<A>'             | 'C'                       | 'Optional.of(new A(1))'                                                || REFUSED                          | null
        'Optional<A>'             | '@Nullable C'             | 'Optional.of(new A(1))'                                                || 'C1'                             | null
        'Optional<A>'             | '@Nullable C'             | 'Optional.empty()'                                                     || 'null'                           | null
        'Optional<A>'             | 'Optional<C>'             | 'Optional.of(new A(1))'                                                || 'Optional[C1]'                   | null
        'Optional<A>'             | 'Optional<C>'             | 'Optional.empty()'                                                     || 'Optional.empty'                 | null
        '@Nullable List<A>'       | 'List<C>'                 | 'List.of(new A(1), new A(2))'                                          || REFUSED                          | null
        '@Nullable List<A>'       | '@Nullable List<C>'       | 'List.of(new A(1), new A(2))'                                          || '[C1, C2]'                       | null
        '@Nullable List<A>'       | '@Nullable List<C>'       | 'null'                                                                 || 'null'                           | null
        '@Nullable List<A>'       | 'Optional<List<C>>'       | 'List.of(new A(1), new A(2))'                                          || 'Optional[[C1, C2]]'             | null
        '@Nullable List<A>'       | 'Optional<List<C>>'       | 'null'                                                                 || 'Optional.empty'                 | null
        'Optional<List<A>>'       | 'List<C>'                 | 'Optional.of(List.of(new A(1), new A(2)))'                             || REFUSED                          | null
        'Optional<List<A>>'       | '@Nullable List<C>'       | 'Optional.of(List.of(new A(1), new A(2)))'                             || '[C1, C2]'                       | null
        'Optional<List<A>>'       | '@Nullable List<C>'       | 'Optional.empty()'                                                     || 'null'                           | null
        'Optional<List<A>>'       | 'Optional<List<C>>'       | 'Optional.of(List.of(new A(1), new A(2)))'                             || 'Optional[[C1, C2]]'             | null
        'Optional<List<A>>'       | 'Optional<List<C>>'       | 'Optional.empty()'                                                     || 'Optional.empty'                 | null
        '@Nullable List<List<A>>' | 'List<List<C>>'           | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || REFUSED                          | '[[C1, C2, C3]]'
        '@Nullable List<List<A>>' | '@Nullable List<List<C>>' | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || '[[C1], [C2, C3]]'               | null
        '@Nullable List<List<A>>' | '@Nullable List<List<C>>' | 'null'                                                                 || 'null'                           | null
        '@Nullable List<List<A>>' | 'Optional<List<List<C>>>' | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || 'Optional[[[C1], [C2, C3]]]'     | null
        '@Nullable List<List<A>>' | 'Optional<List<List<C>>>' | 'null'                                                                 || 'Optional.empty'                 | null
        'Optional<List<List<A>>>' | 'List<List<C>>'           | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || REFUSED                          | null
        'Optional<List<List<A>>>' | '@Nullable List<List<C>>' | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || '[[C1], [C2, C3]]'               | null
        'Optional<List<List<A>>>' | '@Nullable List<List<C>>' | 'Optional.empty()'                                                     || 'null'                           | null
        'Optional<List<List<A>>>' | 'Optional<List<List<C>>>' | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || 'Optional[[[C1], [C2, C3]]]'     | null
        'Optional<List<List<A>>>' | 'Optional<List<List<C>>>' | 'Optional.empty()'                                                     || 'Optional.empty'                 | null
        '@Nullable A'             | 'List<C>'                 | 'new A(1)'                                                             || '[C1]'                           | null
        '@Nullable A'             | 'List<C>'                 | 'null'                                                                 || '[]'                             | null
        'List<@Nullable A>'       | 'List<C>'                 | 'Arrays.asList(new A(1), null)'                                        || REFUSED                          | null
        'List<@Nullable A>'       | 'List<@Nullable C>'       | 'Arrays.asList(new A(1), null)'                                        || '[C1, null]'                     | null
        'List<@Nullable A>'       | 'List<Optional<C>>'       | 'Arrays.asList(new A(1), null)'                                        || '[Optional[C1], Optional.empty]' | null
        'List<Optional<A>>'       | 'List<@Nullable C>'       | 'List.of(Optional.of(new A(1)), Optional.empty())'                     || '[C1, null]'                     | null
        'List<@Nullable List<A>>' | 'List<List<C>>'           | 'Arrays.asList(List.of(new A(1)), null)'                               || REFUSED                          | null
        'List<@Nullable List<A>>' | 'List<@Nullable List<C>>' | 'Arrays.asList(List.of(new A(1)), null)'                               || '[[C1], null]'                   | null

        difference = today ? ", today ${today}" : ''
    }

    def 'the property #source to #target of #argument gives #expected#difference'() {
        expect:
        Vocabulary.runProperty(source, target, argument) == (today ?: expected)

        where:
        source                    | target                    | argument                                                               || expected                     | today
        '@Nullable A'             | 'C'                       | 'new A(1)'                                                             || REFUSED                      | null
        '@Nullable A'             | '@Nullable C'             | 'new A(1)'                                                             || 'C1'                         | null
        '@Nullable A'             | '@Nullable C'             | 'null'                                                                 || 'null'                       | null
        '@Nullable A'             | 'Optional<C>'             | 'new A(1)'                                                             || 'Optional[C1]'               | null
        '@Nullable A'             | 'Optional<C>'             | 'null'                                                                 || 'Optional.empty'             | null
        '@Nullable List<List<A>>' | 'List<List<C>>'           | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || REFUSED                      | '[[C1, C2, C3]]'
        '@Nullable List<List<A>>' | '@Nullable List<List<C>>' | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || '[[C1], [C2, C3]]'           | null
        '@Nullable List<List<A>>' | '@Nullable List<List<C>>' | 'null'                                                                 || 'null'                       | null
        '@Nullable List<List<A>>' | 'Optional<List<List<C>>>' | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || 'Optional[[[C1], [C2, C3]]]' | null
        '@Nullable List<List<A>>' | 'Optional<List<List<C>>>' | 'null'                                                                 || 'Optional.empty'             | null
        'Optional<List<List<A>>>' | 'List<List<C>>'           | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || REFUSED                      | null
        'Optional<List<List<A>>>' | '@Nullable List<List<C>>' | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || '[[C1], [C2, C3]]'           | null
        'Optional<List<List<A>>>' | '@Nullable List<List<C>>' | 'Optional.empty()'                                                     || 'null'                       | null
        'Optional<List<List<A>>>' | 'Optional<List<List<C>>>' | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || 'Optional[[[C1], [C2, C3]]]' | null
        'Optional<List<List<A>>>' | 'Optional<List<List<C>>>' | 'Optional.empty()'                                                     || 'Optional.empty'             | null
        '@Nullable A'             | 'List<C>'                 | 'new A(1)'                                                             || '[C1]'                       | null
        '@Nullable A'             | 'List<C>'                 | 'null'                                                                 || '[]'                         | null

        difference = today ? ", today ${today}" : ''
    }
}
