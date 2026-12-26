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

    private static final String SHORT_YEAR = 'defaultValue = "01.01.20", format = "dd.MM.yy"'
    private static final String ZERO = 'defaultValue = "0"'
    private static final String FIVE = 'defaultValue = "5"'

    // Two methods that have nothing to do with the property: one of them shortens the number.
    private static final String ROUND_TRIP = 'default java.math.BigDecimal parse(String s) { return new java.math.BigDecimal(s); } ' +
            'default String show(java.math.BigDecimal b) { return b.setScale(2, java.math.RoundingMode.DOWN).toString(); }'
    private static final String PARSE = 'default int parse(String s) { return Integer.parseInt(s) + 100; }'

    // Methods whose author accepts null, and one whose author does not.
    private static final String ACCEPTS = 'default C conv(@Nullable A a) { return new C(a == null ? "-" : "+" + a.id); }'
    private static final String EXACT = ACCEPTS + ' default @Nullable C exact(@Nullable A a) { return new C(a == null ? "x-" : "x+"); }'
    private static final String TWICE = ACCEPTS + ' default C again(@Nullable A a) { return new C("again"); }'
    private static final String WIDE = 'default C wide(@Nullable Object a) { return new C("wide"); }'
    private static final String TEXT = 'default C parse(String s) { return new C("p" + s); }'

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
        '@Nullable List<List<A>>' | 'List<List<C>>'           | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || REFUSED                          | null
        '@Nullable List<List<A>>' | 'List<List<C>>'           | 'null'                                                                 || REFUSED                          | null
        '@Nullable List<List<A>>' | '@Nullable List<List<C>>' | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || '[[C1], [C2, C3]]'               | null
        '@Nullable List<List<A>>' | '@Nullable List<List<C>>' | 'null'                                                                 || 'null'                           | null
        '@Nullable List<List<A>>' | 'Optional<List<List<C>>>' | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || 'Optional[[[C1], [C2, C3]]]'     | null
        '@Nullable List<List<A>>' | 'Optional<List<List<C>>>' | 'null'                                                                 || 'Optional.empty'                 | null
        'Optional<List<List<A>>>' | 'List<List<C>>'           | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || REFUSED                          | null
        'Optional<List<List<A>>>' | '@Nullable List<List<C>>' | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || '[[C1], [C2, C3]]'               | null
        'Optional<List<List<A>>>' | '@Nullable List<List<C>>' | 'Optional.empty()'                                                     || 'null'                           | null
        'Optional<List<List<A>>>' | 'Optional<List<List<C>>>' | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || 'Optional[[[C1], [C2, C3]]]'     | null
        'Optional<List<List<A>>>' | 'Optional<List<List<C>>>' | 'Optional.empty()'                                                     || 'Optional.empty'                 | null
        '@Nullable A'             | 'List<C>'                 | 'new A(1)'                                                             || REFUSED                          | null
        '@Nullable A'             | 'List<C>'                 | 'null'                                                                 || REFUSED                          | null
        'List<@Nullable A>'       | 'List<C>'                 | 'Arrays.asList(new A(1), null)'                                        || REFUSED                          | null
        'List<@Nullable A>'       | 'List<@Nullable C>'       | 'Arrays.asList(new A(1), null)'                                        || '[C1, null]'                     | null
        'List<@Nullable A>'       | 'List<Optional<C>>'       | 'Arrays.asList(new A(1), null)'                                        || '[Optional[C1], Optional.empty]' | null
        'List<Optional<A>>'       | 'List<@Nullable C>'       | 'List.of(Optional.of(new A(1)), Optional.empty())'                     || '[C1, null]'                     | null
        'List<@Nullable List<A>>' | 'List<List<C>>'           | 'Arrays.asList(List.of(new A(1)), null)'                               || REFUSED                          | null
        'List<@Nullable List<A>>' | 'List<@Nullable List<C>>' | 'Arrays.asList(List.of(new A(1)), null)'                               || '[[C1], null]'                   | null
        'Optional<Optional<A>>'   | 'C'                       | 'Optional.of(Optional.of(new A(1)))'                                   || REFUSED                          | null
        'Optional<Optional<A>>'   | 'Optional<C>'             | 'Optional.of(Optional.of(new A(1)))'                                   || 'Optional[C1]'                   | null
        'Optional<Optional<A>>'   | 'Optional<C>'             | 'Optional.of(Optional.empty())'                                        || 'Optional.empty'                 | null
        'Optional<Optional<A>>'   | 'Optional<Optional<C>>'   | 'Optional.of(Optional.empty())'                                        || 'Optional[Optional.empty]'       | null
        'Optional<Optional<A>>'   | '@Nullable C'             | 'Optional.of(Optional.of(new A(1)))'                                   || 'C1'                             | null
        '@Nullable Optional<A>'   | 'C'                       | 'Optional.of(new A(1))'                                                || REFUSED                          | null
        '@Nullable Optional<A>'   | 'Optional<C>'             | 'Optional.of(new A(1))'                                                || 'Optional[C1]'                   | null
        '@Nullable Optional<A>'   | 'Optional<C>'             | 'null'                                                                 || 'Optional.empty'                 | null
        '@Nullable Optional<A>'   | 'Optional<C>'             | 'Optional.empty()'                                                     || 'Optional.empty'                 | null
        '@Nullable Optional<A>'   | '@Nullable C'             | 'Optional.of(new A(1))'                                                || 'C1'                             | null
        '@Nullable Optional<A>'   | '@Nullable C'             | 'null'                                                                 || 'null'                           | null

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
        '@Nullable List<List<A>>' | 'List<List<C>>'           | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || REFUSED                      | null
        '@Nullable List<List<A>>' | 'List<List<C>>'           | 'null'                                                                 || REFUSED                          | null
        '@Nullable List<List<A>>' | '@Nullable List<List<C>>' | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || '[[C1], [C2, C3]]'           | null
        '@Nullable List<List<A>>' | '@Nullable List<List<C>>' | 'null'                                                                 || 'null'                       | null
        '@Nullable List<List<A>>' | 'Optional<List<List<C>>>' | 'List.of(List.of(new A(1)), List.of(new A(2), new A(3)))'              || 'Optional[[[C1], [C2, C3]]]' | null
        '@Nullable List<List<A>>' | 'Optional<List<List<C>>>' | 'null'                                                                 || 'Optional.empty'             | null
        'Optional<List<List<A>>>' | 'List<List<C>>'           | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || REFUSED                      | null
        'Optional<List<List<A>>>' | '@Nullable List<List<C>>' | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || '[[C1], [C2, C3]]'           | null
        'Optional<List<List<A>>>' | '@Nullable List<List<C>>' | 'Optional.empty()'                                                     || 'null'                       | null
        'Optional<List<List<A>>>' | 'Optional<List<List<C>>>' | 'Optional.of(List.of(List.of(new A(1)), List.of(new A(2), new A(3))))' || 'Optional[[[C1], [C2, C3]]]' | null
        'Optional<List<List<A>>>' | 'Optional<List<List<C>>>' | 'Optional.empty()'                                                     || 'Optional.empty'             | null
        '@Nullable A'             | 'List<C>'                 | 'new A(1)'                                                             || REFUSED                      | null
        '@Nullable A'             | 'List<C>'                 | 'null'                                                                 || REFUSED                      | null

        difference = today ? ", today ${today}" : ''
    }

    def 'a default with [#members] maps #source to #target of #argument with [#methods] to #expected#difference'() {
        expect:
        Vocabulary.runProperty(source, target, argument, members, methods) == (today ?: expected)

        where:
        source                  | target                 | members          | methods    | argument                          || expected     | today
        '@Nullable LocalDate'   | 'LocalDate'            | SHORT_YEAR       | ''         | 'LocalDate.parse("1950-06-07")'   || '1950-06-07' | null
        '@Nullable LocalDate'   | 'LocalDate'            | SHORT_YEAR       | ''         | 'LocalDate.parse("2010-06-07")'   || '2010-06-07' | null
        '@Nullable LocalDate'   | 'LocalDate'            | SHORT_YEAR       | ''         | 'null'                            || '2020-01-01' | null
        'java.math.BigDecimal'  | 'java.math.BigDecimal' | ZERO             | ROUND_TRIP | 'new java.math.BigDecimal("1.239")' || '1.239'    | null
        'java.math.@Nullable BigDecimal' | 'java.math.BigDecimal' | ZERO    | ROUND_TRIP | 'new java.math.BigDecimal("1.239")' || '1.239'    | null
        'java.math.@Nullable BigDecimal' | 'java.math.BigDecimal' | ZERO    | ROUND_TRIP | 'null'                            || '0'          | null
        '@Nullable Integer'     | 'int'                  | FIVE             | ''         | '3'                               || '3'          | null
        '@Nullable Integer'     | 'int'                  | FIVE             | ''         | 'null'                            || '5'          | null
        '@Nullable String'      | 'int'                  | FIVE             | PARSE      | '"3"'                             || '103'        | null
        '@Nullable String'      | 'int'                  | FIVE             | PARSE      | 'null'                            || '5'          | null

        'Optional<LocalDate>'   | 'LocalDate'            | SHORT_YEAR       | ''         | 'Optional.of(LocalDate.parse("1950-06-07"))' || '1950-06-07' | null
        'Optional<LocalDate>'   | 'LocalDate'            | SHORT_YEAR       | ''         | 'Optional.empty()'                || '2020-01-01' | null
        'Optional<Integer>'     | 'int'                  | FIVE             | ''         | 'Optional.of(3)'                  || '3'          | null
        'Optional<Integer>'     | 'int'                  | FIVE             | ''         | 'Optional.empty()'                || '5'          | null

        difference = today ? ", today ${today}" : ''
    }

    // The method is called with null: a @Nullable target takes its result, which is never null.
    def 'a method maps #source to #target of #argument with [#methods] to #expected#difference'() {
        expect:
        Vocabulary.run(source, target, methods, argument) == (today ?: expected)

        where:
        source              | target                    | methods      | argument                        || expected | today
        '@Nullable A'       | '@Nullable C'             | ACCEPTS      | 'null'                          || 'C-' | null
        '@Nullable A'       | '@Nullable C'             | ACCEPTS      | 'new A(1)'                      || 'C+1' | null
        '@Nullable A'       | '@Nullable C'             | EXACT        | 'null'                          || 'Cx-' | null
        '@Nullable A'       | '@Nullable C'             | TWICE        | 'null'                          || REFUSED | null
        '@Nullable A'       | '@Nullable C'             | ''           | 'null'                          || 'null' | null
        '@Nullable A'       | '@Nullable C'             | ''           | 'new A(1)'                      || 'C1' | null
        '@Nullable A'       | '@Nullable C'             | WIDE         | 'null'                          || 'null' | null
        '@Nullable A'       | 'C'                       | ACCEPTS      | 'null'                          || 'C-' | null
        'List<@Nullable A>' | 'List<@Nullable C>'       | ACCEPTS      | 'Arrays.asList(new A(1), null)' || '[C+1, C-]' | null
        'List<List<@Nullable A>>' | 'List<List<@Nullable C>>' | ACCEPTS | 'List.of(Arrays.asList((A) null))' || '[[C-]]' | null
        '@Nullable A[]'     | '@Nullable C[]'           | ACCEPTS      | '(Object) new A[] {null}'       || '[C-]' | null
        '@Nullable A'       | 'Optional<C>'             | ACCEPTS      | 'null'                          || 'Optional.empty' | null

        difference = today ? ", today ${today}" : ''
    }

    // With a default, an absent value takes the default, and the method with a non-null result is not called with it.
    def 'a default beside a method that accepts null maps #source to #target of #argument to #expected#difference'() {
        expect:
        Vocabulary.runProperty(source, target, argument, 'defaultValue = "d"', "${ACCEPTS} ${TEXT}") == (today ?: expected)

        where:
        source        | target | argument   || expected | today
        '@Nullable A' | 'C'    | 'null'     || 'Cpd'    | null
        '@Nullable A' | 'C'    | 'new A(1)' || 'C1'     | null

        difference = today ? ", today ${today}" : ''
    }
}
