package io.github.joke.percolate.spi

import java.lang.reflect.InvocationTargetException
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * {@link LiteralCoercion} is one of the few call sites deliberately left outside the {@code ResolveCtx} type-query
 * seam (design {@code type-query-seam} Phase 3 addendum): a static utility with no {@code ResolveCtx} in reach, it
 * reads a raw {@link TypeMirror}'s kind and, for a declared target, its element's qualified name — a single-hop
 * token read, the same shape {@code ValidateNoDuplicateTargetsStageSpec} already mocks without javac. Unit-tested
 * here over mocked {@link TypeMirror}/{@link DeclaredType}/{@link TypeElement} tokens; no javac.
 */
@Tag('unit')
class LiteralCoercionSpec extends Specification {

    def 'String target coerces to the raw value verbatim'() {
        DeclaredType type = Mock()
        TypeElement element = Mock()
        Name name = Mock()

        when:
        def result = LiteralCoercion.coerce('hello', type)

        then:
        2 * type.kind >> TypeKind.DECLARED
        1 * type.asElement() >> element
        1 * element.qualifiedName >> name
        1 * name.toString() >> 'java.lang.String'
        0 * _

        expect:
        result.get().toString() == '"hello"'
    }

    def 'int coerces to a bare literal'() {
        TypeMirror intType = Mock()

        when:
        def result = LiteralCoercion.coerce('7', intType)

        then:
        1 * intType.kind >> TypeKind.INT
        0 * _

        expect:
        result.get().toString() == '7'
    }

    def 'int accepts the minimum and maximum boundary values'() {
        TypeMirror intType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, intType)

        then:
        1 * intType.kind >> TypeKind.INT
        0 * _

        expect:
        result.get().toString() == expected

