package io.github.joke.percolate.spi.builtins.text

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind

/** The literals of the primitive types: strict and lossless. */
@Tag('unit')
class PrimitiveLiteralsSpec extends Specification {

    PrimitiveLiterals literals = new PrimitiveLiterals()

    def 'the literal of #text as #kind is #expected'() {
        expect:
        literals.literal(text, kind).map { it.toString() }.orElse(null) == expected

        where:
        kind             | text                   | expected
        TypeKind.BOOLEAN | 'true'                 | 'true'
        TypeKind.BOOLEAN | 'false'                | 'false'
        TypeKind.BOOLEAN | 'yes'                  | null
        TypeKind.BOOLEAN | 'TRUE'                 | null
        TypeKind.BOOLEAN | ' true'                | null
        TypeKind.BYTE    | '7'                    | '(byte) 7'
        TypeKind.BYTE    | '127'                  | '(byte) 127'
        TypeKind.BYTE    | '-128'                 | '(byte) -128'
        TypeKind.BYTE    | '128'                  | null
        TypeKind.BYTE    | '-129'                 | null
        TypeKind.BYTE    | '999'                  | null
        TypeKind.SHORT   | '7'                    | '(short) 7'
        TypeKind.SHORT   | '32767'                | '(short) 32767'
        TypeKind.SHORT   | '-32768'               | '(short) -32768'
        TypeKind.SHORT   | '32768'                | null
        TypeKind.SHORT   | '-32769'               | null
        TypeKind.INT     | '7'                    | '7'
        TypeKind.INT     | '2147483647'           | '2147483647'
        TypeKind.INT     | '-2147483648'          | '-2147483648'
        TypeKind.INT     | '2147483648'           | null
        TypeKind.INT     | '-2147483649'          | null
        TypeKind.INT     | 'not-a-number'         | null
        TypeKind.INT     | ' 7'                   | null
        TypeKind.LONG    | '42'                   | '42L'
        TypeKind.LONG    | '9223372036854775807'  | '9223372036854775807L'
        TypeKind.LONG    | '-9223372036854775808' | '-9223372036854775808L'
        TypeKind.LONG    | '99999999999999999999' | null
        TypeKind.FLOAT   | '1.5'                  | '1.5f'
        TypeKind.FLOAT   | 'NaN'                  | null
        TypeKind.FLOAT   | 'Infinity'             | null
        TypeKind.FLOAT   | 'not-a-float'          | null
        TypeKind.DOUBLE  | '1.5'                  | '1.5'
        TypeKind.DOUBLE  | 'NaN'                  | null
        TypeKind.DOUBLE  | '-Infinity'            | null
        TypeKind.DOUBLE  | 'not-a-double'         | null
        TypeKind.CHAR    | 'a'                    | "'a'"
        TypeKind.CHAR    | ' '                    | "' '"
        TypeKind.CHAR    | '~'                    | "'~'"
        TypeKind.CHAR    | "'"                    | "'\\''"
        TypeKind.CHAR    | '\\'                   | "'\\\\'"
        TypeKind.CHAR    | '\n'                   | "'\\n'"
        TypeKind.CHAR    | '\r'                   | "'\\r'"
        TypeKind.CHAR    | '\t'                   | "'\\t'"
        TypeKind.CHAR    | '\b'                   | "'\\b'"
        TypeKind.CHAR    | '\f'                   | "'\\f'"
        TypeKind.CHAR    | '\u001f'               | "'\\u001f'"
        TypeKind.CHAR    | '\u007f'               | "'\\u007f'"
        TypeKind.CHAR    | 'é'                    | "'\\u00e9'"
        TypeKind.CHAR    | 'AB'                   | null
        TypeKind.CHAR    | ''                     | null
        TypeKind.DECLARED | '1'                   | null
    }
}
