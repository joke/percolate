package io.github.joke.percolate.spi

import java.lang.reflect.InvocationTargetException
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link TypeProbe} is a thin, source-compatible forwarder onto the {@link ResolveCtx} type-query seam (change
 * {@code type-query-seam}): every method delegates straight to {@code ctx}, unit-tested here against a mocked
 * {@link ResolveCtx} with opaque {@link TypeMirror} tokens. No javac.
 */
@Tag('unit')
class TypeProbeSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()

    def 'asTypeElement delegates to the seam, present case'() {
        TypeElement element = Mock()

        when:
        def resolved = TypeProbe.asTypeElement(type, ctx)

        then:
        1 * ctx.asTypeElement(type) >> Optional.of(element)
        0 * _

        expect:
        resolved.get().is(element)
    }

    def 'asTypeElement delegates to the seam, empty case'() {
        when:
        def resolved = TypeProbe.asTypeElement(type, ctx)

        then:
        1 * ctx.asTypeElement(type) >> Optional.empty()
        0 * _

        expect:
        !resolved.present
    }

    def 'isType delegates to the seam, true case'() {
        when:
        def result = TypeProbe.isType(type, 'java.util.List', ctx)

        then:
        1 * ctx.isType(type, 'java.util.List') >> true
        0 * _

        expect:
        result
    }

    def 'isType delegates to the seam, false case'() {
        when:
        def result = TypeProbe.isType(type, 'java.util.List', ctx)

        then:
        1 * ctx.isType(type, 'java.util.List') >> false
        0 * _

        expect:
        !result
    }

    def 'isEnum delegates to the seam, true case'() {
        when:
        def result = TypeProbe.isEnum(type, ctx)

        then:
        1 * ctx.isEnum(type) >> true
        0 * _

        expect:
        result
    }

    def 'isEnum delegates to the seam, false case'() {
        when:
        def result = TypeProbe.isEnum(type, ctx)

        then:
        1 * ctx.isEnum(type) >> false
        0 * _

        expect:
        !result
    }

    def 'simpleName delegates to the seam'() {
        when:
        def name = TypeProbe.simpleName(type, ctx)

        then:
        1 * ctx.simpleName(type) >> 'String'
        0 * _

        expect:
        name == 'String'
    }

    // The @UtilityClass contract: Lombok generates a private constructor that refuses instantiation. Nothing in
    // production calls it, so it is exercised here — the holder is a namespace, and a stray `new TypeProbe()` from a
    // future edit must keep failing rather than quietly producing an instance.
    def 'the holder refuses instantiation'() {
        def constructor = TypeProbe.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }
}
