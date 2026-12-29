package io.github.joke.percolate.spi.builtins.methodcall

import io.github.joke.percolate.spi.Decline
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.Ambient
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Answer
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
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
 * opaque tokens. No javac. The strategy reads {@code @Ambient}
 * itself — an unstubbed {@code param.getAnnotation(Ambient)} on a plain (non-{@code @Ambient}) mocked parameter
 * returns {@code null}, so a plain parameter needs no explicit stubbing.
 */
@Tag('unit')
class MethodCallBridgeSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror target = Mock()

    def 'returns empty when callableMethods is null'() {
        when:
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> null
        0 * _

        expect:
        specs.empty
    }

    def 'returns empty when callableMethods produces an empty stream'() {
        CallableMethods callableMethods = Mock()

        when:
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing(target) >> Stream.empty()
        0 * _

        expect:
        specs.empty
    }

    def 'without a method for the target, the one for the source is named as the route to add'() {
        CallableMethods callableMethods = Mock()
        def from = TypeUse.nonNull([toString: { 'a.Source' }] as TypeMirror)
        def to = TypeUse.nonNull([toString: { 'a.Target' }] as TypeMirror)

        when:
        def answers = new MethodCallBridge().rules(Goals.demanding(to, from), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing(to.type) >> Stream.empty()
        0 * _

        expect:
        answers == [Decline.of('a method of the mapper', 'no method takes a.Source and returns a.Target')
                .correcting("Add a method such as 'a.Target convert(a.Source source)'")]
    }

    def 'emits a one-premise call operation when CallableMethods provides a matching candidate'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        VariableElement param = Mock()
        TypeMirror paramType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [paramType], receiver)

        when:
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing(target) >> Stream.of(candidate)
        2 * method.parameters >> [param]
        2 * method.simpleName >> nameOf('concat')
        1 * param.simpleName >> nameOf('arg')
        2 * param.getAnnotation(Ambient) >> null
        1 * ctx.isAssignable(target, target) >> true
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(paramType, param) >> TypeUse.nonNull(paramType)
        1 * ctx.typeUse(target, method) >> TypeUse.nonNull(target)
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            codegen instanceof OperationCodegen
            premises == [Premise.from('arg', TypeUse.nonNull(paramType))]
            weight == Weights.STEP
            result == Optional.of(TypeUse.nonNull(target))
        }
    }

    def 'rejects a candidate whose method takes more than one non-ambient parameter'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        VariableElement first = Mock()
        VariableElement second = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [Mock(TypeMirror), Mock(TypeMirror)], receiver)

        when:
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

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
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing(target) >> Stream.of(candidate)
        2 * method.parameters >> [taxFactor, order]
        2 * method.simpleName >> nameOf('mapPrice')
        2 * taxFactor.getAnnotation(Ambient) >> null
        1 * taxFactor.simpleName >> nameOf('taxFactor')
        3 * order.simpleName >> nameOf('order')
        2 * order.getAnnotation(Ambient) >> ambient()
        1 * ctx.isAssignable(target, target) >> true
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(taxFactorType, taxFactor) >> TypeUse.nonNull(taxFactorType)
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
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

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

    def 'ruleFor makes a call with one step of weight, and names the premise after the parameter'() {
        ExecutableElement method = Mock()
        VariableElement param = Mock()
        TypeMirror paramType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [paramType], receiver)

        when:
        def spec = new MethodCallBridge().ruleFor(candidate, false, ctx)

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
        spec.kind == Rule.Kind.CALL
        spec.weight == Weights.STEP
        spec.premises[0].name == 'arg'
        spec.premises[0].type.type.is(paramType)
        spec.label == 'concat(…)'
        spec.call.get().is(candidate)
    }

    def 'premiseFor types the premise with the type use at the parameter'() {
        VariableElement param = Mock()
        TypeMirror paramType = Mock()

        when:
        def premise = new MethodCallBridge().premiseFor(param, paramType, false, ctx)

        then:
        1 * param.simpleName >> nameOf('arg')
        1 * param.getAnnotation(Ambient) >> null
        1 * ctx.typeUse(paramType, param) >> TypeUse.nonNull(paramType)
        0 * _

        expect:
        premise.type.nullness == Nullability.NON_NULL
        premise.type.type.is(paramType)
        premise.name == 'arg'
    }

    def 'ruleFor emits the premises in declaration order, an ambient one with its name beside the mapped one'() {
        ExecutableElement method = Mock()
        VariableElement taxFactor = Mock()
        VariableElement order = Mock()
        TypeMirror taxFactorType = Mock()
        TypeMirror orderType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [taxFactorType, orderType], receiver)

        when:
        def spec = new MethodCallBridge().ruleFor(candidate, false, ctx)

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
        spec.premises == [Premise.from('taxFactor', TypeUse.nonNull(taxFactorType)),
                          Premise.named('order', TypeUse.nonNull(orderType), 'order')]
    }

    def 'renderCodegen renders receiver.method(arg) chained via the zero-width wrap marker'() {
        ExecutableElement method = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [], receiver)
        def premise = Premise.from('arg', TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def rendered = CodeBlock.of('$L\n',
                new MethodCallBridge().renderCodegen(candidate, [premise]).render(byNameInput(arg: CodeBlock.of('$N', 'x'))))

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
        def taxFactor = Premise.from('taxFactor', TypeUse.nonNull(Mock(TypeMirror)))
        def order = Premise.named('order', TypeUse.nonNull(Mock(TypeMirror)), 'order')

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
        def order = Premise.named('order', TypeUse.nonNull(Mock(TypeMirror)), 'order')
        def taxFactor = Premise.from('taxFactor', TypeUse.nonNull(Mock(TypeMirror)))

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

    def 'a goal with a named method is answered by the methods of that name, not by their result'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        VariableElement param = Mock()
        TypeMirror returnType = Mock()
        TypeMirror paramType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, returnType, [paramType], receiver)
        Goal goal = Mock()

        when:
        def answers = new MethodCallBridge().rules(goal, ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * goal.using() >> Optional.of('conv')
        1 * goal.hasNamedArguments() >> false
        1 * callableMethods.named('conv') >> Stream.of(candidate)
        2 * method.parameters >> [param]
        2 * method.simpleName >> nameOf('conv')
        1 * param.simpleName >> nameOf('arg')
        2 * param.getAnnotation(Ambient) >> null
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(paramType, param) >> TypeUse.nonNull(paramType)
        1 * ctx.typeUse(returnType, method) >> TypeUse.nonNull(returnType)
        0 * _

        expect:
        answers*.result == [Optional.of(TypeUse.nonNull(returnType))]
    }

    def 'a name of methods with another number of mapped parameters is refused with the number'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        VariableElement first = Mock()
        VariableElement second = Mock()
        def candidate = candidateOf(method, target, [Mock(TypeMirror), Mock(TypeMirror)], Mock(Receiver))

        when:
        def answers = new MethodCallBridge().named('conv', false, callableMethods, ctx).toList()

        then:
        1 * callableMethods.named('conv') >> Stream.of(candidate)
        2 * method.parameters >> [first, second]
        2 * first.getAnnotation(Ambient) >> null
        2 * second.getAnnotation(Ambient) >> null
        0 * _

        expect:
        textOf(answers.first()) == 'using = "conv": the method must have exactly one mapped parameter, and \'' +
                method + '\' has 2 parameters without @Ambient'
    }

    def 'without a source, a method gets its parameters by name: #cause'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        VariableElement first = Mock()
        VariableElement second = Mock()
        TypeMirror firstType = Mock()
        TypeMirror secondType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [firstType, secondType], receiver)

        when:
        def answers = new MethodCallBridge().named('conv', true, callableMethods, ctx).toList()

        then:
        1 * callableMethods.named('conv') >> Stream.of(candidate)
        2 * method.parameters >> [first, second]
        2 * method.simpleName >> nameOf('conv')
        (1.._) * first.getAnnotation(Ambient) >> null
        (1.._) * second.getAnnotation(Ambient) >> (mapped == 1 ? ambient('locale') : null)
        1 * first.simpleName >> nameOf('account')
        1 * second.simpleName >> nameOf('settings')
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(firstType, first) >> TypeUse.nonNull(firstType)
        1 * ctx.typeUse(secondType, second) >> TypeUse.nonNull(secondType)
        1 * ctx.typeUse(target, method) >> TypeUse.nonNull(target)
        0 * _

        expect:
        def premises = []
        answers.first().match({ rule -> premises = rule.premises }, { refusal -> }) { decline -> }
        premises*.kind == [Premise.Kind.INPUT, kind]
        premises*.name == ['account', 'settings']

        where:
        cause            | mapped | kind
        'two mapped'     | 2      | Premise.Kind.INPUT
        'one is ambient' | 1      | Premise.Kind.NAMED
    }

    def 'without a source, a method needs a mapped parameter'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        VariableElement param = Mock()
        def candidate = candidateOf(method, target, [Mock(TypeMirror)], Mock(Receiver))

        when:
        def answers = new MethodCallBridge().named('conv', true, callableMethods, ctx).toList()

        then:
        1 * callableMethods.named('conv') >> Stream.of(candidate)
        1 * method.parameters >> [param]
        1 * param.getAnnotation(Ambient) >> ambient('locale')
        0 * _

        expect:
        textOf(answers.first()) == 'using = "conv": the method must have at least one mapped parameter, and \'' +
                method + '\' has none without @Ambient'
    }

    private static String textOf(final Answer answer) {
        def text = null
        answer.match({ rule -> }, { refusal -> text = refusal.reason.apply(null).get() }) { decline -> }
        text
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
