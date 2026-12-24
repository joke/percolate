package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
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

    def 'iterates a Set into a Stream via .stream(), a plain operation with no child scope'() {
        when:
        def specs = new SetContainer().expand(Demands.demanding(TypeUse.nonNull(streamOfString, TypeUse.nonNull(stringType))), ctx)*.spec
        def rendered = CodeBlock.of('$L\n', new SetContainer().iterate().get().render(CodeBlock.of('$N', 'xs'))).toString()

        then:
        1 * ctx.isSet(streamOfString) >> false
        1 * ctx.isDeclared(streamOfString) >> true
        1 * ctx.erasure(streamOfString) >> streamOfString
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> streamElement
        1 * streamElement.asType() >> streamRawType
        1 * ctx.erasure(streamRawType) >> streamRawType
        1 * ctx.isSameType(streamOfString, streamRawType) >> true
        1 * ctx.isReferenceType(stringType) >> true
        1 * ctx.typeElementNamed('java.util.Set') >> setElement
        1 * ctx.declaredType(setElement, stringType) >> setOfString
        0 * _

        expect:
        specs.size() == 1
        def iterate = specs[0]
        iterate.childScope.empty
        iterate.codegen instanceof OperationCodegen
        iterate.ports[0].use.type.is(setOfString)
        iterate.output.type.is(streamOfString)
        rendered.contains('.stream()')
    }

    def 'collects a Stream into a Set (Collectors.toSet) and offers a plain single-element Set.of wrap'() {
        when:
        def specs = new SetContainer().expand(Demands.demanding(TypeUse.nonNull(setOfString, TypeUse.nonNull(stringType))), ctx)*.spec
        def rendered = CodeBlock.of('$L\n', new SetContainer().collect(TypeUse.nonNull(Mock(TypeMirror)), ctx).get().render(CodeBlock.of('$N', 's'))).toString()

        then:
        1 * ctx.isSet(setOfString) >> true
        1 * ctx.isReferenceType(stringType) >> true
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> streamElement
        1 * ctx.declaredType(streamElement, stringType) >> streamOfString
        1 * ctx.isDeclared(setOfString) >> false
        0 * _

        expect: 'a plain collect Stream<String> -> Set<String>'
        def collect = specs.find { it.ports[0].use.type.is(streamOfString) }
        collect != null
        collect.childScope.empty
        collect.codegen instanceof OperationCodegen
        collect.weight == Weights.CONTAINER
        collect.output.type.is(setOfString)
        rendered == 's.collect(java.util.stream.Collectors.toSet())\n'

        and: 'a plain single-element wrap String -> Set<String>'
        def wrap = specs.find { it.ports[0].use.type.is(stringType) }
        wrap != null
        wrap.childScope.empty
        wrap.codegen instanceof OperationCodegen
        wrap.output.type.is(setOfString)
    }

    def 'declines a target that is neither a Set nor a Stream'() {
        when:
        def specs = new SetContainer().expand(Demands.forTarget(listOfString), ctx).toList()

        then:
        1 * ctx.isSet(listOfString) >> false
        1 * ctx.isDeclared(listOfString) >> false
        0 * _

        expect:
        specs.empty
    }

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
