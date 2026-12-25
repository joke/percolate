package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link SetContainer} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): every seam question is stubbed on a mocked {@code ResolveCtx}, and every
 * {@link TypeMirror}/{@link TypeElement} is an opaque, never-interrogated token compared only by identity. No javac.
 */
@Tag('unit')
class SetContainerSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement setElement = Mock()
    TypeElement streamElement = Mock()
    TypeMirror setOfString = Mock()
    TypeMirror streamOfString = Mock()
    TypeMirror stringType = Mock()
    TypeMirror streamRawType = Mock()
    TypeMirror listOfString = Mock()

    def 'matches delegates the set-kind question to the seam'() {
        when:
        def matched = new SetContainer().matches(setOfString, ctx)

        then:
        1 * ctx.isSet(setOfString) >> true
        0 * _

        expect:
        matched
    }

    def 'a non-set target does not match'() {
        when:
        def matched = new SetContainer().matches(setOfString, ctx)

        then:
        1 * ctx.isSet(setOfString) >> false
        0 * _

        expect:
        !matched
    }

    def 'element extracts the sole type argument via the seam'() {
        when:
        def element = new SetContainer().element(TypeUse.nonNull(setOfString, TypeUse.nonNull(stringType)), ctx)

        then:
        0 * _

        expect:
        element == TypeUse.nonNull(stringType)
    }

    def 'factoryType is exactly java.util.Set, the single-element wrap factory and kind'() {
        when:
        def factory = new SetContainer().factoryType()

        then:
        0 * _

        expect:
        factory == Set
    }

    def 'collector renders Collectors.toSet() exactly'() {
        when:
        def collector = new SetContainer().collector().toString()

        then:
        0 * _

        expect:
        collector == 'java.util.stream.Collectors.toSet()'
    }

    def 'kindErasure resolves java.util.Set through the seam'() {
        when:
        def erasure = new SetContainer().kindErasure(ctx)

        then:
        1 * ctx.typeElementNamed('java.util.Set') >> setElement
        0 * _

        expect:
        erasure.get().is(setElement)
    }

    def 'wrap renders Set.of(...) around the scalar'() {
        when:
        def wrapped = CodeBlock.of('$L\n', new SetContainer().wrap().get().render(CodeBlock.of('$N', 'x'))).toString()

        then:
        0 * _

        expect:
        wrapped.contains('Set.of(x)')
    }
}
