package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link OptionalContainer} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): every seam question is stubbed on a mocked {@code ResolveCtx}, and every
 * {@link TypeMirror}/{@link TypeElement} is an opaque, never-interrogated token compared only by identity. No javac.
 */
@Tag('unit')
class OptionalContainerSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement optionalElement = Mock()
    TypeMirror optionalOfString = Mock()
    TypeMirror stringType = Mock()
    TypeMirror optionalRawType = Mock()

    def 'the content of an Optional is never null'() {
        expect:
        new OptionalContainer().typeNames() == ['java.util.Optional'] as Set
    }

    def 'has no iterate — an Optional is not a sequence, so an empty element never disappears'() {
        when:
        def iterate = new OptionalContainer().iterate()

        then:
        0 * _

        expect:
        iterate.empty
    }

    def 'matches delegates the optional-kind question to the seam'() {
        when:
        def matched = new OptionalContainer().matches(optionalOfString, ctx)

        then:
        1 * ctx.isOptional(optionalOfString) >> true
        0 * _

        expect:
        matched
    }

    def 'a non-optional target does not match'() {
        when:
        def matched = new OptionalContainer().matches(optionalOfString, ctx)

        then:
        1 * ctx.isOptional(optionalOfString) >> false
        0 * _

        expect:
        !matched
    }

    def 'element extracts the sole type argument via the seam'() {
        when:
        def element = new OptionalContainer().element(TypeUse.nonNull(optionalOfString, TypeUse.nonNull(stringType)), ctx)

        then:
        0 * _

        expect:
        element == TypeUse.nonNull(stringType)
    }

    def 'kindErasure resolves java.util.Optional through the seam'() {
        when:
        def erasure = new OptionalContainer().kindErasure(ctx)

        then:
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        0 * _

        expect:
        erasure.get().is(optionalElement)
    }

    def 'kindErasure is empty when java.util.Optional is not resolvable'() {
        when:
        def erasure = new OptionalContainer().kindErasure(ctx)

        then:
        1 * ctx.typeElementNamed('java.util.Optional') >> null
        0 * _

        expect:
        erasure.empty
    }

    def 'has no collect — supplying no collect is what makes the kind a presence wrapper'() {
        when:
        def collect = new OptionalContainer().collect(TypeUse.nonNull(optionalOfString), ctx)

        then:
        0 * _

        expect:
        collect.empty
    }

    def 'wrapNullness is NULLABLE — ofNullable is null-safe'() {
        when:
        def nullness = new OptionalContainer().wrapNullness()

        then:
        0 * _

        expect:
        nullness == Nullability.NULLABLE
    }
    def 'its code wraps, unwraps and maps the content'() {
        def optional = new OptionalContainer()

        expect:
        optional.wrap().get().render(CodeBlock.of('x')).toString() == 'java.util.Optional.ofNullable(x)'
        CodeBlock.of('$L\n', optional.unwrap().get().render(CodeBlock.of('o'))).toString() == 'o.orElse(null)\n'
        CodeBlock.of('$L\n', optional.mapPresence().get()
                .weave(CodeBlock.of('o'), 'v', CodeBlock.of('b'))).toString() == 'o.map(v -> b)\n'
    }
}
