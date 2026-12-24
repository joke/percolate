package io.github.joke.percolate.spi.builtins.methodcall

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.Ambient
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link MethodCallBridge} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}, extended by {@code decouple-engine-from-strategy-semantics}):
 * candidate filtering and spec assembly are driven by a mocked {@code CallableMethods}/{@code ResolveCtx} over
 * opaque tokens. No javac. The subtype-distance walk it delegates to is covered on its own in
 * {@link SubtypeDistanceSpec}; here the seam supplies just enough (same-type, distance 0) for the real
 * {@link SubtypeDistance} collaborator to resolve without further stubbing. The strategy reads {@code @Ambient}
 * itself — an unstubbed {@code param.getAnnotation(Ambient)} on a plain (non-{@code @Ambient}) mocked parameter
 * returns {@code null}, so a plain parameter needs no explicit stubbing.
 */
@Tag('unit')
class MethodCallBridgeSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror target = Mock()

    def 'returns empty when callableMethods is null'() {
        when:
        def specs = new MethodCallBridge().expand(Demands.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> null
        0 * _

        expect:
        specs.empty
    }

    def 'returns empty when callableMethods produces an empty stream'() {
        CallableMethods callableMethods = Mock()

        when:
        def specs = new MethodCallBridge().expand(Demands.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing(target) >> Stream.empty()
        0 * _

        expect:
        specs.empty
    }

    def 'emits a one-port call operation when CallableMethods provides a matching candidate'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        VariableElement param = Mock()
        TypeMirror paramType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [paramType], receiver)

        when:
        def specs = new MethodCallBridge().expand(Demands.forTarget(target), ctx)*.spec

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing(target) >> Stream.of(candidate)
        4 * method.parameters >> [param]
        2 * method.simpleName >> nameOf('concat')
        1 * param.simpleName >> nameOf('arg')
        4 * param.getAnnotation(Ambient) >> null
        2 * ctx.isAssignable(target, target) >> true
        1 * ctx.isSameType(target, target) >> true
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        3 * ctx.typeUse(paramType, param) >> TypeUse.nonNull(paramType)
        1 * ctx.typeUse(target, method) >> TypeUse.nonNull(target)
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            childScope.empty
            codegen instanceof OperationCodegen
            ports.size() == 1
            ports[0].selector == Port.Selector.BY_TYPE
            ports[0].onMiss == Port.OnMiss.MINT
            weight >= Weights.METHOD
            output == TypeUse.nonNull(target)
        }
    }

    def 'a demand with declared children is never bridged by a method call (assembly wins)'() {
        // A candidate that would otherwise match is in scope, so only the declared-children guard can decline it.
        when:
        def specs = new MethodCallBridge().expand(Demands.assembling(target, ['x'] as Set), ctx).toList()

        then:
        0 * _

        expect:
        specs.empty
    }

    def 'rejects a candidate whose method takes more than one non-ambient parameter'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        VariableElement first = Mock()
        VariableElement second = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [Mock(TypeMirror), Mock(TypeMirror)], receiver)

        when:
        def specs = new MethodCallBridge().expand(Demands.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing(target) >> Stream.of(candidate)
        1 * method.parameters >> [first, second]
        1 * first.getAnnotation(Ambient) >> null
        1 * second.getAnnotation(Ambient) >> null
        0 * _

        expect:
        specs.empty
    }

    def 'accepts a candidate with one ambient parameter alongside the single mapped parameter'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        VariableElement taxFactor = Mock()
        VariableElement order = Mock()
        TypeMirror taxFactorType = Mock()
        TypeMirror orderType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [taxFactorType, orderType], receiver)

        when:
        def specs = new MethodCallBridge().expand(Demands.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing(target) >> Stream.of(candidate)
        4 * method.parameters >> [taxFactor, order]
        2 * method.simpleName >> nameOf('mapPrice')
        4 * taxFactor.getAnnotation(Ambient) >> null
        1 * taxFactor.simpleName >> nameOf('taxFactor')
        3 * order.simpleName >> nameOf('order')
        2 * order.getAnnotation(Ambient) >> ambient()
        2 * ctx.isAssignable(target, target) >> true
        1 * ctx.isSameType(target, target) >> true
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        3 * ctx.typeUse(taxFactorType, taxFactor) >> TypeUse.nonNull(taxFactorType)
        1 * ctx.typeUse(orderType, order) >> TypeUse.nonNull(orderType)
        1 * ctx.typeUse(target, method) >> TypeUse.nonNull(target)
        0 * _

        expect:
        specs.size() == 1
    }

    def 'rejects a candidate whose return type is not assignable to the demanded target'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        VariableElement param = Mock()
        TypeMirror returnType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, returnType, [Mock(TypeMirror)], receiver)

        when:
        def specs = new MethodCallBridge().expand(Demands.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing(target) >> Stream.of(candidate)
        1 * method.parameters >> [param]
        1 * param.getAnnotation(Ambient) >> null
        1 * ctx.isAssignable(returnType, target) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'buildSpec has the given weight and names the port after the parameter'() {
        ExecutableElement method = Mock()
        VariableElement param = Mock()
        TypeMirror paramType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [paramType], receiver)

        when:
        def spec = new MethodCallBridge().buildSpec(candidate, target, 7, ctx)

        then:
        1 * method.parameters >> [param]
        2 * method.simpleName >> nameOf('concat')
        1 * param.simpleName >> nameOf('arg')
        1 * param.getAnnotation(Ambient) >> null
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(paramType, param) >> TypeUse.nonNull(paramType)
        1 * ctx.typeUse(target, method) >> TypeUse.nonNull(target)
        0 * _

        expect:
        spec.weight == 7
        spec.ports[0].name == 'arg'
        spec.ports[0].use.type.is(paramType)
        spec.output.type.is(target)
        spec.label == 'concat(…)'
        spec.callTarget.get().is(candidate)
    }

    def 'the weight is METHOD, the distance of the result, the more specific methods and the hidden elements'() {
        MethodCallBridge bridge = Spy()
        TypeMirror returnType = Mock()
        TypeMirror general = Mock()
        TypeMirror sourceType = Mock()
        def candidate = candidateOf(Mock(ExecutableElement), returnType, [general], Mock(Receiver))
        def candidates = [candidate, candidate]
        def demand = Demands.demanding(TypeUse.nonNull(target), TypeUse.nonNull(sourceType))

        when:
        def weight = bridge.weight(candidate, candidates, demand, ctx)

        then:
        1 * bridge.moreSpecific(candidate, candidates, demand, ctx) >> 2
        1 * bridge.argument(candidate, ctx) >> TypeUse.nonNull(general)
        1 * ctx.isAssignable(returnType, target) >> true
        1 * ctx.isSameType(returnType, target) >> false
        1 * ctx.isDeclared(returnType) >> true
        1 * ctx.superclassOf(returnType) >> target
        1 * ctx.isDeclared(target) >> true
        1 * ctx.isSameType(target, target) >> true
        1 * ctx.isSameType(sourceType, general) >> false
        1 * ctx.fits(TypeUse.nonNull(sourceType), TypeUse.nonNull(general)) >> true
        1 * ctx.isArray(sourceType) >> true
        1 * bridge._
        0 * _

        expect:
        weight == Weights.METHOD + Weights.STEP + 2 * Weights.TIE_BREAK + 10 * Weights.EXPENSIVE
    }

    def 'moreSpecific counts the other parameters that accept the source and are a real subtype: #count'() {
        MethodCallBridge bridge = Spy()
        def source = TypeUse.nonNull(Mock(TypeMirror))
        def general = TypeUse.nonNull(Mock(TypeMirror))
        def specific = TypeUse.nonNull(Mock(TypeMirror))
        def candidate = candidateOf(Mock(ExecutableElement), target, [], Mock(Receiver))
        def other = candidateOf(Mock(ExecutableElement), target, [], Mock(Receiver))

        when:
        def answer = bridge.moreSpecific(
                candidate, [candidate, other], Demands.demanding(TypeUse.nonNull(target), source), ctx)

        then:
        2 * bridge.argument(candidate, ctx) >> general
        1 * bridge.argument(other, ctx) >> specific
        1 * bridge.isRealSubtype(general.type, general.type, ctx) >> false
        1 * bridge.isRealSubtype(specific.type, general.type, ctx) >> subtype
        asked * ctx.fits(source, specific) >> fits
        1 * bridge._
        0 * _

        expect:
        answer == count

        where:
        subtype | asked | fits  | count
        true    | 1     | true  | 1
        true    | 1     | false | 0
        false   | 0     | true  | 0
    }

    def 'no method is more specific for a demand without a source'() {
        MethodCallBridge bridge = Spy()
        def candidate = candidateOf(Mock(ExecutableElement), target, [], Mock(Receiver))

        when:
        def answer = bridge.moreSpecific(candidate, [candidate], Demands.forTarget(target), ctx)

        then:
        1 * bridge.argument(candidate, ctx) >> TypeUse.nonNull(target)
        1 * bridge._
        0 * _

        expect:
        answer == 0
    }

    def 'a real subtype is assignable and a different type: #expected'() {
        TypeMirror type = Mock()
        TypeMirror general = Mock()

        when:
        def answer = new MethodCallBridge().isRealSubtype(type, general, ctx)

        then:
        1 * ctx.isSameType(type, general) >> same
        asked * ctx.isAssignable(type, general) >> assignable
        0 * _

        expect:
        answer == expected

        where:
        same  | asked | assignable | expected
        true  | 0     | true       | false
        false | 1     | true       | true
        false | 1     | false      | false
    }

    def 'the argument is the first parameter without @Ambient'() {
        ExecutableElement method = Mock()
        VariableElement order = Mock()
        VariableElement price = Mock()
        TypeMirror priceType = Mock()
        def use = TypeUse.nullable(priceType)
        def candidate = candidateOf(method, target, [Mock(TypeMirror), priceType], Mock(Receiver))

        when:
        def answer = new MethodCallBridge().argument(candidate, ctx)

        then:
        1 * method.parameters >> [order, price]
        1 * order.getAnnotation(Ambient) >> ambient()
        1 * order.simpleName >> nameOf('order')
        1 * price.getAnnotation(Ambient) >> null
        1 * ctx.typeUse(priceType, price) >> use
        0 * _

        expect:
        answer.is(use)
    }

    def 'portFor types the port with the type use at the parameter'() {
        VariableElement param = Mock()
        TypeMirror paramType = Mock()

        when:
        def port = new MethodCallBridge().portFor(param, paramType, ctx)

        then:
        1 * param.simpleName >> nameOf('arg')
        1 * param.getAnnotation(Ambient) >> null
        1 * ctx.typeUse(paramType, param) >> TypeUse.nonNull(paramType)
        0 * _

        expect:
        port.use.nullness == Nullability.NON_NULL
        port.use.type.is(paramType)
        port.name == 'arg'
    }

    def 'buildSpec emits ports in declaration order, a BY_NAME/REQUIRE port carrying its binding name beside the mapped one'() {
        ExecutableElement method = Mock()
        VariableElement taxFactor = Mock()
        VariableElement order = Mock()
        TypeMirror taxFactorType = Mock()
        TypeMirror orderType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [taxFactorType, orderType], receiver)

        when:
        def spec = new MethodCallBridge().buildSpec(candidate, target, 7, ctx)

        then:
        1 * method.parameters >> [taxFactor, order]
        2 * method.simpleName >> nameOf('mapPrice')
        1 * taxFactor.simpleName >> nameOf('taxFactor')
        1 * taxFactor.getAnnotation(Ambient) >> null
        2 * order.simpleName >> nameOf('order')
        1 * order.getAnnotation(Ambient) >> ambient()
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(taxFactorType, taxFactor) >> TypeUse.nonNull(taxFactorType)
        1 * ctx.typeUse(orderType, order) >> TypeUse.nonNull(orderType)
        1 * ctx.typeUse(target, method) >> TypeUse.nonNull(target)
        0 * _

        expect:
        spec.ports.size() == 2
        spec.ports[0].name == 'taxFactor'
        spec.ports[0].selector == Port.Selector.BY_TYPE
        spec.ports[0].onMiss == Port.OnMiss.MINT
        spec.ports[0].bindingName == ''
        spec.ports[1].name == 'order'
        spec.ports[1].selector == Port.Selector.BY_NAME
        spec.ports[1].onMiss == Port.OnMiss.REQUIRE
        spec.ports[1].bindingName == 'order'
    }

    def 'renderCodegen renders receiver.method(arg) chained via the zero-width wrap marker'() {
        ExecutableElement method = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [], receiver)
        def port = new Port('arg', TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def rendered = CodeBlock.of('$L\n',
                new MethodCallBridge().renderCodegen(candidate, [port]).render(byNameInput(arg: CodeBlock.of('$N', 'x'))))

        then:
        1 * method.simpleName >> nameOf('concat')
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        0 * _

        expect:
        rendered.toString().contains('obj.concat(x)')
    }

    def 'renderCodegen renders multiple arguments positionally in declaration order — mapped then ambient'() {
        ExecutableElement method = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [], receiver)
        def taxFactor = new Port('taxFactor', TypeUse.nonNull(Mock(TypeMirror)))
        def order = Port.byName('order', TypeUse.nonNull(Mock(TypeMirror)), 'order')

        when:
        def rendered = CodeBlock.of('$L\n', new MethodCallBridge().renderCodegen(candidate, [taxFactor, order])
                .render(byNameInput(taxFactor: CodeBlock.of('$N', 'tf'), order: CodeBlock.of('$N', 'ord'))))

        then:
        1 * method.simpleName >> nameOf('mapPrice')
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        0 * _

        expect:
        rendered.toString().contains('mapPrice(tf, ord)')
    }

    def 'renderCodegen renders an ambient-first signature in declaration order too'() {
        ExecutableElement method = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [], receiver)
        def order = Port.byName('order', TypeUse.nonNull(Mock(TypeMirror)), 'order')
        def taxFactor = new Port('taxFactor', TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def rendered = CodeBlock.of('$L\n', new MethodCallBridge().renderCodegen(candidate, [order, taxFactor])
                .render(byNameInput(order: CodeBlock.of('$N', 'ord'), taxFactor: CodeBlock.of('$N', 'tf'))))

        then:
        1 * method.simpleName >> nameOf('mapPrice')
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        0 * _

        expect:
        rendered.toString().contains('mapPrice(ord, tf)')
    }

    def 'ambientKey is empty for a parameter carrying no @Ambient'() {
        VariableElement param = Mock()

        when:
        def key = new MethodCallBridge().ambientKey(param)

        then:
        1 * param.getAnnotation(Ambient) >> null
        0 * _

        expect:
        key.empty
    }

    def 'ambientKey falls back to the parameter name when @Ambient declares no value'() {
        VariableElement param = Mock()

        when:
        def key = new MethodCallBridge().ambientKey(param)

        then:
        1 * param.getAnnotation(Ambient) >> ambient()
        1 * param.simpleName >> nameOf('order')
        0 * _

        expect:
        key.get() == 'order'
    }

    def 'ambientKey prefers the @Ambient value over the parameter name'() {
        VariableElement param = Mock()

        when:
        def key = new MethodCallBridge().ambientKey(param)

        then:
        1 * param.getAnnotation(Ambient) >> ambient('tenant')
        0 * _

        expect:
        key.get() == 'tenant'
    }

    private static IncomingValues byNameInput(final Map<String, CodeBlock> values) {
        [byName: { String slotName -> values[slotName] }] as IncomingValues
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private static Ambient ambient(final String value = '') {
        [value: { -> value }] as Ambient
    }

    private MethodCandidate candidateOf(
            final ExecutableElement method, final TypeMirror returnType, final List<TypeMirror> parameterTypes,
            final Receiver receiver) {
        new MethodCandidate(new ResolvedMethod(method, returnType, parameterTypes, []), receiver)
    }
}