        where:
        raw           | expected
        '-2147483648' | '-2147483648'
        '2147483647'  | '2147483647'
    }

    def 'int rejects values one past either boundary'() {
        TypeMirror intType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, intType)

        then:
        1 * intType.kind >> TypeKind.INT
        0 * _

        expect:
        !result.present

        where:
        raw << ['-2147483649', '2147483648']
    }

    def 'byte accepts the minimum and maximum boundary values'() {
        TypeMirror byteType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, byteType)

        then:
        1 * byteType.kind >> TypeKind.BYTE
        0 * _

        expect:
        result.get().toString() == expected

        where:
        raw    | expected
        '-128' | '(byte) -128'
        '127'  | '(byte) 127'
    }

    def 'byte rejects values one past either boundary'() {
        TypeMirror byteType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, byteType)

        then:
        1 * byteType.kind >> TypeKind.BYTE
        0 * _

        expect:
        !result.present

        where:
        raw << ['-129', '128']
    }

    def 'short accepts the minimum and maximum boundary values'() {
        TypeMirror shortType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, shortType)

        then:
        1 * shortType.kind >> TypeKind.SHORT
        0 * _

        expect:
        result.get().toString() == expected

        where:
        raw        | expected
        '-32768'   | '(short) -32768'
        '32767'    | '(short) 32767'
    }

    def 'short rejects values one past either boundary'() {
        TypeMirror shortType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, shortType)

        then:
        1 * shortType.kind >> TypeKind.SHORT
        0 * _

        expect:
        !result.present

        where:
        raw << ['-32769', '32768']
    }

    def 'long renders with the L suffix and accepts its boundary values'() {
        TypeMirror longType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, longType)

        then:
        1 * longType.kind >> TypeKind.LONG
        0 * _

        expect:
        result.get().toString() == expected

        where:
        raw                    | expected
        '42'                   | '42L'
        '-9223372036854775808' | '-9223372036854775808L'
        '9223372036854775807'  | '9223372036854775807L'
    }

    def 'long rejects a value that does not parse as a long at all'() {
        TypeMirror longType = Mock()

        when:
        def result = LiteralCoercion.coerce('99999999999999999999', longType)

        then:
        1 * longType.kind >> TypeKind.LONG
        0 * _

        expect:
        !result.present
    }

    def 'a non-numeric string fails integral coercion'() {
        TypeMirror intType = Mock()

        when:
        def result = LiteralCoercion.coerce('not-a-number', intType)

        then:
        1 * intType.kind >> TypeKind.INT
        0 * _

        expect:
        !result.present
    }

    def 'float coerces to a bare literal with the f suffix'() {
        TypeMirror floatType = Mock()

        when:
        def result = LiteralCoercion.coerce('1.5', floatType)

        then:
        1 * floatType.kind >> TypeKind.FLOAT
        0 * _

        expect:
        result.get().toString() == '1.5f'
    }

    def 'float rejects non-finite input'() {
        TypeMirror floatType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, floatType)

        then:
        1 * floatType.kind >> TypeKind.FLOAT
        0 * _

        expect:
        !result.present

        where:
        raw << ['NaN', 'Infinity']
    }

    def 'float rejects text that does not parse as a float'() {
        TypeMirror floatType = Mock()

        when:
        def result = LiteralCoercion.coerce('not-a-float', floatType)

        then:
        1 * floatType.kind >> TypeKind.FLOAT
        0 * _

        expect:
        !result.present
    }

    def 'double coerces to a bare literal'() {
        TypeMirror doubleType = Mock()

        when:
        def result = LiteralCoercion.coerce('1.5', doubleType)

        then:
        1 * doubleType.kind >> TypeKind.DOUBLE
        0 * _

        expect:
        result.get().toString() == '1.5'
    }

    def 'double rejects non-finite input'() {
        TypeMirror doubleType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, doubleType)

        then:
        1 * doubleType.kind >> TypeKind.DOUBLE
        0 * _

        expect:
        !result.present

        where:
        raw << ['NaN', '-Infinity']
    }

    def 'double rejects text that does not parse as a double'() {
        TypeMirror doubleType = Mock()

        when:
        def result = LiteralCoercion.coerce('not-a-double', doubleType)

        then:
        1 * doubleType.kind >> TypeKind.DOUBLE
        0 * _

        expect:
        !result.present
    }

    def 'a wrapper target coerces like its primitive, as a wrapper-typed expression'() {
        DeclaredType type = Mock()
        TypeElement element = Mock()
        Name name = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, type)

        then:
        2 * type.kind >> TypeKind.DECLARED
        1 * type.asElement() >> element
        1 * element.qualifiedName >> name
        1 * name.toString() >> fqn
        0 * _

        expect:
        result.get().toString() == expected

        where:
        fqn                        | raw         | expected
        'java.lang.Integer'        | '7'         | 'java.lang.Integer.valueOf(7)'
        'java.lang.Boolean'        | 'true'      | 'java.lang.Boolean.valueOf(true)'
        'java.lang.Byte'           | '7'         | 'java.lang.Byte.valueOf((byte) 7)'
        'java.lang.Short'          | '7'         | 'java.lang.Short.valueOf((short) 7)'
        'java.lang.Long'           | '7'         | 'java.lang.Long.valueOf(7L)'
        'java.lang.Character'      | 'a'         | "java.lang.Character.valueOf('a')"
        'java.lang.Float'          | '1.5'       | 'java.lang.Float.valueOf(1.5f)'
        'java.lang.Double'         | '1.5'       | 'java.lang.Double.valueOf(1.5)'
    }

    def 'a wrapper target fails coercion when its underlying primitive coercion fails'() {
        DeclaredType type = Mock()
        TypeElement element = Mock()
        Name name = Mock()

        when:
        def result = LiteralCoercion.coerce('not-a-number', type)

        then:
        2 * type.kind >> TypeKind.DECLARED
        1 * type.asElement() >> element
        1 * element.qualifiedName >> name
        1 * name.toString() >> 'java.lang.Integer'
        0 * _

        expect:
        !result.present
    }

    def 'an out-of-scope (enum) target fails coercion'() {
        DeclaredType type = Mock()
        TypeElement element = Mock()
        Name name = Mock()

        when:
        def result = LiteralCoercion.coerce('MONDAY', type)

        then:
        2 * type.kind >> TypeKind.DECLARED
        1 * type.asElement() >> element
        1 * element.qualifiedName >> name
        1 * name.toString() >> 'java.time.DayOfWeek'
        0 * _

        expect:
        !result.present
    }

    def 'a declared target whose element is not a TypeElement fails coercion'() {
        DeclaredType type = Mock()
        Element nonTypeElement = Mock()

        when:
        def result = LiteralCoercion.coerce('x', type)

        then:
        2 * type.kind >> TypeKind.DECLARED
        1 * type.asElement() >> nonTypeElement
        0 * _

        expect:
        result.empty
    }

    def 'a non-primitive, non-declared target fails coercion'() {
        TypeMirror type = Mock()

        when:
        def result = LiteralCoercion.coerce('x', type)

        then:
        2 * type.kind >> TypeKind.TYPEVAR
        0 * _

        expect:
        result.empty
    }

    def 'char accepts exactly one character'() {
        TypeMirror charType = Mock()

        when:
        def result = LiteralCoercion.coerce('a', charType)

        then:
        1 * charType.kind >> TypeKind.CHAR
        0 * _

        expect:
        result.get().toString() == "'a'"
    }

    def 'char rejects multi-character strings and the empty string'() {
        TypeMirror charType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, charType)

        then:
        1 * charType.kind >> TypeKind.CHAR
        0 * _

        expect:
        !result.present

        where:
        raw << ['AB', '']
    }

    def 'char escapes the special Java escape characters'() {
        TypeMirror charType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, charType)

        then:
        1 * charType.kind >> TypeKind.CHAR
        0 * _

        expect:
        result.get().toString() == expected

        where:
        raw    | expected
        "'"    | "'\\''"
        '\\'   | "'\\\\'"
        '\n'   | "'\\n'"
        '\r'   | "'\\r'"
        '\t'   | "'\\t'"
        '\b'   | "'\\b'"
        '\f'   | "'\\f'"
    }

    def 'char renders the printable-range boundaries verbatim'() {
        TypeMirror charType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, charType)

        then:
        1 * charType.kind >> TypeKind.CHAR
        0 * _

        expect:
        result.get().toString() == expected

        where:
        raw | expected
        ' ' | "' '"
        '~' | "'~'"
    }

    def 'char unicode-escapes a character just outside the printable range on either side'() {
        TypeMirror charType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, charType)

        then:
        1 * charType.kind >> TypeKind.CHAR
        0 * _

        expect:
        result.get().toString() == expected

        where:
        raw                            | expected
        String.valueOf((char) 0x1f)    | "'\\u001f'"
        String.valueOf((char) 0x7f)    | "'\\u007f'"
    }

    def 'boolean accepts only canonical true/false'() {
        TypeMirror booleanType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, booleanType)

        then:
        1 * booleanType.kind >> TypeKind.BOOLEAN
        0 * _

        expect:
        result.get().toString() == raw

        where:
        raw << ['true', 'false']
    }

    def 'boolean rejects non-canonical text'() {
        TypeMirror booleanType = Mock()

        when:
        def result = LiteralCoercion.coerce(raw, booleanType)

        then:
        1 * booleanType.kind >> TypeKind.BOOLEAN
        0 * _

        expect:
        !result.present

        where:
        raw << ['yes', 'True']
    }

    def 'numeric overflow fails rather than truncating'() {
        TypeMirror byteType = Mock()

        when:
        def result = LiteralCoercion.coerce('999', byteType)

        then:
        1 * byteType.kind >> TypeKind.BYTE
        0 * _

        expect:
        !result.present
    }

    def 'the raw string is not whitespace-trimmed'() {
        TypeMirror intType = Mock()
        TypeMirror booleanType = Mock()
        DeclaredType stringType = Mock()
        TypeElement stringElement = Mock()
        Name stringName = Mock()

        when:
        def integerResult = LiteralCoercion.coerce(' 7', intType)
        def booleanResult = LiteralCoercion.coerce(' true', booleanType)
        def stringResult = LiteralCoercion.coerce(' hello ', stringType)

        then:
        1 * intType.kind >> TypeKind.INT
        1 * booleanType.kind >> TypeKind.BOOLEAN
        2 * stringType.kind >> TypeKind.DECLARED
        1 * stringType.asElement() >> stringElement
        1 * stringElement.qualifiedName >> stringName
        1 * stringName.toString() >> 'java.lang.String'
        0 * _

        expect:
        !integerResult.present
        !booleanResult.present
        stringResult.present
    }

    // The @UtilityClass contract: Lombok generates a private constructor that refuses instantiation. Nothing in
    // production calls it, so it is exercised here — the holder is a namespace, and a stray `new LiteralCoercion()` from a
    // future edit must keep failing rather than quietly producing an instance.
    def 'the holder refuses instantiation'() {
        def constructor = LiteralCoercion.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }

    def 'a primitive type has literals: #kind'() {
        TypeMirror type = Mock()

        when:
        def result = LiteralCoercion.hasLiterals(type)

        then:
        _ * type.kind >> kind
        0 * _

        expect:
        result == expected

        where:
        kind           | expected
        TypeKind.INT   | true
        TypeKind.ARRAY | false
    }

    def 'a declared type has literals only if it is one of the known types: #name'() {
        DeclaredType type = Mock()
        TypeElement element = Mock()
        Name qualified = Mock()

        when:
        def result = LiteralCoercion.hasLiterals(type)

        then:
        _ * type.kind >> TypeKind.DECLARED
        _ * type.asElement() >> element
        _ * element.qualifiedName >> qualified
        _ * qualified.contentEquals({ it instanceof String }) >> { String other -> other == name }
        0 * _

        expect:
        result == expected

        where:
        name               | expected
        'java.lang.String' | true
        'examples.Unknown' | false
    }

    def 'a type whose element is no class has no literals'() {
        DeclaredType type = Mock()
        Element element = Mock()

        when:
        def result = LiteralCoercion.hasLiterals(type)

        then:
        _ * type.kind >> TypeKind.DECLARED
        _ * type.asElement() >> element
        0 * _

        expect:
        !result
    }
}
