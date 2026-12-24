package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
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

    def 'iterates an array into a Stream via Arrays.stream, a plain operation with no child scope'() {
        when:
        def specs = new ArrayContainer().expand(Demands.demanding(TypeUse.nonNull(streamOfString, TypeUse.nonNull(stringType))), ctx)*.spec
        def rendered = new ArrayContainer().iterate().get().render(CodeBlock.of('$N', 'a')).toString()

        then:
        1 * ctx.isArray(streamOfString) >> false
        1 * ctx.isDeclared(streamOfString) >> true
        1 * ctx.erasure(streamOfString) >> streamOfString
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> streamElement
        1 * streamElement.asType() >> streamRawType
        1 * ctx.erasure(streamRawType) >> streamRawType
        1 * ctx.isSameType(streamOfString, streamRawType) >> true
        1 * ctx.arrayType(stringType) >> stringArray
        0 * _

        expect:
        specs.size() == 1
        def iterate = specs[0]
        iterate.childScope.empty
        iterate.codegen instanceof OperationCodegen
        iterate.weight == Weights.CONTAINER
        iterate.ports[0].use.type.is(stringArray)
        iterate.output.type.is(streamOfString)
        rendered.contains('Arrays.stream')
    }

    def 'collects a Stream into an array and offers no single-element wrap (arrays have no factory)'() {
        TypeMirror erasedType = Mock()

        when:
        def specs = new ArrayContainer().expand(Demands.demanding(TypeUse.nonNull(stringArray, TypeUse.nonNull(stringType))), ctx)*.spec
        def rendered = CodeBlock.of('$L\n', new ArrayContainer()
                .collect(TypeUse.nonNull(stringArray, TypeUse.nonNull(stringType)), ctx).get().render(CodeBlock.of('$N', 's'))).toString()

        then:
        1 * ctx.isArray(stringArray) >> true
        1 * ctx.isReferenceType(stringType) >> true
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> streamElement
        1 * ctx.declaredType(streamElement, stringType) >> streamOfString
        1 * ctx.isDeclared(stringArray) >> false
        2 * ctx.erasure(stringType) >> erasedType
        1 * erasedType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        0 * _

        expect:
        specs.size() == 1
        def collect = specs[0]
        collect.childScope.empty
        collect.codegen instanceof OperationCodegen
        collect.ports[0].use.type.is(streamOfString)
        collect.output.type.is(stringArray)
        rendered == 's.toArray(java.lang.String[]::new)\n'
    }

    def 'declines a target that is neither an array nor a Stream'() {
        when:
        def specs = new ArrayContainer().expand(Demands.forTarget(stringType), ctx).toList()

        then:
        1 * ctx.isArray(stringType) >> false
        1 * ctx.isDeclared(stringType) >> false
        0 * _

        expect:
        specs.empty
    }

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

    def 'has no wrap (arrays have no synchronous single-element factory)'() {
        when:
        def wrapped = new ArrayContainer().wrap()

        then:
        0 * _

        expect:
        wrapped.empty
    }
}
