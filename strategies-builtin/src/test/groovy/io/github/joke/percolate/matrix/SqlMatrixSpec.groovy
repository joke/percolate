package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * The SQL types of {@code java.sql}: a date and a time have no instant, so {@code toInstant()} of them throws.
 */
@Tag('integration')
class SqlMatrixSpec extends Specification {

    private static final String DATE = 'java.sql.Date.valueOf("2020-01-01")'
    private static final String TIME = 'java.sql.Time.valueOf("10:20:30")'
    private static final String STAMP = 'java.sql.Timestamp.valueOf("2020-01-01 10:20:30.000000123")'

    def '#source to #target of #argument gives #expected'() {
        expect:
        new MapperRunner().run([mapper("${target} map(${source} a);")], 'map', argument) == expected

        where:
        source               | target                  | argument | expected
        'java.sql.Date'      | 'LocalDate'             | DATE     | '2020-01-01'
        'java.sql.Date'      | 'LocalDateTime'         | DATE     | '2020-01-01T00:00'
        'java.sql.Time'      | 'LocalTime'             | TIME     | '10:20:30'
        'java.sql.Timestamp' | 'LocalDateTime'         | STAMP    | '2020-01-01T10:20:30.000000123'
    }

    def 'a #source gives the same point in time as the #target'() {
        def method = "default boolean same(${source} a) { return map(a).equals(${expected}); } ${target} map(${source} a);"

        expect:
        new MapperRunner().run([mapper(method)], 'same', argument) == 'true'

        where:
        source               | target                     | argument | expected
        'java.sql.Timestamp' | 'Instant'                  | STAMP    | 'a.toInstant()'
        'java.sql.Date'      | 'Instant'                  | DATE     | 'a.toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant()'
        'java.sql.Date'      | 'java.util.Date'           | DATE     | 'a'
        'java.sql.Timestamp' | 'java.util.Date'           | STAMP    | 'a'
    }

    // Each SQL type is a Date, so more than one formatter must not answer for it.
    def '#source is formatted with a pattern as #expected'() {
        def method = '@Map(source = "a", format = "yyyy-MM-dd") String map(' + source + ' a);'

        expect:
        new MapperRunner().run([mapper(method)], 'map', argument) == expected

        where:
        source               | argument | expected
        'java.util.Date'     | STAMP    | '2020-01-01'
        'java.sql.Date'      | DATE     | '2020-01-01'
        'java.sql.Time'      | TIME     | '1970-01-01'
        'java.sql.Timestamp' | STAMP    | '2020-01-01'
    }

    def 'a mapper of temporal types compiles without the module java.sql'() {
        def source = PercolateCompiler.source(
                'examples.DateMapper',
                'package examples;',
                '@io.github.joke.percolate.Mapper',
                'public interface DateMapper {',
                '    java.time.Instant map(java.util.Date date);',
                '    java.time.LocalDate day(java.time.LocalDateTime time);',
                '    java.time.LocalTime time(java.time.LocalTime time);',
                '    java.util.Date back(java.time.Instant instant);',
                '}')

        expect:
        PercolateCompiler.compileWith(['--limit-modules', 'java.base,java.compiler'], source).errors().empty
    }

    private static String mapper(String method) {
        "@Mapper public interface TheMapper { ${method} }"
    }
}
