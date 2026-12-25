package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link ListContainer} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): every seam question the container's expansion asks is stubbed on a
 * mocked {@code ResolveCtx}, and every {@link TypeMirror}/{@link TypeElement} is an opaque, never-interrogated
 * token compared only by identity. No javac. Folds the former {@code ListContainerSeamSpec} detection coverage in
 * alongside the full expansion coverage.
 */
@Tag('unit')
class ListContainerSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement listElement = Mock()
    TypeElement streamElement = Mock()
    TypeMirror listOfString = Mock()
    TypeMirror streamOfString = Mock()
    TypeMirror stringType = Mock()
    TypeMirror streamRawType = Mock()
    TypeMirror setOfString = Mock()

    def 'matches delegates the list-kind question to the seam'() {
        when:
        def matched = new ListContainer().matches(listOfString, ctx)

        then:
        1 * ctx.isList(listOfString) >> true
        0 * _

        expect:
        matched
    }

    def 'a non-list target does not match'() {
        when:
        def matched = new ListContainer().matches(listOfString, ctx)

        then:
        1 * ctx.isList(listOfString) >> false
        0 * _

        expect:
        !matched
    }

    def 'element extracts the sole type argument via the seam'() {
        when:
        def element = new ListContainer().element(TypeUse.nonNull(listOfString, TypeUse.nonNull(stringType)), ctx)

        then:
        0 * _

        expect:
        element == TypeUse.nonNull(stringType)
    }

    def 'factoryType is exactly java.util.List, the single-element wrap factory and kind'() {
        when:
        def factory = new ListContainer().factoryType()

        then:
        0 * _

        expect:
        factory == List
    }

    def 'collector renders Collectors.toList() exactly'() {
        when:
        def collector = new ListContainer().collector().toString()

        then:
        0 * _

        expect:
        collector == 'java.util.stream.Collectors.toList()'
    }

    def 'kindErasure resolves java.util.List through the seam'() {
        when:
        def erasure = new ListContainer().kindErasure(ctx)

        then:
        1 * ctx.typeElementNamed('java.util.List') >> listElement
        0 * _

        expect:
        erasure.get().is(listElement)
    }

    def 'kindErasure is empty when java.util.List is not resolvable'() {
        when:
        def erasure = new ListContainer().kindErasure(ctx)

        then:
        1 * ctx.typeElementNamed('java.util.List') >> null
        0 * _

        expect:
        erasure.empty
    }

    def 'intermediateErasure resolves java.util.stream.Stream through the seam'() {
        when:
        def erasure = new ListContainer().intermediateErasure(ctx)

        then:
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> streamElement
        0 * _

        expect:
        erasure.is(streamElement)
    }

    // The shared StreamContainer base names Stream once for the whole JDK collection family; a JDK without it is
    // not a situation any container can recover from, so the erasure lookup fails loudly rather than declining.
    def 'intermediateErasure fails loudly when java.util.stream.Stream is unavailable'() {
        ResolveCtx freshCtx = Mock()

        when:
        new ListContainer().intermediateErasure(freshCtx)

        then:
        def error = thrown(NullPointerException)
        1 * freshCtx.typeElementNamed('java.util.stream.Stream') >> null
        0 * _

        expect:
        error.message == 'java.util.stream.Stream is unavailable'
    }

    def 'iterate opens a stream and collect closes it'() {
        def use = TypeUse.nonNull(Mock(TypeMirror))

        expect:
        CodeBlock.of('$L\n', new ListContainer().iterate().get().render(CodeBlock.of('x'))).toString() == 'x.stream()\n'
        CodeBlock.of('$L\n', new ListContainer().collect(use, ctx).get().render(CodeBlock.of('s'))).toString() ==
                's.collect(java.util.stream.Collectors.toList())\n'
    }

    def 'wrap renders List.of(...) around the scalar'() {
        when:
        def wrapped = CodeBlock.of('$L\n', new ListContainer().wrap().get().render(CodeBlock.of('$N', 'x'))).toString()

        then:
        0 * _

        expect:
        wrapped.contains('List.of(x)')
    }
}
