package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/**
 * {@link ArrayContainer} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): every seam question is stubbed on a mocked {@code ResolveCtx}, and every
 * {@link TypeMirror}/{@link TypeElement} is an opaque, never-interrogated token compared only by identity. No javac.
 */
@Tag('unit')
class ArrayContainerSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement streamElement = Mock()
    TypeMirror stringArray = Mock()
    TypeMirror streamOfString = Mock()
    TypeMirror stringType = Mock()
    TypeMirror streamRawType = Mock()

    def 'matches delegates the array-kind question to the seam'() {
        when:
        def matched = new ArrayContainer().matches(stringArray, ctx)

        then:
        1 * ctx.isArray(stringArray) >> true
        0 * _

        expect:
        matched
    }

    def 'a non-array target does not match'() {
        when:
        def matched = new ArrayContainer().matches(stringArray, ctx)

        then:
        1 * ctx.isArray(stringArray) >> false
        0 * _

        expect:
        !matched
    }

    def 'element reads the array component type via the seam'() {
        when:
        def component = new ArrayContainer().element(TypeUse.nonNull(stringArray, TypeUse.nonNull(stringType)), ctx)

        then:
        0 * _

        expect:
        component == TypeUse.nonNull(stringType)
    }

    def 'kindErasure is always empty — an array has no declared erasure'() {
        when:
        def erasure = new ArrayContainer().kindErasure(ctx)

        then:
        0 * _

        expect:
        erasure.empty
    }

    def 'containerOf reflects an array type of the element via the seam'() {
        when:
        def container = new ArrayContainer().containerOf(TypeUse.nonNull(stringType), ctx)

        then:
        1 * ctx.arrayType(stringType) >> stringArray
        0 * _

        expect:
        container.get() == TypeUse.nonNull(stringArray, TypeUse.nonNull(stringType))
    }

    def 'iterate opens a stream of the array, and collect makes an array of the erasure of the component'() {
        def component = TypeUse.nonNull(Mock(TypeMirror, name: 'component'))
        def use = TypeUse.nonNull(Mock(TypeMirror, name: 'array'), component)
        TypeMirror erased = Mock()

        when:
        def iterated = new ArrayContainer().iterate().get().render(CodeBlock.of('a'))
        def collected = CodeBlock.of('$L\n', new ArrayContainer().collect(use, ctx).get().render(CodeBlock.of('s')))

        then:
        1 * ctx.erasure(component.type) >> erased
        1 * erased.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        0 * _

        expect:
        iterated.toString() == 'java.util.Arrays.stream(a)'
        collected.toString() == 's.toArray(java.lang.String[]::new)\n'
    }

    def 'has no wrap (arrays have no synchronous single-element factory)'() {
        when:
        def wrapped = new ArrayContainer().wrap()

        then:
        0 * _

        expect:
        wrapped.empty
    }
}
