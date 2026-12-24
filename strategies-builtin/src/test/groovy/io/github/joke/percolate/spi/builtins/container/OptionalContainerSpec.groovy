package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.PortType
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ScopeCodegen
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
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

    def 'an Optional<E> target offers a plain ofNullable wrap from a scalar, no child scope, a NULLABLE element port'() {
        when:
        def specs = new OptionalContainer().expand(Demands.demanding(TypeUse.nonNull(optionalOfString, TypeUse.nonNull(stringType))), ctx)*.spec
        def rendered = new OptionalContainer().wrap().get().render(CodeBlock.of('$N', 'x')).toString()

        then:
        1 * ctx.isOptional(optionalOfString) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * optionalElement.asType() >> optionalRawType
        1 * ctx.isDeclared(optionalOfString) >> false
        0 * _

        expect: 'the element port is NULLABLE — ofNullable is null-safe, so a @Nullable source binds directly'
        def wrap = specs.find { it.childScope.empty && it.ports[0].use.type.is(stringType) }
        wrap != null
        wrap.codegen instanceof OperationCodegen
        wrap.weight == Weights.CONTAINER
        wrap.output.type.is(optionalOfString)
        wrap.output.nullness == Nullability.NON_NULL
        wrap.ports[0].use.nullness == Nullability.NULLABLE
        rendered.contains('ofNullable')
    }

    def 'an Optional<E> target offers a same-kind functor-lift mapPresence over a type-variable Optional<A> port'() {
        when:
        def specs = new OptionalContainer().expand(Demands.demanding(TypeUse.nonNull(optionalOfString, TypeUse.nonNull(stringType))), ctx)*.spec
        def rendered = CodeBlock.of('$L\n', new OptionalContainer().mapPresence().get()
                .weave(CodeBlock.of('$N', 'o'), 'v', CodeBlock.of('$N', 'b'))).toString()

        then:
        1 * ctx.isOptional(optionalOfString) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * optionalElement.asType() >> optionalRawType
        1 * ctx.isDeclared(optionalOfString) >> false
        0 * _

        expect: 'a scope-owning mapPresence Optional<A> -> Optional<String>, child A -> String'
        def mapping = specs.find { it.childScope.present }
        mapping != null
        mapping.codegen instanceof ScopeCodegen
        mapping.ports[0].template == PortType.app(optionalElement, [PortType.variable(0)])
        def child = mapping.childScope.get()
        child.elementInTemplate == PortType.variable(0)
        child.elementOut.type.is(stringType)
        mapping.output.type.is(optionalOfString)
        !mapping.partial
        rendered == 'o.map(v -> b)\n'
    }

    def 'has no iterate — an Optional is not a sequence, so an empty element never disappears'() {
        when:
        def iterate = new OptionalContainer().iterate()

        then:
        0 * _

        expect:
        iterate.empty
    }

    def 'a nullable scalar target offers a plain total unwrap from Optional<scalar>'() {
        when:
        def demand = Demands.forTarget(stringType, Nullability.NULLABLE)
        def specs = new OptionalContainer().expand(demand, ctx)*.spec
        def rendered = CodeBlock.of('$L\n', new OptionalContainer().unwrap().get().render(CodeBlock.of('$N', 'o')))
                .toString()

        then:
        1 * ctx.isOptional(stringType) >> false
        1 * ctx.isDeclared(stringType) >> false
        1 * ctx.isReferenceType(stringType) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, stringType) >> optionalOfString
        0 * _

        expect:
        specs.size() == 1
        def unwrap = specs[0]
        unwrap.childScope.empty
        unwrap.codegen instanceof OperationCodegen
        !unwrap.partial
        unwrap.ports[0].use.type.is(optionalOfString)
        unwrap.output.type.is(stringType)
        unwrap.output.nullness == Nullability.NULLABLE
        rendered == 'o.orElse(null)\n'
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
}
