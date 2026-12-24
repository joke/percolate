package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ElementVisitor
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link ConstructorCall} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): member reflection is stubbed on a mocked {@code ResolveCtx} over opaque
 * {@link ExecutableElement}/{@link VariableElement} member tokens. No javac, no {@code ResolveCtxBuilder}, no shape
 * fixtures.
 */
@Tag('unit')
class ConstructorCallSpec extends Specification {

    ResolveCtx ctx = Mock()
    ConstructorCall constructorCall = new ConstructorCall()
    TypeMirror targetType = Mock()
    TypeElement typeElement = Mock()

    def 'emits no operation when the target type is not DECLARED'() {
        when:
        def specs = constructorCall.expand(Demands.assembling(targetType, ['number'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.empty()
        0 * _

        expect:
        specs.empty
    }

    def 'emits a multi-port assembly operation over the constructor parameters, in declaration order, when the goal spec matches'() {
        ExecutableElement ctor = Mock()
        VariableElement numberParam = Mock()
        VariableElement streetParam = Mock()
        TypeMirror numberType = Mock()
        TypeMirror streetType = Mock()
        Element enclosing = Mock()
        def declared = ['number', 'street'] as Set

        when:
        def specs = constructorCall.expand(Demands.assembling(targetType, declared, Nullability.NULLABLE), ctx)*.spec
        def rendered = specs[0].codegen.render(byName([number: CodeBlock.of('$N', 'n'), street: CodeBlock.of('$N', 's')]))
                .toString()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        1 * ctx.membersOf(typeElement) >> Stream.of(ctor)
        1 * ctx.isConstructor(ctor) >> true
        1 * ctx.isPrivate(ctor) >> false
        2 * ctor.parameters >> [numberParam, streetParam]
        2 * numberParam.simpleName >> nameOf('number')
        2 * streetParam.simpleName >> nameOf('street')
        1 * numberParam.asType() >> numberType
        1 * ctx.typeUse(numberType, numberParam) >> TypeUse.nonNull(numberType)
        1 * streetParam.asType() >> streetType
        1 * ctx.typeUse(streetType, streetParam) >> TypeUse.nonNull(streetType)
        1 * numberType.kind
        1 * numberType.toString() >> 'int'
        1 * streetType.kind
        1 * streetType.toString() >> 'String'
        2 * typeElement.simpleName >> nameOf('Address')
        1 * typeElement.enclosingElement >> enclosing
        1 * enclosing.accept({ it instanceof ElementVisitor }, null) >> ClassName.get('com.example', 'Address')
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        spec.childScope.empty
        spec.codegen instanceof OperationCodegen
        spec.output.type.is(targetType)
        spec.output.nullness == Nullability.NON_NULL
        spec.weight == Weights.STEP
        spec.ports.size() == 2
        (spec.ports*.name as Set) == declared
        spec.ports.every { it.subTarget }
        spec.ports[0].use.type.is(numberType)
        spec.ports[1].use.type.is(streetType)
        spec.ports.every { it.use.nullness == Nullability.NON_NULL }
        spec.label == 'new Address(int, String)'

        and: 'the codegen names the target type and feeds each port by name, in parameter order'
        rendered == 'new com.example.Address(n, s)'
    }

    def 'rejects a constructor whose parameters do not match the declared-children goal spec'() {
        ExecutableElement ctor = Mock()
        VariableElement numberParam = Mock()
        VariableElement streetParam = Mock()

        when:
        def specs = constructorCall.expand(Demands.assembling(targetType, ['nonexistent'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        1 * ctx.membersOf(typeElement) >> Stream.of(ctor)
        1 * ctx.isConstructor(ctor) >> true
        1 * ctx.isPrivate(ctor) >> false
        1 * ctor.parameters >> [numberParam, streetParam]
        1 * numberParam.simpleName >> nameOf('number')
        1 * streetParam.simpleName >> nameOf('street')
        0 * _

        expect:
        specs.empty
    }

    def 'rejects a private constructor'() {
        ExecutableElement ctor = Mock()

        when:
        def specs = constructorCall.expand(Demands.assembling(targetType, ['x'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        1 * ctx.membersOf(typeElement) >> Stream.of(ctor)
        1 * ctx.isConstructor(ctor) >> true
        1 * ctx.isPrivate(ctor) >> true
        0 * _

        expect:
        specs.empty
    }

    def 'a leaf demand (no declared children) is never assembled, even for a declared target'() {
        when:
        def specs = constructorCall.expand(Demands.forTarget(targetType), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        0 * _

        expect:
        specs.empty
    }

    def 'rejects a non-constructor member'() {
        Element method = Mock()

        when:
        def specs = constructorCall.expand(Demands.assembling(targetType, ['x'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        1 * ctx.membersOf(typeElement) >> Stream.of(method)
        1 * ctx.isConstructor(method) >> false
        0 * _

        expect:
        specs.empty
    }

    // candidateConstructor is the whole gate in one place: each rejection yields an empty stream of its own, never
    // a null the surrounding flatMap would silently absorb.
    def 'candidateConstructor yields the constructor itself when it is non-private and its parameters are the declared children'() {
        ExecutableElement ctor = Mock()
        VariableElement numberParam = Mock()

        when:
        def candidates = constructorCall.candidateConstructor(ctor, ['number'] as Set, ctx).toList()

        then:
        1 * ctx.isConstructor(ctor) >> true
        1 * ctx.isPrivate(ctor) >> false
        1 * ctor.parameters >> [numberParam]
        1 * numberParam.simpleName >> nameOf('number')
        0 * _

        expect:
        candidates == [ctor]
    }

    def 'candidateConstructor yields nothing for a member that is not a constructor'() {
        Element member = Mock()

        when:
        def candidates = constructorCall.candidateConstructor(member, ['number'] as Set, ctx).toList()

        then:
        1 * ctx.isConstructor(member) >> false
        0 * _

        expect:
        candidates.empty
    }

    def 'candidateConstructor yields nothing for a private constructor'() {
        ExecutableElement ctor = Mock()

        when:
        def candidates = constructorCall.candidateConstructor(ctor, ['number'] as Set, ctx).toList()

        then:
        1 * ctx.isConstructor(ctor) >> true
        1 * ctx.isPrivate(ctor) >> true
        0 * _

        expect:
        candidates.empty
    }

    def 'candidateConstructor yields nothing when the parameter names are not exactly the declared children'() {
        ExecutableElement ctor = Mock()
        VariableElement numberParam = Mock()

        when:
        def candidates = constructorCall.candidateConstructor(ctor, ['street'] as Set, ctx).toList()

        then:
        1 * ctx.isConstructor(ctor) >> true
        1 * ctx.isPrivate(ctor) >> false
        1 * ctor.parameters >> [numberParam]
        1 * numberParam.simpleName >> nameOf('number')
        0 * _

        expect:
        candidates.empty
    }

    def 'parameterNames collects each constructor parameter simple name into an unordered set'() {
        ExecutableElement ctor = Mock()
        VariableElement numberParam = Mock()
        VariableElement streetParam = Mock()

        when:
        def names = constructorCall.parameterNames(ctor)

        then:
        1 * ctor.parameters >> [numberParam, streetParam]
        1 * numberParam.simpleName >> nameOf('number')
        1 * streetParam.simpleName >> nameOf('street')
        0 * _

        expect:
        names == ['number', 'street'] as Set
    }

    def 'parameterNames is empty for a zero-arg constructor'() {
        ExecutableElement ctor = Mock()

        when:
        def names = constructorCall.parameterNames(ctor)

        then:
        1 * ctor.parameters >> []
        0 * _

        expect:
        names.empty
    }

    def 'constructorLabel composes new TypeName(portType, portType, ...) from the simple names'() {
        TypeMirror intType = Mock()

        when:
        def label = constructorCall.constructorLabel(typeElement, [Port.subTarget('number', TypeUse.nonNull(intType))])

        then:
        1 * intType.kind
        1 * intType.toString() >> 'int'
        1 * typeElement.simpleName >> nameOf('Address')
        0 * _

        expect:
        label == 'new Address(int)'
    }

    // The cast to ExecutableElement is load-bearing: a member the seam reports as a constructor but that is not
    // executable is a broken ResolveCtx, and it must fail loudly rather than be skipped like an ordinary mismatch.
    def 'a non-executable member reported as a constructor fails rather than being skipped'() {
        Element member = Mock()

        when:
        constructorCall.expand(Demands.assembling(targetType, ['x'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        1 * ctx.membersOf(typeElement) >> Stream.of(member)
        1 * ctx.isConstructor(member) >> true
        thrown(ClassCastException)
        0 * _
    }

    // buildSpec reads each parameter at its own declaration.
    def 'buildSpec reads the type of each port at its parameter'() {
        ExecutableElement ctor = Mock()
        VariableElement numberParam = Mock()
        TypeMirror numberType = Mock()
        TypeElement element = Mock()

        when:
        def spec = constructorCall.buildSpec(ctor, element, TypeUse.nonNull(targetType), Weights.STEP, ctx)

        then:
        1 * ctor.parameters >> [numberParam]
        1 * numberParam.simpleName >> nameOf('number')
        1 * numberParam.asType() >> numberType
        1 * ctx.typeUse(numberType, numberParam) >> TypeUse.nullable(numberType)
        1 * numberType.kind
        1 * numberType.toString() >> 'int'
        1 * element.simpleName >> nameOf('Address')
        0 * _

        expect:
        spec.ports[0].use.nullness == Nullability.NULLABLE
    }

    // ---- weight: the strategy prices itself from percolate.construction.preference (design D4) --------------

    def 'weight is STEP when the preference is absent, so the constructor is preferred by default'() {
        when:
        def weight = constructorCall.weight(ctx)

        then:
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        weight == Weights.STEP
    }

    def 'weight is STEP when the preference names the constructor'() {
        when:
        def weight = constructorCall.weight(ctx)

        then:
        1 * ctx.option('percolate.construction.preference') >> Optional.of('constructor')
        0 * _

        expect:
        weight == Weights.STEP
    }

    def 'weight is EXPENSIVE when the preference names the builder, so a builder outbids it'() {
        when:
        def weight = constructorCall.weight(ctx)

        then:
        1 * ctx.option('percolate.construction.preference') >> Optional.of('builder')
        0 * _

        expect:
        weight == Weights.EXPENSIVE
    }

    /** An {@link IncomingValues} resolving each port by its slot name, as an assembly operation does. */
    private static IncomingValues byName(final Map<String, CodeBlock> values) {
        [byName: { String slot -> values[slot] }] as IncomingValues
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
