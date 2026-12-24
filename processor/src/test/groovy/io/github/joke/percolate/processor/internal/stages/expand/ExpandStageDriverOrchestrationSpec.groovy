package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ChildScope
import io.github.joke.percolate.processor.internal.graph.Location
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.Operation
import io.github.joke.percolate.processor.internal.graph.Refusal
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.spi.BoundPort
import io.github.joke.percolate.spi.ChildScopeSpec
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Constraint
import io.github.joke.percolate.spi.Offer
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@code ExpandStage.Driver}'s own orchestrating methods, unit-tested by mocking their direct collaborators — the
 * engine-test-quality scenario for an orchestrator: {@code land} mocks {@link PortBinder}/{@link OperationLander}
 * and {@link TargetProducer#constraintsFor}, exercising the demand-scoped admissibility mechanism (design D8 of
 * change {@code decouple-engine-from-strategy-semantics}) — the driver's own built-in self-call constraint is a
 * structural no-op here because {@code scope} is a bare {@link Scope} mock, never a {@code MethodScope}; {@code
 * expandValue} mocks {@link TargetProducer}/{@link SourcePathDescender} and asserts the composition, rather than
 * driving a full seed-and-expand pass (that full-pipeline behaviour is pinned by the compile-based feature-e2e
 * layer, per design {@code decompose-engine-stages} D7).
 */
@Tag('unit')
class ExpandStageDriverOrchestrationSpec extends Specification {

    MapperGraph graph = Mock()
    TargetProducer targetProducer = Mock()
    MissingSource missingSource = Mock()
    NullableResult nullableResult = Mock()
    SourcePathDescender sourcePathDescender = Mock()
    PortBinder portBinder = Mock()
    ResolveCtx resolveCtx = Mock()
    OperationLander operationLander = Mock()

    // ---- land: bind -> admissibility -> operationLander, a pure function of its inputs -------------------------

    def 'land binds the spec\'s ports and lands the operation when no constraint refuses'() {
        def driver = driver()
        Value output = Mock()
        def loc = new TargetLocation(TargetPath.of('addr'))
        Scope scope = Mock()
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def spec = OperationSpec.of('new', codegen, 1, [], TypeUse.nonNull(type))
        def demanded = TypeUse.nonNull(Mock(TypeMirror))
        def ports = []
        AddValue outputAddValue = Mock()
        Operation landed = Mock()

        when:
        def result = driver.land(output, spec, null)

        then:
        output.loc >> loc
        1 * output.use >> demanded
        1 * resolveCtx.isAssignable(spec.output, demanded) >> true
        output.scope >> scope
        scope.bindingScope() >> scope
        1 * portBinder.bind(output, 'addr', spec, null) >> Optional.of(ports)
        1 * targetProducer.pinnedSourcePath(scope, TargetPath.of('addr')) >> []
        1 * targetProducer.constraintsFor(output) >> []
        1 * operationLander.outputOf(output) >> outputAddValue
        1 * operationLander.landOperation(spec, ports, outputAddValue) >> landed
        0 * _

        expect:
        result.get().is(landed)
    }

    def 'land declines a nullable result for a non-null demand and records the reason'() {
        def driver = driver()
        Value output = Mock()
        Scope scope = Mock()
        def spec = OperationSpec.of('conv', Mock(Codegen), 1, [], TypeUse.nullable(Mock(TypeMirror)))
        def demanded = TypeUse.nonNull(Mock(TypeMirror))
        def refusal = new Refusal(Subjects.none(), 'can be null')

        when:
        def result = driver.land(output, spec, null)

        then:
        output.loc >> new TargetLocation(TargetPath.of('addr'))
        output.scope >> scope
        scope.bindingScope() >> scope
        1 * portBinder.bind(output, 'addr', spec, null) >> Optional.of([])
        1 * targetProducer.pinnedSourcePath(scope, TargetPath.of('addr')) >> []
        1 * targetProducer.constraintsFor(output) >> []
        1 * output.use >> demanded
        1 * resolveCtx.isAssignable(spec.output, demanded) >> false
        1 * nullableResult.refusalFor(output, spec, []) >> refusal
        1 * output.addInadmissible(refusal)
        0 * _

        expect:
        result.empty
    }

    def 'a result that is assignable to the demand honours its nullness'() {
        def driver = driver()
        Value output = Mock()
        def spec = OperationSpec.of('conv', Mock(Codegen), 1, [], TypeUse.nonNull(Mock(TypeMirror)))
        def demanded = TypeUse.nullable(Mock(TypeMirror))

        when:
        def actual = driver.honoursNullness(output, spec, [])

        then:
        1 * output.use >> demanded
        1 * resolveCtx.isAssignable(spec.output, demanded) >> true
        0 * _

        expect:
        actual
    }

