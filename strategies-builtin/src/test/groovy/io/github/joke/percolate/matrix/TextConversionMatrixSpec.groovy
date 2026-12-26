package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.MapperRunners.map
import static io.github.joke.percolate.matrix.MapperRunners.mapProperty
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * A simple type to a text and from a text, without a declaration, and beside the methods of the author.
 */
@Tag('integration')
class TextConversionMatrixSpec extends Specification {

    private static final String ID = '123e4567-e89b-12d3-a456-426614174000'

    def '#type #argument becomes the text #expected'() {
        expect:
        map("String map(${type} a);", argument) == expected

        where:
        type                   | argument                          | expected
        'byte'                 | '(byte) 7'                        | '7'
        'short'                | '(short) 7'                       | '7'
        'int'                  | '7'                               | '7'
        'long'                 | '7L'                              | '7'
        'float'                | '1.5f'                            | '1.5'
        'double'               | '1.5d'                            | '1.5'
        'boolean'              | 'true'                            | 'true'
        'char'                 | "'A'"                             | 'A'
        'Byte'                 | 'Byte.valueOf((byte) 7)'          | '7'
        'Short'                | 'Short.valueOf((short) 7)'        | '7'
        'Integer'              | '7'                               | '7'
        'Long'                 | '7L'                              | '7'
        'Float'                | '1.5f'                            | '1.5'
        'Double'               | '1.5d'                            | '1.5'
        'Boolean'              | 'false'                           | 'false'
        'Character'            | "'A'"                             | 'A'
        'java.math.BigInteger' | 'java.math.BigInteger.TEN'        | '10'
        'java.math.BigDecimal' | 'new java.math.BigDecimal("1.50")' | '1.50'
        'Status'               | 'Status.ACTIVE'                   | 'ACTIVE'
        'java.util.UUID'       | "java.util.UUID.fromString(\"${ID}\")" | ID
        'java.net.URI'         | 'java.net.URI.create("a/b")'      | 'a/b'
        'java.util.Locale'     | 'java.util.Locale.GERMANY'        | 'de-DE'
    }

    def 'the text #text becomes #type #expected'() {
        expect:
        map("${type} map(String a);", "\"${text}\"") == expected

        where:
        type                   | text     | expected
        'byte'                 | '7'      | '7'
        'short'                | '7'      | '7'
        'int'                  | '7'      | '7'
        'long'                 | '7'      | '7'
        'float'                | '1.5'    | '1.5'
        'double'               | '1.5'    | '1.5'
        'Byte'                 | '7'      | '7'
        'Short'                | '7'      | '7'
        'Integer'              | '7'      | '7'
        'Long'                 | '7'      | '7'
        'Float'                | '1.5'    | '1.5'
        'Double'               | '1.5'    | '1.5'
        'java.math.BigInteger' | '10'     | '10'
        'java.math.BigDecimal' | '1.50'   | '1.50'
        'Status'               | 'ACTIVE' | 'status ACTIVE'
        'java.util.UUID'       | ID       | ID
        'java.net.URI'         | 'a/b'    | 'a/b'
        'java.util.Locale'     | 'de-DE'  | 'de_DE'
        'int'                  | '12a'    | 'throws NumberFormatException'
        'Integer'              | ''       | 'throws NumberFormatException'
        'byte'                 | '999'    | 'throws NumberFormatException'
        'short'                | 'x'      | 'throws NumberFormatException'
        'long'                 | 'x'      | 'throws NumberFormatException'
        'float'                | 'x'      | 'throws NumberFormatException'
        'double'               | 'x'      | 'throws NumberFormatException'
        'java.math.BigInteger' | '1.5'    | 'throws NumberFormatException'
        'java.math.BigDecimal' | 'x'      | 'throws NumberFormatException'
        'Status'               | 'active' | 'throws IllegalArgumentException'
        'java.util.UUID'       | 'x'      | 'throws IllegalArgumentException'
        'java.net.URI'         | 'a b'    | 'throws IllegalArgumentException'
        'java.util.Locale'     | 'de_DE'  | 'throws IllformedLocaleException'
    }

