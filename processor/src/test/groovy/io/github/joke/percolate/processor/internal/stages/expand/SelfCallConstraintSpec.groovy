package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ChildScope
import io.github.joke.percolate.processor.internal.graph.ElementLocation
import io.github.joke.percolate.processor.internal.graph.InputDecl
import io.github.joke.percolate.processor.internal.graph.Location
import io.github.joke.percolate.processor.internal.graph.MethodScope
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Visibility
import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.BoundPort
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.ThisReceiver
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Modifier
import javax.lang.model.element.Name
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror

/**
 * {@link SelfCallConstraint} unit-tested mock-only: the engine's own landing constraint (design D8 of change
 * {@code decouple-engine-from-strategy-semantics}) refusing a call that would land the method being generated on its
 * own whole parameter. Method shape is read through coerced {@link ExecutableElement} stand-ins and the
 * {@link ResolveCtx} type-query seam; binding identity is compared through the opaque {@link BoundPort} value
 * identity, never the graph.
 */
@Tag('unit')
class SelfCallConstraintSpec extends Specification {

    ResolveCtx ctx = Mock()
    Codegen codegen = Mock()
    TypeMirror returnType = Mock()
    TypeMirror paramType = Mock()

    def 'refuses a same-shaped abstract self-call bound to the enclosing method\'s own whole parameter'() {
        def method = abstractMethod('dto')
        def constraint = new SelfCallConstraint(ctx, new MethodScope(method), ['dto', 'part'])
        def candidate = callSpec('map(…)', method)

        when:
        def refusal = constraint.check(candidate, [boundTo(parameterRoot('dto'))])

        then:
        1 * ctx.isSameType(returnType, returnType) >> true
        1 * ctx.isSameType(paramType, paramType) >> true
        0 * _

        expect:
        refusal.get().subject == Subjects.none()
        refusal.get().message == constraint.message(candidate, paramType)
    }

    def 'the refusal names the source, the return type and the conversion that is missing'() {
        def method = new ResolvedMethod(element([:]), FakeType.declared('Out'), [FakeType.declared('In')], [])
        def constraint = new SelfCallConstraint(ctx, new MethodScope(method), [])

        when:
        def message = constraint.message(callSpec('map(…)', method), FakeType.declared('Source'))

        then:
        0 * _

        expect:
        message == "no conversion from Source to Out: 'map(…)' would call the generated method again on its whole" +
                ' source and never end. Add a method that converts Source, or a part of it such as its element type'
    }

    def 'the source type of the path #path is #expected'() {
        def types = [named: FakeType.declared('Named'), argument: FakeType.declared('Argument')]
        def declaration = new InputDecl(parameterRoot('dto'), types.named, Nullability.NON_NULL, 'dto', Visibility.LOCAL)
        def scope = new MethodScope(abstractMethod('dto'), [declaration])

        when:
        def sourceType = new SelfCallConstraint(ctx, scope, path).sourceType(types.argument)

        then:
        0 * _

        expect:
        sourceType.is(types[expected])

        where:
        path             | expected
        []               | 'argument'
        ['dto']          | 'named'
        ['other']        | 'argument'
        ['dto', 'inner'] | 'named'
    }

    def 'admits a same-shaped abstract call bound to a sub-part of the parameter rather than its root'() {
        def method = abstractMethod('dto')
        def constraint = new SelfCallConstraint(ctx, new MethodScope(method), ['dto', 'part'])

        when:
        def refusal = constraint.check(callSpec('map(…)', method), [boundTo(new SourceLocation(new AccessPath(['dto', 'street'])))])

        then:
        1 * ctx.isSameType(returnType, returnType) >> true
        1 * ctx.isSameType(paramType, paramType) >> true
        0 * _

        expect:
        refusal.empty
    }

    def 'admits an ambient argument, which is always the parameter itself'() {
        def method = abstractMethod('dto')
        def constraint = new SelfCallConstraint(ctx, new MethodScope(method), [])
        def ambient = Port.byName('context', paramType, Nullability.NON_NULL, 'dto')

        when:
        def refusal = constraint.check(callSpec('map(…)', method), [boundTo(parameterRoot('dto'), ambient)])

        then:
        1 * ctx.isSameType(returnType, returnType) >> true
        1 * ctx.isSameType(paramType, paramType) >> true
        0 * _

        expect:
        refusal.empty
    }

