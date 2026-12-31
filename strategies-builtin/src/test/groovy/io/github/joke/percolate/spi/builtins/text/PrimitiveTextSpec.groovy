package io.github.joke.percolate.spi.builtins.text

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.builtins.test.Rendering
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/** The texts of the eight primitive types and their wrappers. */
@Tag('unit')
class PrimitiveTextSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror mirror = Mock()
    TypeUse type = TypeUse.nonNull(mirror)
    PrimitiveText form = new PrimitiveText()

    def 'a primitive type has this form: #kind'() {
        when:
        def matches = form.matches(type, ctx)

        then:
        1 * ctx.kind(type) >> kind
        0 * _

        expect:
        matches

        where:
        kind << [TypeKind.BOOLEAN, TypeKind.BYTE, TypeKind.SHORT, TypeKind.CHAR, TypeKind.INT, TypeKind.LONG,
                 TypeKind.FLOAT, TypeKind.DOUBLE]
    }

    def 'a declared type has this form if it is a wrapper: #name'() {
        when:
        def matches = form.matches(type, ctx)

        then:
        1 * ctx.kind(type) >> TypeKind.DECLARED
        1 * ctx.qualifiedName(type) >> name
        0 * _

        expect:
        matches == expected

        where:
        name                  | expected
        'java.lang.Boolean'   | true
        'java.lang.Byte'      | true
        'java.lang.Short'     | true
        'java.lang.Character' | true
        'java.lang.Integer'   | true
        'java.lang.Long'      | true
        'java.lang.Float'     | true
        'java.lang.Double'    | true
        'java.lang.String'    | false
        'java.util.Date'      | false
    }

    def 'the literal of a primitive type is bare'() {
        when:
        def literal = form.literal('42', type, ctx)

        then:
        1 * ctx.kind(type) >> TypeKind.LONG
        0 * _

        expect:
        literal.get().toString() == '42L'
    }

    def 'the literal of a wrapper is boxed: #name'() {
        when:
        def literal = form.literal(text, type, ctx)

        then:
        1 * ctx.kind(type) >> TypeKind.DECLARED
        1 * ctx.qualifiedName(type) >> name
        0 * _

        expect:
        literal.get().toString() == expected

        where:
        name                  | text   | expected
        'java.lang.Integer'   | '7'    | 'java.lang.Integer.valueOf(7)'
        'java.lang.Boolean'   | 'true' | 'java.lang.Boolean.valueOf(true)'
        'java.lang.Byte'      | '7'    | 'java.lang.Byte.valueOf((byte) 7)'
        'java.lang.Short'     | '7'    | 'java.lang.Short.valueOf((short) 7)'
        'java.lang.Long'      | '7'    | 'java.lang.Long.valueOf(7L)'
        'java.lang.Character' | 'a'    | "java.lang.Character.valueOf('a')"
        'java.lang.Float'     | '1.5'  | 'java.lang.Float.valueOf(1.5f)'
        'java.lang.Double'    | '1.5'  | 'java.lang.Double.valueOf(1.5)'
    }

    def 'a wrong text of a wrapper has no literal'() {
        when:
        def literal = form.literal('not-a-number', type, ctx)

        then:
        1 * ctx.kind(type) >> TypeKind.DECLARED
        1 * ctx.qualifiedName(type) >> 'java.lang.Integer'
        0 * _

        expect:
        literal.empty
    }

    def 'each value becomes a text with String.valueOf'() {
        when:
        def text = form.toText(type, ctx)

        then:
        0 * _

        expect:
        Rendering.text(text.get(), Rendering.of('value')) == 'java.lang.String.valueOf(value)'
    }

    def 'a text becomes a #kind with #expected'() {
        when:
        def value = form.fromText(type, ctx)

        then:
        1 * ctx.kind(type) >> kind
        0 * _

        expect:
        value.map { Rendering.text(it, Rendering.of('text')) }.orElse(null) == expected

        where:
        kind             | expected
        TypeKind.BYTE    | 'java.lang.Byte.parseByte(text)'
        TypeKind.SHORT   | 'java.lang.Short.parseShort(text)'
        TypeKind.INT     | 'java.lang.Integer.parseInt(text)'
        TypeKind.LONG    | 'java.lang.Long.parseLong(text)'
        TypeKind.FLOAT   | 'java.lang.Float.parseFloat(text)'
        TypeKind.DOUBLE  | 'java.lang.Double.parseDouble(text)'
        TypeKind.BOOLEAN | null
        TypeKind.CHAR    | null
    }

    def 'a text becomes the wrapper #name with #expected'() {
        when:
        def value = form.fromText(type, ctx)

        then:
        1 * ctx.kind(type) >> TypeKind.DECLARED
        1 * ctx.qualifiedName(type) >> name
        0 * _

        expect:
        value.map { Rendering.text(it, Rendering.of('text')) }.orElse(null) == expected

        where:
        name                  | expected
        'java.lang.Integer'   | 'java.lang.Integer.valueOf(text)'
        'java.lang.Long'      | 'java.lang.Long.valueOf(text)'
        'java.lang.Boolean'   | null
        'java.lang.Character' | null
    }
}
