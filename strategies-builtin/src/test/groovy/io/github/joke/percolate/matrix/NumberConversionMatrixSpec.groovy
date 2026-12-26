package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.MapperRunners.map
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * A number to {@code BigInteger} and {@code BigDecimal}, without a declaration, and beside the methods of the author.
 */
@Tag('integration')
class NumberConversionMatrixSpec extends Specification {

    def '#source #argument becomes the #target #expected'() {
        expect:
        map("${target} map(${source} a);", argument) == expected

        where:
        source                 | argument                   | target                 | expected
        'byte'                 | '(byte) 5'                 | 'java.math.BigInteger' | '5'
        'short'                | '(short) 5'                | 'java.math.BigInteger' | '5'
        'char'                 | "'A'"                      | 'java.math.BigInteger' | '65'
        'int'                  | '5'                        | 'java.math.BigInteger' | '5'
        'long'                 | '5L'                       | 'java.math.BigInteger' | '5'
        'Byte'                 | 'Byte.valueOf((byte) 5)'   | 'java.math.BigInteger' | '5'
        'Short'                | 'Short.valueOf((short) 5)' | 'java.math.BigInteger' | '5'
        'Character'            | "'A'"                      | 'java.math.BigInteger' | '65'
        'Integer'              | '5'                        | 'java.math.BigInteger' | '5'
        'Long'                 | '5L'                       | 'java.math.BigInteger' | '5'
        // The route through long is total, so it wins over the one through double, which would give 5.0.
        'byte'                 | '(byte) 5'                 | 'java.math.BigDecimal' | '5'
        'short'                | '(short) 5'                | 'java.math.BigDecimal' | '5'
        'char'                 | "'A'"                      | 'java.math.BigDecimal' | '65'
        'int'                  | '5'                        | 'java.math.BigDecimal' | '5'
        'long'                 | '5L'                       | 'java.math.BigDecimal' | '5'
        'Byte'                 | 'Byte.valueOf((byte) 5)'   | 'java.math.BigDecimal' | '5'
        'Short'                | 'Short.valueOf((short) 5)' | 'java.math.BigDecimal' | '5'
        'Character'            | "'A'"                      | 'java.math.BigDecimal' | '65'
        'Integer'              | '5'                        | 'java.math.BigDecimal' | '5'
        'Long'                 | '5L'                       | 'java.math.BigDecimal' | '5'
        'java.math.BigInteger' | 'java.math.BigInteger.TEN' | 'java.math.BigDecimal' | '10'
        // A float gives its own shortest text, and not the one of the double with the same value.
        'float'                | '0.1f'                     | 'java.math.BigDecimal' | '0.1'
        'Float'                | '0.1f'                     | 'java.math.BigDecimal' | '0.1'
        'double'               | '0.1d'                     | 'java.math.BigDecimal' | '0.1'
        'Double'               | '0.1d'                     | 'java.math.BigDecimal' | '0.1'
        'float'                | 'Float.NaN'                | 'java.math.BigDecimal' | 'throws NumberFormatException'
        'float'                | 'Float.POSITIVE_INFINITY'  | 'java.math.BigDecimal' | 'throws NumberFormatException'
        'double'               | 'Double.NaN'               | 'java.math.BigDecimal' | 'throws NumberFormatException'
        'double'               | 'Double.NEGATIVE_INFINITY' | 'java.math.BigDecimal' | 'throws NumberFormatException'
    }

    def '#source never becomes a #target'() {
        expect:
        map("${target} map(${source} a);", argument) == REFUSED

        where:
        source                 | argument                   | target
        'float'                | '1f'                       | 'java.math.BigInteger'
        'double'               | '1d'                       | 'java.math.BigInteger'
        'java.math.BigDecimal' | 'java.math.BigDecimal.ONE' | 'java.math.BigInteger'
        'java.math.BigDecimal' | 'java.math.BigDecimal.ONE' | 'int'
        'java.math.BigDecimal' | 'java.math.BigDecimal.ONE' | 'double'
        'java.math.BigInteger' | 'java.math.BigInteger.ONE' | 'long'
    }

    def '#method gives #expected'() {
        expect:
        map(method, argument) == expected

        where:
        method | argument | expected
        // A method of the author wins over a conversion of a number, also with more steps.
        'java.math.BigDecimal map(int a); default java.math.BigDecimal of(int v) { return java.math.BigDecimal.TEN; }' | '5' | '10'
        'java.math.BigDecimal map(Integer a); default Cents of(int v) { return new Cents(v); } default java.math.BigDecimal money(Cents c) { return java.math.BigDecimal.TEN; }' | '5' | '10'
        // Also a method for a different pair, followed by a number, wins over the parse of a text.
        'java.math.BigDecimal map(String a); default int parse(String s) { return 42; }' | '"12.50"' | '42'
        'List<java.math.BigDecimal> map(List<Integer> a);' | 'List.of(5)' | '[5]'
    }
}
