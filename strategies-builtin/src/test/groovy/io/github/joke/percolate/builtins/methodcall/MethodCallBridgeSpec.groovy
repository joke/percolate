package io.github.joke.percolate.builtins.methodcall

import io.github.joke.percolate.spi.conversion.Decline
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.conversion.Answer
import io.github.joke.percolate.spi.method.CallParameter
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.method.CallableMethods
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.method.MethodCandidate
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.method.Receiver
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link MethodCallBridge} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}, extended by {@code decouple-engine-from-strategy-semantics}):
 * candidate filtering and spec assembly are driven by a mocked {@code CallableMethods}/{@code ResolveCtx} over
 * opaque tokens. No javac. The candidate describes its parameters, so
 * the strategy reads no annotation.
 */
@Tag('unit')
class MethodCallBridgeSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror target = Mock()

    def 'returns empty when callableMethods produces an empty stream'() {
        CallableMethods callableMethods = Mock()

        when:
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing { it.type.is(target) } >> Stream.empty()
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
        1 * callableMethods.producing(to) >> Stream.empty()
        0 * _

        expect:
        answers == [Decline.of('a method of the mapper', 'no method takes a.Source and returns a.Target')
                .correcting("Add a method such as 'a.Target convert(a.Source source)'")]
    }

    def 'emits a one-premise call operation when CallableMethods provides a matching candidate'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        TypeMirror paramType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [mapped('arg', paramType)], receiver)

        when:
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing { it.type.is(target) } >> Stream.of(candidate)
        1 * method.simpleName >> nameOf('concat')
        1 * ctx.isAssignableType({ it.type.is(target) }) { it.type.is(target) } >> true
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(target, method) >> TypeUse.nonNull(target)
        1 * method.simpleName >> nameOf('concat')
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            codegen.form() == Codegen.Form.EXPRESSION
            premises == [Premise.from('arg', TypeUse.nonNull(paramType))]
            weight == Weights.STEP
            result == Optional.of(TypeUse.nonNull(target))
        }
    }

    def 'rejects a candidate whose method takes more than one mapped parameter'() {
        CallableMethods callableMethods = Mock()
        def candidate = candidateOf(Mock(ExecutableElement), target,
                [mapped('first', Mock(TypeMirror)), mapped('second', Mock(TypeMirror))], Mock(Receiver))

        when:
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing { it.type.is(target) } >> Stream.of(candidate)
        0 * _

        expect:
        specs.empty
    }

    def 'accepts a candidate with one inherited parameter beside the single mapped one'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target,
                [mapped('taxFactor', Mock(TypeMirror)), keyed('order', Mock(TypeMirror), 'order')], receiver)

        when:
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing { it.type.is(target) } >> Stream.of(candidate)
        2 * method.simpleName >> nameOf('mapPrice')
        1 * ctx.isAssignableType({ it.type.is(target) }) { it.type.is(target) } >> true
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(target, method) >> TypeUse.nonNull(target)
        0 * _

        expect:
        specs.size() == 1
    }

    def 'rejects a candidate whose return type is not assignable to the demanded target'() {
        CallableMethods callableMethods = Mock()
        TypeMirror returnType = Mock()
        def candidate = candidateOf(Mock(ExecutableElement), returnType, [mapped('arg', Mock(TypeMirror))], Mock(Receiver))

        when:
        def specs = new MethodCallBridge().rules(Goals.forTarget(target), ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * callableMethods.producing { it.type.is(target) } >> Stream.of(candidate)
        1 * ctx.isAssignableType({ it.type.is(returnType) }) { it.type.is(target) } >> false
        0 * _

        expect:
        specs.empty
    }

    def 'ruleFor makes a call with one step of weight, and names the premise after the parameter'() {
        ExecutableElement method = Mock()
        TypeMirror paramType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target, [mapped('arg', paramType)], receiver)

        when:
        def spec = new MethodCallBridge().ruleFor(candidate, false, ctx)

        then:
        2 * method.simpleName >> nameOf('concat')
        1 * receiver.asExpression() >> CodeBlock.of('obj')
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

    def 'premiseFor makes a premise with the name and the type of the parameter: by name #byName'() {
        TypeMirror type = Mock()

        when:
        def premise = new MethodCallBridge().premiseFor(mapped('arg', type), byName)

        then:
        0 * _

        expect:
        premise == expected.call('arg', TypeUse.nonNull(type))

        where:
        byName | expected
        false  | { name, use -> Premise.from(name, use) }
        true   | { name, use -> Premise.input(name, use) }
    }

    def 'ruleFor emits the premises in declaration order, an inherited one with its key beside the mapped one'() {
        ExecutableElement method = Mock()
        TypeMirror taxFactorType = Mock()
        TypeMirror orderType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, target,
                [mapped('taxFactor', taxFactorType), keyed('order', orderType, 'tenant')], receiver)

        when:
        def spec = new MethodCallBridge().ruleFor(candidate, false, ctx)

        then:
        2 * method.simpleName >> nameOf('mapPrice')
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(target, method) >> TypeUse.nonNull(target)
        0 * _

        expect:
        spec.premises == [Premise.from('taxFactor', TypeUse.nonNull(taxFactorType)),
                          Premise.named('order', TypeUse.nonNull(orderType), 'tenant')]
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

    def 'a goal with a named method is answered by the methods of that name, not by their result'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        TypeMirror returnType = Mock()
        Receiver receiver = Mock()
        def candidate = candidateOf(method, returnType, [mapped('arg', Mock(TypeMirror))], receiver)
        Goal goal = Mock()

        when:
        def answers = new MethodCallBridge().rules(goal, ctx).toList()

        then:
        1 * ctx.callableMethods() >> callableMethods
        1 * goal.using() >> Optional.of('conv')
        1 * goal.hasNamedArguments() >> false
        1 * callableMethods.named('conv') >> Stream.of(candidate)
        2 * method.simpleName >> nameOf('conv')
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(returnType, method) >> TypeUse.nonNull(returnType)
        0 * _

        expect:
        answers*.result == [Optional.of(TypeUse.nonNull(returnType))]
    }

    def 'a name of methods with another number of mapped parameters is refused with the number'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        def candidate = candidateOf(method, target,
                [mapped('first', Mock(TypeMirror)), mapped('second', Mock(TypeMirror))], Mock(Receiver))

        when:
        def answers = new MethodCallBridge().named('conv', false, callableMethods, ctx).toList()

        then:
        1 * callableMethods.named('conv') >> Stream.of(candidate)
        0 * _

        expect:
        textOf(answers.first()) == 'using = "conv": the method must have exactly one mapped parameter, and \'' +
                method + '\' has 2 parameters without @Ambient'
    }

    def 'without a source, a method gets its parameters by name: #cause'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        TypeMirror firstType = Mock()
        TypeMirror secondType = Mock()
        Receiver receiver = Mock()
        def second = key == null ? mapped('settings', secondType) : keyed('settings', secondType, key)
        def candidate = candidateOf(method, target, [mapped('account', firstType), second], receiver)

        when:
        def answers = new MethodCallBridge().named('conv', true, callableMethods, ctx).toList()

        then:
        1 * callableMethods.named('conv') >> Stream.of(candidate)
        2 * method.simpleName >> nameOf('conv')
        1 * receiver.asExpression() >> CodeBlock.of('obj')
        1 * ctx.typeUse(target, method) >> TypeUse.nonNull(target)
        0 * _

        expect:
        def premises = []
        answers.first().match({ rule -> premises = rule.premises }, { refusal -> }) { decline -> }
        premises*.kind == [Premise.Kind.INPUT, kind]
        premises*.name == ['account', 'settings']

        where:
        cause              | key      | kind
        'two mapped'       | null     | Premise.Kind.INPUT
        'one is inherited' | 'locale' | Premise.Kind.NAMED
    }

    def 'without a source, a method needs a mapped parameter'() {
        CallableMethods callableMethods = Mock()
        ExecutableElement method = Mock()
        def candidate = candidateOf(method, target, [keyed('locale', Mock(TypeMirror), 'locale')], Mock(Receiver))

        when:
        def answers = new MethodCallBridge().named('conv', true, callableMethods, ctx).toList()

        then:
        1 * callableMethods.named('conv') >> Stream.of(candidate)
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

    private static CodeContext byNameInput(final Map<String, CodeBlock> values) {
        [value: { String slotName -> values[slotName] }] as CodeContext
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private static CallParameter mapped(final String name, final TypeMirror type) {
        new CallParameter(name, TypeUse.nonNull(type), Optional.empty())
    }

    private static CallParameter keyed(final String name, final TypeMirror type, final String key) {
        new CallParameter(name, TypeUse.nonNull(type), Optional.of(key))
    }

    private MethodCandidate candidateOf(
            final ExecutableElement method, final TypeMirror returnType, final List<CallParameter> parameters,
            final Receiver receiver) {
        new MethodCandidate(
                new ResolvedMethod(method, returnType, parameters*.type*.type, []), receiver, parameters,
                Optional.empty())
    }
}