    def 'an argument at #location on a demand of the source path #sourcePath is refused: #refused'() {
        def method = abstractMethod('dto')
        def constraint = new SelfCallConstraint(ctx, new MethodScope(method), sourcePath)

        when:
        def refusal = constraint.check(callSpec('map(…)', method), [boundTo(location)])

        then:
        1 * ctx.isSameType(returnType, returnType) >> true
        1 * ctx.isSameType(paramType, paramType) >> true
        0 * _

        expect:
        refusal.present == refused

        where:
        location                               | sourcePath      | refused
        new TargetLocation(TargetPath.of(''))  | []              | true
        new TargetLocation(TargetPath.of('a')) | ['dto']         | true
        new TargetLocation(TargetPath.of(''))  | ['dto', 'part'] | false
        new ElementLocation()                  | []              | false
    }

    def 'isRebuiltParameter holds only for an intermediate of a demand on the whole parameter'() {
        def constraint = new SelfCallConstraint(ctx, new MethodScope(abstractMethod('dto')), sourcePath)

        when:
        def rebuilt = constraint.isRebuiltParameter(location)

        then:
        0 * _

        expect:
        rebuilt == expected

        where:
        location                              | sourcePath      | expected
        new TargetLocation(TargetPath.of('')) | []              | true
        new TargetLocation(TargetPath.of('')) | ['dto']         | true
        new TargetLocation(TargetPath.of('')) | ['dto', 'part'] | false
        new ElementLocation()                 | []              | false
    }

    def 'refuses a same-shaped method of a used type, because the author wants the generated body'() {
        def method = new ResolvedMethod(element([getModifiers : { -> [Modifier.ABSTRACT] as Set },
                                                 getParameters: { -> [parameter('dto', paramType)] }]),
                FakeType.declared('Out'), [paramType], [])
        def constraint = new SelfCallConstraint(ctx, new MethodScope(method), [])
        def candidate = callSpec('map(…)', methodOf([modifier], ['other']), Mock(Receiver))

        when:
        def refusal = constraint.check(candidate, [boundTo(parameterRoot('dto'))])

        then:
        1 * ctx.isSameType(returnType, method.returnType) >> true
        1 * ctx.isSameType(paramType, paramType) >> true
        0 * _

        expect:
        refusal.get().message == "no conversion from ${paramType} to Out: 'map(…)' of a used type has the same types," +
                ' and percolate does not delegate an abstract method to it. Remove one of the two methods, or add a' +
                " method that converts ${paramType}, or a part of it such as its element type"

        where:
        modifier << [Modifier.ABSTRACT, Modifier.PUBLIC]
    }

    def 'refuses an inherited generic self-call by its resolved types'() {
        ExecutableElement declaration = element([getModifiers : { -> [Modifier.ABSTRACT] as Set },
                                                 getParameters: { -> [parameter('dto', Mock(TypeMirror))] }])
        def inherited = new ResolvedMethod(declaration, returnType, [paramType], [])
        def constraint = new SelfCallConstraint(ctx, new MethodScope(inherited), ['dto', 'part'])

        when:
        def refusal = constraint.check(callSpec('map(…)', inherited), [boundTo(parameterRoot('dto'))])

        then:
        1 * ctx.isSameType(returnType, returnType) >> true
        1 * ctx.isSameType(paramType, paramType) >> true
        0 * _

        expect:
        refusal.present
    }

    def 'admits a candidate carrying no call target at all'() {
        def constraint = new SelfCallConstraint(ctx, new MethodScope(abstractMethod('dto')), ['dto', 'part'])
        def candidate = OperationSpec.of('copy', codegen, 1, [], returnType, Nullability.NON_NULL)

        when:
        def refusal = constraint.check(candidate, [boundTo(parameterRoot('dto'))])

        then:
        0 * _

        expect:
        refusal.empty
    }

    def 'admits a call target that is not abstract — a default method is real delegation, not recursion'() {
        def method = abstractMethod('dto')
        def constraint = new SelfCallConstraint(ctx, new MethodScope(method), ['dto', 'part'])
        def defaultMethod = methodOf([Modifier.DEFAULT], ['dto'])

        when:
        def refusal = constraint.check(callSpec('helper(…)', defaultMethod), [boundTo(parameterRoot('dto'))])

        then:
        0 * _

        expect:
        refusal.empty
    }

    def 'admits any candidate at all when the enclosing scope is not a method scope'() {
        Scope childScope = Mock()
        def constraint = new SelfCallConstraint(ctx, childScope, ['dto', 'part'])
        def method = abstractMethod('dto')

        when:
        def refusal = constraint.check(callSpec('map(…)', method), [boundTo(parameterRoot('dto'))])

        then:
        0 * _

        expect:
        refusal.empty
    }

