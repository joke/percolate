package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Vocabulary.A
import static io.github.joke.percolate.matrix.Vocabulary.C
import static io.github.joke.percolate.matrix.Vocabulary.CONVERSION
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * Mappers with more than one generated method. Each method must behave as in a mapper that contains only this method,
 * so each row also runs that mapper. {@code today} is filled only where percolate behaves differently.
 */
@Tag('integration')
class GrowthMatrixSpec extends Specification {

    private static final List<String> TYPES = [
            A,
            C,
            'public class Q { final String name; public Q(String name) { this.name = name; } public String getName() { return name; } }',
            'public class P { final String name; public P(String name) { this.name = name; } public String toString() { return name; } }',
            'public class R extends Q { public R(String name) { super(name); } }',
    ]

    private static final List<String> CONTAINERS = ['List<Long> a(Set<Integer> s);', 'Set<Long> b(List<Integer> s);']
    private static final List<String> NUMBERS = ['long a(Integer v);', 'Long b(int v);']
    private static final List<String> DATES = ['Instant a(OffsetDateTime d);', 'OffsetDateTime b(Instant i);']
    private static final List<String> ZONES = ['ZonedDateTime a(Instant i);', 'Instant b(ZonedDateTime d);']
    private static final List<String> BEANS = ['List<C> toList(List<A> a);', 'Set<C> toSet(List<A> a);']
    private static final List<String> SUPERTYPES = [
            '@Map(target = "name", source = "q.name") P one(Q q);',
            'P two(R r);',
    ]
    private static final List<String> TWINS = [
            '@Map(target = "name", source = "q.name") P plain(Q q);',
            '@Map(target = "name", source = "q.name") @Nullable P optional(@Nullable Q q);',
    ]

    private static final List<String> CONVERTED = ['@Nullable C maybe(@Nullable A a);']

    private static final String BUILDER = '@Map(target = "name", source = "q.name") P one(Q q);'

    private static final String EPOCH = 'Instant.EPOCH'
    private static final String ZONED = 'ZonedDateTime.parse("1970-01-01T00:00Z")'
    private static final String OFFSET = 'OffsetDateTime.parse("1970-01-01T00:00Z")'

    def '#method beside #methods gives #expected#difference'() {
        expect:
        run([methods.find { it.contains(" ${method}(") }], method, argument) == expected
        run(methods, method, argument) == (today ?: expected)

        where:
        methods    | method     | argument                          || expected                        | today
        CONTAINERS | 'a'        | 'Set.of(1)'                       || '[1]'                           | REFUSED
        CONTAINERS | 'b'        | 'List.of(1)'                      || '[1]'                           | REFUSED
        NUMBERS    | 'a'        | '1'                               || '1'                             | REFUSED
        NUMBERS    | 'b'        | '1'                               || '1'                             | REFUSED
        DATES      | 'a'        | OFFSET                            || '1970-01-01T00:00:00Z'          | null
        DATES      | 'b'        | EPOCH                             || '1970-01-01T00:00Z'             | null
        ZONES      | 'a'        | EPOCH                             || '1970-01-01T00:00Z'             | null
        ZONES      | 'b'        | ZONED                             || '1970-01-01T00:00:00Z'          | null
        BEANS      | 'toList'   | 'List.of(new A(1))'               || '[C1]'                          | REFUSED
        BEANS      | 'toSet'    | 'List.of(new A(1))'               || '[C1]'                          | REFUSED
        TWINS      | 'plain'    | 'new Q("x")'                      || 'x'                             | null
        TWINS      | 'optional' | 'new Q("x")'                      || 'x'                             | null
        TWINS      | 'optional' | 'null'                            || 'null'                          | null
        SUPERTYPES | 'one'      | 'new Q("x")'                      || 'x'                             | null
        CONVERTED  | 'maybe'    | 'new A(1)'                        || 'C1'                            | null
        CONVERTED  | 'maybe'    | 'null'                            || 'null'                          | null

        difference = today ? ", today ${today}" : ''
    }

    // The list methods need the method that builds the element, so they are compared with a mapper of these two.
    def '#method with the bean method that it needs gives #expected#difference'() {
        expect:
        run([BUILDER, method].unique(), name, argument) == expected
        run([BUILDER, 'List<P> toList(List<Q> q);', 'Set<P> toSet(List<Q> q);'], name, argument) == (today ?: expected)

        where:
        method                      | name     | argument               || expected | today
        BUILDER                     | 'one'    | 'new Q("x")'           || 'x'      | REFUSED
        'List<P> toList(List<Q> q);' | 'toList' | 'List.of(new Q("x"))'  || '[x]'    | REFUSED
        'Set<P> toSet(List<Q> q);'   | 'toSet'  | 'List.of(new Q("x"))'  || '[x]'    | REFUSED

        difference = today ? ", today ${today}" : ''
    }

    def 'a generated method beside the default method of its pair gives an ambiguity'() {
        expect:
        run(['C one(A a);', 'List<C> toList(List<A> a);'], 'toList', 'List.of(new A(1))') == REFUSED
    }

    def 'a generated method calls a generated method for a supertype'() {
        expect:
        run(SUPERTYPES, 'two', 'new R("y")') == 'y'
    }

    // Alone, the nullable method has no way to build a P, so it is not a row of the table above.
    def 'a nullable method calls its non-null twin for #argument and gives #expected#difference'() {
        expect:
        run([TWINS.first(), '@Nullable P optional(@Nullable Q q);'], method, argument) == (today ?: expected)

        where:
        method     | argument     || expected | today
        'optional' | 'new Q("x")' || 'x'      | REFUSED
        'optional' | 'null'       || 'null'   | REFUSED

        difference = today ? ", today ${today}" : ''
    }

    private static String run(List<String> methods, String method, String argument) {
        def mapper = "@Mapper public interface TheMapper { ${methods.join(' ')} ${CONVERSION} }"
        new MapperRunner().run([mapper] + TYPES, method, argument)
    }
}
