package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A method of the mapper for a pair excludes each conversion of the pair, also one of a third party, and also if the
 * method does not fit because of its nullness.
 */
@Tag('integration')
class ExcludedConversionSpec extends Specification {

    def 'no conversion replaces the method: #kind'() {
        def errors = compile(members).errors().collect { summary(it.getMessage(Locale.ROOT)) }

        expect:
        !errors.empty
        errors.every { it.contains('can be null') }

        where:
        kind              | members
        'an enum'         | 'Status map(Other o); default @Nullable Status find(Other o) { return null; }'
        'a date'          | 'java.time.Instant map(java.util.Date d); default java.time.@Nullable Instant at(java.util.Date d) { return null; }'
        'a box'           | 'int map(Integer a); default @Nullable Integer find(Integer v) { return null; }'
        'a widening'      | 'long map(int a); default @Nullable Long find(Object key) { return null; }'
        'a third party'   | 'Money map(Cents c); default @Nullable Money money(Cents c) { return null; }'
    }

    def 'the conversion is used without a method for the pair: #kind'() {
        expect:
        compile(members).errors().empty

        where:
        kind            | members
        'an enum'       | 'Status map(Other o);'
        'a date'        | 'java.time.Instant map(java.util.Date d);'
        'a box'         | 'int map(Integer a);'
        'a widening'    | 'long map(int a); default @Nullable Short find(Object key) { return null; }'
        'a third party' | 'Money map(Cents c);'
    }

    private static compile(final String members) {
        PercolateCompiler.compile(
                PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;'),
                PercolateCompiler.source('m.Status', 'package m;', 'public enum Status { ACTIVE, CLOSED }'),
                PercolateCompiler.source('m.Other', 'package m;', 'public enum Other { CLOSED }'),
                PercolateCompiler.source('m.Money', 'package m;', 'public class Money { public Money(int value) {} }'),
                PercolateCompiler.source('m.Cents', 'package m;', 'public class Cents { public final int value = 1; }'),
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        'import org.jspecify.annotations.Nullable;',
                        '@io.github.joke.percolate.Mapper',
                        "public interface M { ${members} }"))
    }
}