    def '#source to #target for #argument gives #expected'() {
        expect:
        map("${target} map(${source} a);", argument) == expected

        where:
        source                    | target                    | argument                                        | expected
        'List<java.util.UUID>'    | 'List<String>'            | "List.of(java.util.UUID.fromString(\"${ID}\"))" | "[${ID}]"
        'List<String>'            | 'List<java.util.UUID>'    | "List.of(\"${ID}\")"                            | "[${ID}]"
        'Status[]'                | 'List<String>'            | 'new Status[] {Status.CLOSED}'                  | '[CLOSED]'
        'Optional<Integer>'       | 'Optional<String>'        | 'Optional.of(7)'                                | 'Optional[7]'
        'Optional<String>'        | 'Optional<Integer>'       | 'Optional.of("7")'                              | 'Optional[7]'
        'Optional<String>'        | 'Optional<Integer>'       | 'Optional.empty()'                              | 'Optional.empty'
        'String'                  | 'Optional<Status>'        | '"ACTIVE"'                                      | 'Optional[status ACTIVE]'
        'java.util.@Nullable UUID' | '@Nullable String'       | 'null'                                          | 'null'
        '@Nullable String'        | '@Nullable Integer'       | 'null'                                          | 'null'
        '@Nullable Integer'       | 'Optional<String>'        | '7'                                             | 'Optional[7]'
    }

    def 'the property #source to #target with #members for #argument gives #expected'() {
        expect:
        mapProperty(source, target, argument, members) == expected

        where:
        source              | target   | members                | argument | expected
        '@Nullable Integer' | 'String' | 'defaultValue = "no"'  | 'null'   | 'no'
        '@Nullable Integer' | 'String' | 'defaultValue = "no"'  | '7'      | '7'
        '@Nullable String'  | 'int'    | 'defaultValue = "0"'   | 'null'   | '0'
        '@Nullable String'  | 'int'    | 'defaultValue = "0"'   | '"7"'    | '7'
        '@Nullable String'  | 'int'    | 'defaultValue = "0"'   | '""'     | 'throws NumberFormatException'
        '@Nullable String'  | 'Status' | 'defaultValue = "CLOSED"' | 'null' | 'status CLOSED'
    }

    def 'a text never becomes a #target'() {
        expect:
        map("${target} map(String a);", '"true"') == REFUSED

        where:
        target << ['boolean', 'Boolean', 'char', 'Character']
    }

    def '#method gives #expected'() {
        expect:
        map(method, argument) == expected

        where:
        method | argument | expected

        // Only the source itself becomes a text.
        'String map(A a); default Status of(A a) { return Status.ACTIVE; }' | 'new A(1)' | REFUSED
        '@Map(source = "a", using = "of") String map(A a); default Status of(A a) { return Status.CLOSED; }' | 'new A(1)' | 'CLOSED'
        // A text can feed the argument of a method.
        'Money map(String a); default Money of(int cents) { return new Money("of " + cents); }' | '"5"' | 'of 5'
        // A @MapEnum has no effect on a conversion from a text.
        '@MapEnum(source = "ACTIVE", target = "CLOSED") Status map(String a);' | '"ACTIVE"' | REFUSED
        // Enums are not connected through their names.
        'Other map(Status a);' | 'Status.ACTIVE' | REFUSED

        // A method for the pair wins.
        'String map(java.util.UUID a); default String shortId(java.util.UUID id) { return "short"; }' | "java.util.UUID.fromString(\"${ID}\")" | 'short'
        // Two methods and an unboxing win.
        'String map(Integer a); default Cents of(int value) { return new Cents(value); } default String show(Cents cents) { return "cents " + cents.value; }' | '7' | 'cents 7'
        // A route without a parse wins over a shorter one with a parse.
        'Money map(String a); default Money of(int cents) { return new Money("of " + cents); } default Name name(String s) { return new Name(s); } default Money price(Name n) { return new Money("price " + n.value); }' | '"5"' | 'price 5'
        'long map(String a); default int parse(String s) { return 42; }' | '"5"' | '42'
    }
}