    def 'land declines when PortBinder cannot bind every port, never consulting admissibility'() {
        def driver = driver()
        Value output = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def spec = OperationSpec.of('copy', codegen, 1, [], TypeUse.nonNull(type))

        when:
        def result = driver.land(output, spec, null)

        then:
        output.loc >> loc
        1 * portBinder.bind(output, '', spec, null) >> Optional.empty()
        0 * _

        expect:
        result.empty
    }

    def 'land declines and records the refusal when a contributed constraint refuses, never landing an operation'() {
        def driver = driver()
        Value output = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        Scope scope = Mock()
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def spec = OperationSpec.of('map', codegen, 1, [], TypeUse.nonNull(type))
        def refusal = new Offer.Refusal(Subjects.none(), 'no')
        Constraint refuses = { OperationSpec candidate, List<BoundPort> boundPorts -> Optional.of(refusal) }

        when:
        def result = driver.land(output, spec, null)

        then:
        output.loc >> loc
        output.scope >> scope
        scope.bindingScope() >> scope
        1 * portBinder.bind(output, '', spec, null) >> Optional.of([])
        1 * targetProducer.pinnedSourcePath(scope, TargetPath.of('')) >> []
        1 * targetProducer.constraintsFor(output) >> [refuses]
        1 * output.addInadmissible(new Refusal(refusal.subject, refusal.message))
        0 * _

        expect:
        result.empty
    }

    def 'land records every constraint\'s refusal when two constraints admit no common candidate'() {
        def driver = driver()
        Value output = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        Scope scope = Mock()
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def spec = OperationSpec.of('map', codegen, 1, [], TypeUse.nonNull(type))
        def first = new Offer.Refusal(Subjects.none(), 'needs a source')
        def second = new Offer.Refusal(Subjects.none(), 'needs a constant')
        Constraint refusesFirst = { OperationSpec candidate, List<BoundPort> boundPorts -> Optional.of(first) }
        Constraint refusesSecond = { OperationSpec candidate, List<BoundPort> boundPorts -> Optional.of(second) }

        when:
        def result = driver.land(output, spec, null)

        then:
        output.loc >> loc
        output.scope >> scope
        scope.bindingScope() >> scope
        1 * portBinder.bind(output, '', spec, null) >> Optional.of([])
        1 * targetProducer.pinnedSourcePath(scope, TargetPath.of('')) >> []
        1 * targetProducer.constraintsFor(output) >> [refusesFirst, refusesSecond]
        1 * output.addInadmissible(new Refusal(first.subject, first.message))
        1 * output.addInadmissible(new Refusal(second.subject, second.message))
        0 * _

        expect:
        result.empty
    }

    // ---- the self-call rule: which demand it judges ----------------------------------------------------------

    def 'selfCallConstraint judges the source path of the target and the scope that declares it'() {
        def driver = driver()
        Scope scope = Mock()
        Scope bindings = Mock()

        when:
        def constraint = driver.selfCallConstraint(scope, TargetPath.of('name'))

        then:
        1 * targetProducer.pinnedSourcePath(scope, TargetPath.of('name')) >> ['node']
        2 * scope.bindingScope() >> bindings
        0 * _

        expect:
        constraint.sourcePath == ['node']
        constraint.scope.is(bindings)
    }

    def 'selfCallConstraint climbs nested element scopes to the target that they belong to'() {
        def driver = driver()
        ChildScope inner = Mock()
        ChildScope middle = Mock()
        Scope method = Mock()

        when:
        def constraint = driver.selfCallConstraint(inner, TargetPath.of('ignored'))

        then:
        1 * inner.bindingScope() >> inner
        1 * inner.parent() >> Optional.of(middle)
        1 * inner.target >> TargetPath.of('')
        1 * middle.bindingScope() >> middle
        1 * middle.parent() >> Optional.of(method)
        1 * middle.target >> TargetPath.of('names')
        2 * method.bindingScope() >> method
        1 * targetProducer.pinnedSourcePath(method, TargetPath.of('names')) >> ['node']
        0 * _

        expect:
        constraint.sourcePath == ['node']
        constraint.scope.is(method)
    }

    // ---- expandValue: FREE dispatch, produce + pinnedSource, land each spec, enqueue follow-ups --------------------

    // ---- pinnedSource: a null-safe mapping stands on the element -------------------------------

    def 'pinnedSource is the element for the #what of a null-safe mapping'() {
        def driver = driver()
        Value value = Mock()
        Value element = Mock()
        ChildScope child = Mock()
        def loc = new TargetLocation(TargetPath.of(path))

        when:
        def result = driver.pinnedSource(value)

        then:
        1 * targetProducer.pinnedSourcePath(child, loc.path) >> ['u', 'a']
        value.scope >> child
        value.loc >> loc
        1 * child.nullSafeSource >> Optional.of(Mock(AddValue))
        1 * child.target >> TargetPath.of(path)
        1 * sourcePathDescender.element(child) >> element
        0 * _

        expect:
        result.is(element)

        where:
        what           | path
        'binding'      | 'name'
        'return value' | ''
    }