    def 'isRefusedCallTarget holds for an abstract, same-shaped call target'() {
        def method = abstractMethod('dto')
        def constraint = new SelfCallConstraint(ctx, new MethodScope(method), ['dto', 'part'])
        def candidate = callSpec('map(…)', method)

        when:
        def same = constraint.isRefusedCallTarget(candidate)

        then:
        1 * ctx.isSameType(returnType, returnType) >> true
        1 * ctx.isSameType(paramType, paramType) >> true
        0 * _

        expect:
        same
    }

    def 'isRefusedCallTarget is false for an abstract call target of a different shape'() {
        def method = abstractMethod('dto')
        def constraint = new SelfCallConstraint(ctx, new MethodScope(method), ['dto', 'part'])
        def other = methodOf([Modifier.ABSTRACT], ['dto', 'locale'])

        when:
        def same = constraint.isRefusedCallTarget(callSpec('map(…)', other))

        then:
        0 * _

        expect:
        !same
    }

    def 'a call target with the modifier #modifier on #receiver is abstract: #isAbstract, used: #isUsed'() {
        def constraint = new SelfCallConstraint(ctx, new MethodScope(abstractMethod('dto')), ['dto', 'part'])
        def target = new MethodCandidate(methodOf([modifier], ['dto']), receiver)

        when:
        def actual = [constraint.isAbstract(target), constraint.isUsed(target)]

        then:
        0 * _

        expect:
        actual == [isAbstract, isUsed]

        where:
        modifier          | receiver                      || isAbstract | isUsed
        Modifier.ABSTRACT | ThisReceiver.INSTANCE         || true       | false
        Modifier.DEFAULT  | ThisReceiver.INSTANCE         || false      | false
        Modifier.PUBLIC   | new FieldReceiver('other', 1) || false      | true
    }

    def 'parameterRootLocations is one LEAF source location per parameter, keyed by its own name'() {
        def constraint = new SelfCallConstraint(ctx, new MethodScope(abstractMethod('dto')), ['dto', 'part'])

        when:
        def locations = constraint.parameterRootLocations(methodOf([Modifier.ABSTRACT], ['dto', 'locale']).method)

        then:
        0 * _

        expect:
        locations == [parameterRoot('dto'), parameterRoot('locale')] as Set
    }

    def 'parameterRootLocations is empty for a method taking no parameters'() {
        def constraint = new SelfCallConstraint(ctx, new MethodScope(abstractMethod('dto')), ['dto', 'part'])

        when:
        def locations = constraint.parameterRootLocations(methodOf([Modifier.ABSTRACT], []).method)

        then:
        0 * _

        expect:
        locations.empty
    }

    def 'sameShape is false when the parameter counts differ, without asking the seam anything'() {
        def constraint = new SelfCallConstraint(ctx, new MethodScope(abstractMethod('dto')), ['dto', 'part'])

        when:
        def same = constraint.sameShape(methodOf([Modifier.ABSTRACT], ['dto']), methodOf([Modifier.ABSTRACT], []))

        then:
        0 * _

        expect:
        !same
    }

    def 'sameShape is false when the return types differ, without comparing any parameter'() {
        def constraint = new SelfCallConstraint(ctx, new MethodScope(abstractMethod('dto')), ['dto', 'part'])

        when:
        def same = constraint.sameShape(methodOf([Modifier.ABSTRACT], ['dto']), methodOf([Modifier.ABSTRACT], ['other']))

        then:
        1 * ctx.isSameType(returnType, returnType) >> false
        0 * _

        expect:
        !same
    }

    def 'sameShape is false when a parameter type differs positionally'() {
        def constraint = new SelfCallConstraint(ctx, new MethodScope(abstractMethod('dto')), ['dto', 'part'])
        TypeMirror otherParamType = Mock()
        def other = new ResolvedMethod(Mock(ExecutableElement), returnType, [otherParamType], [])

        when:
        def same = constraint.sameShape(methodOf([Modifier.ABSTRACT], ['dto']), other)

        then:
        1 * ctx.isSameType(returnType, returnType) >> true
        1 * ctx.isSameType(paramType, otherParamType) >> false
        0 * _

        expect:
        !same
    }

    def 'sameShape holds for equal parameter types and return type, whatever the names'() {
        def constraint = new SelfCallConstraint(ctx, new MethodScope(abstractMethod('dto')), ['dto', 'part'])

        when:
        def same = constraint.sameShape(methodOf([Modifier.ABSTRACT], ['dto']), methodOf([Modifier.ABSTRACT], ['other']))

        then:
        1 * ctx.isSameType(returnType, returnType) >> true
        1 * ctx.isSameType(paramType, paramType) >> true
        0 * _

        expect:
        same
    }

