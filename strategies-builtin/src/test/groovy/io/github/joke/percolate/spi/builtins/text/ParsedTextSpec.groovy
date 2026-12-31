package io.github.joke.percolate.spi.builtins.text

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.builtins.test.Rendering
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** The types that the JDK parses: a literal is checked with the method that the generated code calls. */
@Tag('unit')
class ParsedTextSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror mirror = Mock()
    TypeUse type = TypeUse.nonNull(mirror)

    def '#form.class.simpleName is the form of #name: #matching'() {
        when:
        def matches = form.matches(type, ctx)

        then:
        1 * ctx.isType(type, name) >> matching
        0 * _

        expect:
        matches == matching

        where:
        form                 | name                   | matching
        new BigIntegerText() | 'java.math.BigInteger' | true
        new BigDecimalText() | 'java.math.BigDecimal' | true
        new UuidText()       | 'java.util.UUID'       | true
        new UriText()        | 'java.net.URI'         | true
        new LocaleText()     | 'java.util.Locale'     | false
    }

    def '#form.class.simpleName gives the literal of #text'() {
        when:
        def literal = form.literal(text, type, ctx)

        then:
        0 * _

        expect:
        literal.get().toString() == expected

        where:
        form             | text                                   | expected
        new BigIntegerText() | '-12'                                  | 'new java.math.BigInteger("-12")'
        new BigDecimalText() | '1.50'                                 | 'new java.math.BigDecimal("1.50")'
        new UuidText()       | '123e4567-e89b-12d3-a456-426614174000' | 'java.util.UUID.fromString("123e4567-e89b-12d3-a456-426614174000")'
        new UriText()        | 'http://example.com'                   | 'java.net.URI.create("http://example.com")'
        new LocaleText()     | 'de-DE'                                | 'new java.util.Locale.Builder().setLanguageTag("de-DE").build()'
    }

    def '#form.class.simpleName has no literal for #text'() {
        when:
        def literal = form.literal(text, type, ctx)

        then:
        0 * _

        expect:
        literal.empty

        where:
        form             | text
        new BigIntegerText() | '1.5'
        new BigDecimalText() | 'abc'
        new UuidText()       | 'x'
        new UriText()        | 'a b'
        new LocaleText()     | 'de_DE'
    }

    def '#form.class.simpleName converts in both directions'() {
        when:
        def toText = form.toText(type, ctx).get()
        def fromText = form.fromText(type, ctx).get()

        then:
        0 * _

        expect:
        Rendering.text(toText, Rendering.of('value')) == written
        Rendering.text(fromText, Rendering.of('text')) == read

        where:
        form             | written                 | read
        new BigIntegerText() | 'value.toString()'      | 'new java.math.BigInteger(text)'
        new BigDecimalText() | 'value.toString()'      | 'new java.math.BigDecimal(text)'
        new UuidText()       | 'value.toString()'      | 'java.util.UUID.fromString(text)'
        new UriText()        | 'value.toString()'      | 'java.net.URI.create(text)'
        new LocaleText()     | 'value.toLanguageTag()' | 'new java.util.Locale.Builder().setLanguageTag(text).build()'
    }
}
