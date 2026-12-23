package io.github.joke.percolate.processor.internal.stages.expand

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
import io.github.joke.percolate.spi.Nullability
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
        def spec = OperationSpec.of('new', codegen, 1, [], type, Nullability.NON_NULL)
        def ports = []
        AddValue outputAddValue = Mock()
        Operation landed = Mock()

        when:
        def result = driver.land(output, spec, null)

        then:
        output.loc >> loc
        1 * output.nullness() >> Nullability.NON_NULL
        output.scope >> scope
        scope.bindingScope() >> scope
        1 * portBinder.bind(output, 'addr', spec, null) >> Optional.of(ports)
        1 * targetProducer.pinnedSourcePath(output) >> []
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
        def spec = OperationSpec.of('conv', Mock(Codegen), 1, [], Mock(TypeMirror), Nullability.NULLABLE)
        def refusal = new Refusal(Subjects.none(), 'can be null')

        when:
        def result = driver.land(output, spec, null)

        then:
        1 * output.loc >> new TargetLocation(TargetPath.of('addr'))
        output.scope >> scope
        scope.bindingScope() >> scope
        1 * portBinder.bind(output, 'addr', spec, null) >> Optional.of([])
        1 * targetProducer.pinnedSourcePath(output) >> []
        1 * targetProducer.constraintsFor(output) >> []
        1 * output.nullness() >> Nullability.NON_NULL
        1 * nullableResult.refusalFor(output, spec, []) >> refusal
        1 * output.addInadmissible(refusal)
        0 * _

        expect:
        result.empty
    }

    def 'a #result result honours a #demanded demand'() {
        def driver = driver()
        Value output = Mock()
        def spec = OperationSpec.of('conv', Mock(Codegen), 1, [], Mock(TypeMirror), result)

        when:
        def actual = driver.honoursNullness(output, spec, [])

        then:
        1 * output.nullness() >> demanded
        0 * _

        expect:
        actual

        where:
        result               | demanded
        Nullability.NULLABLE | Nullability.NULLABLE
        Nullability.NULLABLE | Nullability.UNKNOWN
        Nullability.NON_NULL | Nullability.NON_NULL
        Nullability.UNKNOWN  | Nullability.NON_NULL
    }

    def 'land declines when PortBinder cannot bind every port, never consulting admissibility'() {
        def driver = driver()
        Value output = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def spec = OperationSpec.of('copy', codegen, 1, [], type, Nullability.NON_NULL)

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
        def spec = OperationSpec.of('map', codegen, 1, [], type, Nullability.NON_NULL)
        def refusal = new Offer.Refusal(Subjects.none(), 'no')
        Constraint refuses = { OperationSpec candidate, List<BoundPort> boundPorts -> Optional.of(refusal) }

        when:
        def result = driver.land(output, spec, null)

        then:
        output.loc >> loc
        output.scope >> scope
        scope.bindingScope() >> scope
        1 * portBinder.bind(output, '', spec, null) >> Optional.of([])
        1 * targetProducer.pinnedSourcePath(output) >> []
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
        def spec = OperationSpec.of('map', codegen, 1, [], type, Nullability.NON_NULL)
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
        1 * targetProducer.pinnedSourcePath(output) >> []
        1 * targetProducer.constraintsFor(output) >> [refusesFirst, refusesSecond]
        1 * output.addInadmissible(new Refusal(first.subject, first.message))
        1 * output.addInadmissible(new Refusal(second.subject, second.message))
        0 * _

        expect:
        result.empty
    }

    // ---- the self-call rule: which demand it judges ----------------------------------------------------------

    def 'selfCallConstraint judges the source path of the demand and the scope that declares it'() {
        def driver = driver()
        Value demand = Mock()
        Scope scope = Mock()
        Scope bindings = Mock()

        when:
        def constraint = driver.selfCallConstraint(demand)

        then:
        1 * targetProducer.pinnedSourcePath(demand) >> ['node']
        1 * demand.scope >> scope
        1 * scope.bindingScope() >> bindings
        0 * _

        expect:
        constraint.sourcePath == ['node']
        constraint.scope.is(bindings)
    }

    def 'rootDemand is the output itself in a method scope'() {
        def driver = driver()
        Value output = Mock()
        Scope scope = Mock()

        when:
        def root = driver.rootDemand(output)

        then:
        1 * output.scope >> scope
        1 * scope.bindingScope() >> scope
        0 * _

        expect:
        root.is(output)
    }

    def 'rootDemand is the output itself in a child that has the binding of a method scope'() {
        def driver = driver()
        Value output = Mock()
        ChildScope scope = Mock()
        Scope methodScope = Mock()

        when:
        def root = driver.rootDemand(output)

        then:
        1 * output.scope >> scope
        1 * scope.bindingScope() >> methodScope
        0 * _

        expect:
        root.is(output)
    }

    def 'rootDemand climbs nested element scopes to the demand that owns them'() {
        def driver = driver()
        Value inner = Mock()
        Value middle = Mock()
        Value outer = Mock()
        ChildScope innerScope = Mock()
        ChildScope middleScope = Mock()
        Scope methodScope = Mock()
        Operation innerOwner = Mock()
        Operation middleOwner = Mock()

        when:
        def root = driver.rootDemand(inner)

        then:
        inner.scope >> innerScope
        middle.scope >> middleScope
        outer.scope >> methodScope
        1 * innerScope.bindingScope() >> innerScope
        1 * middleScope.bindingScope() >> middleScope
        1 * methodScope.bindingScope() >> methodScope
        1 * innerScope.owner >> innerOwner
        1 * graph.outputOf(innerOwner) >> Optional.of(middle)
        1 * middleScope.owner >> middleOwner
        1 * graph.outputOf(middleOwner) >> Optional.of(outer)
        0 * _

        expect:
        root.is(outer)
    }

    // ---- expandValue: FREE dispatch, produce + pinnedSource, land each spec, enqueue follow-ups --------------------

    // ---- pinnedSource: a child with the binding of its owner stands on the element -------------------------------

    def 'pinnedSource is the element for the #what source of the owner target in a child with its binding'() {
        def driver = driver()
        Value value = Mock()
        Value returnRoot = Mock()
        Value element = Mock()
        ChildScope child = Mock()
        def loc = new TargetLocation(TargetPath.of(path))

        when:
        def result = driver.pinnedSource(value)

        then:
        1 * targetProducer.pinnedSourcePath(value) >> ['u', 'a']
        value.scope >> child
        value.loc >> loc
        1 * child.ownerSource >> Optional.of(Mock(AddValue))
        1 * child.returnRoot >> returnRoot
        1 * returnRoot.loc >> loc
        1 * sourcePathDescender.element(child) >> element
        0 * _

        expect:
        result.is(element)

        where:
        what           | path
        'binding'      | 'name'
        'return value' | ''
    }

    def 'pinnedSource descends the source path outside the owner target'() {
        def driver = driver()
        Value value = Mock()
        Value landed = Mock()
        Scope scope = Mock()

        when:
        def result = driver.pinnedSource(value)

        then:
        1 * targetProducer.pinnedSourcePath(value) >> ['u', 'a']
        value.scope >> scope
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
        def spec = OperationSpec.of('new', codegen, 1, [], type, Nullability.NON_NULL)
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
        2 * targetProducer.pinnedSourcePath(value) >> ['person']
        1 * missingSource.refusalFor(value) >> Optional.empty()
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, ['person'], Optional.empty()) >> pinned
        1 * targetProducer.produce(value, pinned) >> [spec]
        1 * value.nullness() >> Nullability.NON_NULL
        1 * portBinder.bind(value, '', spec, pinned) >> Optional.of([])
        1 * targetProducer.constraintsFor(value) >> []
        1 * operationLander.outputOf(value) >> outputAddValue
        1 * operationLander.landOperation(spec, [], outputAddValue) >> operation
        1 * graph.portSourcesOf(operation) >> Stream.of(source0, source1)
        1 * operation.childScope >> Optional.empty()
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
        def spec = OperationSpec.of('map', codegen, 1, [], type, Nullability.NON_NULL)
        Operation operation = Mock()
        ChildScope childScope = Mock()
        Value childRoot = Mock()
        AddValue outputAddValue = Mock()
        List<Value> enqueued = []

        when:
        driver.expandValue(value, enqueued.&add)

        then:
        value.loc >> loc
        value.scope >> scope
        scope.bindingScope() >> scope
        2 * targetProducer.pinnedSourcePath(value) >> []
        1 * missingSource.refusalFor(value) >> Optional.empty()
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, [], Optional.empty()) >> null
        1 * targetProducer.produce(value, null) >> [spec]
        1 * value.nullness() >> Nullability.NON_NULL
        1 * portBinder.bind(value, '', spec, null) >> Optional.of([])
        1 * targetProducer.constraintsFor(value) >> []
        1 * operationLander.outputOf(value) >> outputAddValue
        1 * operationLander.landOperation(spec, [], outputAddValue) >> operation
        1 * graph.portSourcesOf(operation) >> Stream.empty()
        1 * operation.childScope >> Optional.of(childScope)
        1 * childScope.returnRoot >> childRoot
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
        def spec = OperationSpec.of('copy', codegen, 1, [], type, Nullability.NON_NULL)
        List<Value> enqueued = []

        when:
        driver.expandValue(value, enqueued.&add)

        then:
        value.loc >> loc
        value.scope >> scope
        1 * targetProducer.pinnedSourcePath(value) >> []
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
        1 * value.loc >> loc
        1 * value.scope >> scope
        1 * missingSource.refusalFor(value) >> Optional.of(refusal)
        1 * value.addInadmissible(refusal)
        1 * targetProducer.pinnedSourcePath(value) >> []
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
        def reads = new Port('source', type, Nullability.NULLABLE)
        def assembly = OperationSpec.of('new', codegen, 1, [Port.subTarget('a', type, Nullability.NON_NULL)], type,
                Nullability.NON_NULL)
        def noPort = OperationSpec.of('constant', codegen, 1, [], type, Nullability.NON_NULL)
        def method = OperationSpec.of('conv', codegen, 1, [reads], type, Nullability.NULLABLE)
        def takeover = OperationSpec.mapping('nullSafe', codegen, 1, [reads], type, Nullability.NULLABLE,
                ChildScopeSpec.withOwnerBinding(type, type))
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
        value.nullness() >> Nullability.NULLABLE
        scope.bindingScope() >> scope
        targetProducer.pinnedSourcePath(value) >> ['u']
        1 * missingSource.refusalFor(value) >> Optional.empty()
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, ['u'], Optional.empty()) >> source
        1 * targetProducer.produce(value, source) >> specs
        2 * targetProducer.constraintsFor(value) >> []
        2 * operationLander.outputOf(value) >> output
        1 * portBinder.bind(value, '', takeover, source) >> Optional.of([])
        1 * operationLander.landOperation(takeover, [], output) >> landedTakeover
        1 * portBinder.bind(value, '', method, source) >> Optional.of([])
        1 * operationLander.landOperation(method, [], output) >> landedMethod
        1 * graph.portSourcesOf(landedTakeover) >> Stream.empty()
        1 * landedTakeover.childScope >> Optional.empty()
        1 * graph.portSourcesOf(landedMethod) >> Stream.of(source)
        1 * landedMethod.childScope >> Optional.empty()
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
        def noPort = OperationSpec.of('constant', codegen, 1, [], type, Nullability.NON_NULL)
        def takeover = OperationSpec.mapping('nullSafe', codegen, 1, [], type, Nullability.NULLABLE,
                ChildScopeSpec.withOwnerBinding(type, type))
        Operation landed = Mock()
        AddValue output = Mock()
        List<Value> enqueued = []

        when:
        driver.expandValue(value, enqueued.&add)

        then:
        value.loc >> loc
        value.scope >> scope
        value.nullness() >> Nullability.NULLABLE
        scope.bindingScope() >> scope
        targetProducer.pinnedSourcePath(value) >> []
        1 * missingSource.refusalFor(value) >> Optional.empty()
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.pinnedSource(scope, [], Optional.empty()) >> null
        1 * targetProducer.produce(value, null) >> [noPort, takeover]
        1 * portBinder.bind(value, '', takeover, null) >> Optional.empty()
        1 * portBinder.bind(value, '', noPort, null) >> Optional.of([])
        1 * targetProducer.constraintsFor(value) >> []
        1 * operationLander.outputOf(value) >> output
        1 * operationLander.landOperation(noPort, [], output) >> landed
        1 * graph.portSourcesOf(landed) >> Stream.empty()
        1 * landed.childScope >> Optional.empty()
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