    // ---- sourceLocation: an element with the binding of its owner stands for the source of that owner ------------

    def 'an element that stands for the whole parameter is refused like the parameter'() {
        def method = abstractMethod('dto')
        def constraint = new SelfCallConstraint(ctx, new MethodScope(method), ['dto', 'part'])
        def candidate = callSpec('map(…)', method)
        ChildScope child = Mock()
        def element = new ElementLocation('dto')
        def bound = new BoundPort(Port.byTypeOrDecline('value', paramType, Nullability.NON_NULL),
                new AddValue(child, element, paramType, Nullability.NON_NULL))

        when:
        def refusal = constraint.check(candidate, [bound])

        then:
        1 * child.elementInput >> input(element)
        1 * child.ownerSource >> Optional.of(
                new AddValue(Mock(Scope), parameterRoot('dto'), paramType, Nullability.NULLABLE))
        1 * ctx.isSameType(returnType, returnType) >> true
        1 * ctx.isSameType(paramType, paramType) >> true
        0 * _

        expect:
        refusal.present
    }

    def 'the location of a container element is the element'() {
        ChildScope child = Mock()
        def element = new ElementLocation()

        when:
        def location = constraint().sourceLocation(new AddValue(child, element, paramType, Nullability.NON_NULL))

        then:
        1 * child.elementInput >> input(element)
        1 * child.ownerSource >> Optional.empty()
        0 * _

        expect:
        location == element
    }

    def 'an element of an enclosing child is resolved in that child'() {
        ChildScope inner = Mock()
        ChildScope outer = Mock()
        def element = new ElementLocation('dto')

        when:
        def location = constraint().sourceLocation(new AddValue(inner, element, paramType, Nullability.NON_NULL))

        then:
        1 * inner.elementInput >> input(new ElementLocation('<element>'))
        1 * inner.parent() >> Optional.of(outer)
        1 * outer.elementInput >> input(element)
        1 * outer.ownerSource >> Optional.of(
                new AddValue(Mock(Scope), parameterRoot('dto'), paramType, Nullability.NULLABLE))
        0 * _

        expect:
        location == parameterRoot('dto')
    }

    def 'each other value has its own location'() {
        when:
        def location = constraint().sourceLocation(new AddValue(scope, own, paramType, Nullability.NON_NULL))

        then:
        0 * _

        expect:
        location == own

        where:
        scope            | own
        Mock(ChildScope) | new TargetLocation(TargetPath.of('a'))
        Mock(Scope)      | new ElementLocation()
    }

    private static Location parameterRoot(final String name) {
        new SourceLocation(AccessPath.of(name))
    }

    private static ExecutableElement element(final Map<String, Closure> members) {
        members as ExecutableElement
    }

    private static VariableElement parameter(final String name, final TypeMirror type) {
        [getSimpleName: { -> nameOf(name) }, asType: { -> type }] as VariableElement
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private SelfCallConstraint constraint() {
        new SelfCallConstraint(ctx, Mock(Scope), [])
    }

    private InputDecl input(final Location location) {
        new InputDecl(location, paramType, Nullability.NON_NULL, 'x', Visibility.LOCAL)
    }

    private OperationSpec callSpec(
            final String label, final ResolvedMethod target, final Receiver receiver = ThisReceiver.INSTANCE) {
        OperationSpec.callOf(
                label, codegen, 1, [], returnType, Nullability.NON_NULL, new MethodCandidate(target, receiver))
    }

    private BoundPort boundTo(
            final Location location,
            final Port port = Port.byTypeOrDecline('value', paramType, Nullability.NON_NULL)) {
        new BoundPort(
                port,
                new AddValue(Mock(Scope), location, paramType, Nullability.NON_NULL))
    }

    private ResolvedMethod abstractMethod(final String parameterName) {
        methodOf([Modifier.ABSTRACT], [parameterName])
    }

    // Coerced stand-ins rather than mocks: the constraint reads only these two members, and a mock's every read
    // would count against the strict interaction budget the seam questions are pinned with.
    private ResolvedMethod methodOf(final List<Modifier> modifiers, final List<String> parameterNames) {
        def declaration = element([getModifiers : { -> modifiers as Set },
                                   getParameters: { -> parameterNames.collect { parameter(it, paramType) } }])
        new ResolvedMethod(declaration, returnType, parameterNames.collect { paramType }, [])
    }
}