    def 'pinnedSource descends the source path of each other target'() {
        def driver = driver()
        Value value = Mock()
        Value landed = Mock()
        Scope scope = Mock()

        when:
        def result = driver.pinnedSource(value)

        then:
        1 * targetProducer.pinnedSourcePath(scope, TargetPath.of('name')) >> ['u', 'a']
        value.scope >> scope
        value.loc >> new TargetLocation(TargetPath.of('name'))
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, ['u', 'a'], Optional.empty()) >> landed
        0 * _

        expect:
        result.is(landed)
    }

    def 'expandValue is a no-op for a non-FREE Value, touching no collaborator'() {
        def driver = driver()
        Value value = Mock()
        Location loc = Mock()
        List<Value> enqueued = []

        when:
        driver.expandValue(value, enqueued.&add)

        then:
        value.loc >> loc
        loc.role() >> Location.Role.LEAF
        0 * _

        expect:
        enqueued.empty
    }

    def 'expandValue lands each produced spec and enqueues the landed operation\'s port sources'() {
        def driver = driver()
        Value value = Mock()
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def spec = OperationSpec.of('new', codegen, 1, [], TypeUse.nonNull(type))
        Value pinned = Mock()
        Value source0 = Mock()
        Value source1 = Mock()
        Operation operation = Mock()
        AddValue outputAddValue = Mock()
        List<Value> enqueued = []

        when:
        driver.expandValue(value, enqueued.&add)

        then:
        value.loc >> loc
        value.scope >> scope
        scope.bindingScope() >> scope
        2 * targetProducer.pinnedSourcePath(scope, loc.path) >> ['person']
        1 * missingSource.refusalFor(value) >> Optional.empty()
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, ['person'], Optional.empty()) >> pinned
        1 * targetProducer.produce(value, pinned) >> [spec]
        1 * value.use >> spec.output
        1 * resolveCtx.isAssignable(spec.output, spec.output) >> true
        1 * portBinder.bind(value, '', spec, pinned) >> Optional.of([])
        1 * targetProducer.constraintsFor(value) >> []
        1 * operationLander.outputOf(value) >> outputAddValue
        1 * operationLander.landOperation(spec, [], outputAddValue) >> operation
        1 * graph.inputsOf(operation) >> Stream.of(source0, source1)
        0 * _

        expect:
        enqueued == [source0, source1]
    }

    def 'expandValue enqueues a scope-owning operation\'s child return-root, alongside its port sources'() {
        def driver = driver()
        Value value = Mock()
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def spec = OperationSpec.of('map', codegen, 1, [], TypeUse.nonNull(type))
        Operation operation = Mock()
        Value childRoot = Mock()
        AddValue outputAddValue = Mock()
        List<Value> enqueued = []

        when:
        driver.expandValue(value, enqueued.&add)

        then:
        value.loc >> loc
        value.scope >> scope
        scope.bindingScope() >> scope
        2 * targetProducer.pinnedSourcePath(scope, loc.path) >> []
        1 * missingSource.refusalFor(value) >> Optional.empty()
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, [], Optional.empty()) >> null
        1 * targetProducer.produce(value, null) >> [spec]
        1 * value.use >> spec.output
        1 * resolveCtx.isAssignable(spec.output, spec.output) >> true
        1 * portBinder.bind(value, '', spec, null) >> Optional.of([])
        1 * targetProducer.constraintsFor(value) >> []
        1 * operationLander.outputOf(value) >> outputAddValue
        1 * operationLander.landOperation(spec, [], outputAddValue) >> operation
        1 * graph.inputsOf(operation) >> Stream.of(childRoot)
        0 * _

        expect:
        enqueued == [childRoot]
    }

    def 'expandValue enqueues nothing for a spec that does not land'() {
        def driver = driver()
        Value value = Mock()
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def spec = OperationSpec.of('copy', codegen, 1, [], TypeUse.nonNull(type))
        List<Value> enqueued = []

        when:
        driver.expandValue(value, enqueued.&add)

        then:
        value.loc >> loc
        value.scope >> scope
        1 * targetProducer.pinnedSourcePath(scope, loc.path) >> []
        1 * missingSource.refusalFor(value) >> Optional.empty()
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, [], Optional.empty()) >> null
        1 * targetProducer.produce(value, null) >> [spec]
        1 * portBinder.bind(value, '', spec, null) >> Optional.empty()
        0 * _

        expect:
        enqueued.empty
    }

    def 'expandValue records a missing source and still asks for producers, because one can need no source'() {
        def driver = driver()
        Value value = Mock()
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        def refusal = new Refusal(Subjects.none(), 'no source')
        List<Value> enqueued = []

        when:
        driver.expandValue(value, enqueued.&add)

        then:
        value.loc >> loc
        1 * value.scope >> scope
        1 * missingSource.refusalFor(value) >> Optional.of(refusal)
        1 * value.addInadmissible(refusal)
        1 * targetProducer.pinnedSourcePath(scope, loc.path) >> []
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, [], Optional.empty()) >> null
        1 * targetProducer.produce(value, null) >> []
        0 * _

        expect:
        enqueued.empty
    }

    // ---- an operation that takes over the binding of its target is the only user of it ---------------------------

    def 'expandValue lands no operation that ignores the source beside a takeover, the takeover is number #position'() {
        def driver = driver()
        Value value = Mock()
        Scope scope = Mock()
        Value source = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def reads = new Port('source', TypeUse.nullable(type))
        def assembly = OperationSpec.of('new', codegen, 1, [Port.subTarget('a', TypeUse.nonNull(type))], TypeUse.nonNull(type))
        def noPort = OperationSpec.of('constant', codegen, 1, [], TypeUse.nonNull(type))
        def method = OperationSpec.of('conv', codegen, 1, [reads], TypeUse.nullable(type))
        def takeover = OperationSpec.mapping('nullSafe', codegen, 1, [reads], TypeUse.nullable(type),
                ChildScopeSpec.withOwnerBinding(TypeUse.nonNull(type), TypeUse.nonNull(type)))
        def specs = [assembly, noPort, method]
        specs.add(position, takeover)
        Operation landedTakeover = Mock()
        Operation landedMethod = Mock()
        AddValue output = Mock()
        List<Value> enqueued = []

        when:
        driver.expandValue(value, enqueued.&add)

        then:
        value.loc >> loc
        value.scope >> scope
        value.use >> TypeUse.nullable(type)
        scope.bindingScope() >> scope
        targetProducer.pinnedSourcePath(scope, loc.path) >> ['u']
        1 * missingSource.refusalFor(value) >> Optional.empty()
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, ['u'], Optional.empty()) >> source
        1 * targetProducer.produce(value, source) >> specs
        2 * targetProducer.constraintsFor(value) >> []
        2 * operationLander.outputOf(value) >> output
        1 * resolveCtx.isAssignable(takeover.output, TypeUse.nullable(type)) >> true
        1 * resolveCtx.isAssignable(method.output, TypeUse.nullable(type)) >> true
        1 * portBinder.bind(value, '', takeover, source) >> Optional.of([])
        1 * operationLander.landOperation(takeover, [], output) >> landedTakeover
        1 * portBinder.bind(value, '', method, source) >> Optional.of([])
        1 * operationLander.landOperation(method, [], output) >> landedMethod
        1 * graph.inputsOf(landedTakeover) >> Stream.empty()
        1 * graph.inputsOf(landedMethod) >> Stream.of(source)
        0 * _

        expect:
        enqueued == [source]

        where:
        position << [0, 3]
    }

    def 'a takeover that finds no source does not keep other operations out'() {
        def driver = driver()
        Value value = Mock()
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def noPort = OperationSpec.of('constant', codegen, 1, [], TypeUse.nonNull(type))
        def takeover = OperationSpec.mapping('nullSafe', codegen, 1, [], TypeUse.nullable(type),
                ChildScopeSpec.withOwnerBinding(TypeUse.nonNull(type), TypeUse.nonNull(type)))
        Operation landed = Mock()
        AddValue output = Mock()
        List<Value> enqueued = []

        when:
        driver.expandValue(value, enqueued.&add)

        then:
        value.loc >> loc
        value.scope >> scope
        value.use >> TypeUse.nullable(type)
        scope.bindingScope() >> scope
        targetProducer.pinnedSourcePath(scope, loc.path) >> []
        1 * missingSource.refusalFor(value) >> Optional.empty()
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, [], Optional.empty()) >> null
        1 * targetProducer.produce(value, null) >> [noPort, takeover]
        1 * portBinder.bind(value, '', takeover, null) >> Optional.empty()
        1 * portBinder.bind(value, '', noPort, null) >> Optional.of([])
        1 * targetProducer.constraintsFor(value) >> []
        1 * operationLander.outputOf(value) >> output
        1 * operationLander.landOperation(noPort, [], output) >> landed
        1 * resolveCtx.isAssignable(noPort.output, TypeUse.nullable(type)) >> true
        1 * graph.inputsOf(landed) >> Stream.empty()
        0 * _

        expect:
        enqueued.empty
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    private ExpandStage.Driver driver() {
        new ExpandStage.Driver(
                graph, targetProducer, missingSource, nullableResult, sourcePathDescender, portBinder, resolveCtx,
                operationLander, null)
    }
}
