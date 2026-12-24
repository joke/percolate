package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.processor.test.HarnessScope
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.ThisReceiver
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.type.TypeMirror

/**
 * Unit-tested mock-only: {@code ExtractedPlan} never inspects type structure (a {@link TypeMirror} is an opaque
 * identity carried through the graph), so a plain {@code Mock} stands in with no structural fake needed.
 */
@Tag('unit')
class ExtractedPlanSpec extends Specification {

    TypeMirror STRING = FakeType.declared('java.lang.String')

    final MapperGraph graph = new MapperGraph()
    // Each operation of these features is a different one, so each gets a label of its own.
    int operations = 0
    final Scope scope = new HarnessScope('m()')
    // Extraction roots at the graph's seeded return roots, so the harness root must be marked like the driver does.
    final Value root = graph.valueFor(scope, new TargetLocation(TargetPath.of('')), STRING, Nullability.NON_NULL)
            .tap { graph.markReturnRoot(it) }

    def 'an OR resolves to the cheapest producer'() {
        final var param = source('p', STRING)
        final var cheap = produce(root, 1, [param])
        produce(root, 5, [param])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.chosenProducer(root).get().is(cheap)
    }

    def 'an UNSAT producer never participates, regardless of weight'() {
        final var param = source('p', STRING)
        final var starved = graph.valueFor(scope, new TargetLocation(TargetPath.of('missing')), STRING, Nullability.NON_NULL)
        final var satExpensive = produce(root, 9, [param])
        produce(root, 1, [starved]) // cheaper but UNSAT (its port has no producer)

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.chosenProducer(root).get().is(satExpensive)
    }

    def 'Operation cost sums over all ports (not the minimum over one)'() {
        // a two-port producer whose ports each cost 3 (sum 6), versus a one-port producer costing 5
        final var pa = source('a', STRING)
        final var pb = source('b', STRING)
        final var ia = intermediate('ia', STRING, 3, [pa])
        final var ib = intermediate('ib', STRING, 3, [pb])
        produce(root, 0, [ia, ib]) // weight 0 + 3 + 3 = 6 (min-over-ports would be 3)
        final var ic = intermediate('ic', STRING, 1, [pa])
        final var single = produce(root, 4, [ic]) // weight 4 + 1 = 5

        when:
        final var plan = extract()

        // the single-port producer (5) wins over the two-port one (6) — proving the sum
        then:
        0 * _

        expect:
        plan.chosenProducer(root).get().is(single)
    }

    def 'producers with the same lowest cost are an ambiguity, and a more expensive one is no part of it'() {
        final var param = source('p', STRING)
        final var first = produce(root, 1, [param])
        final var second = produce(root, 1, [param])
        produce(root, 2, [param])

        when:
        final var ambiguities = extract().ambiguities()

        then:
        0 * _

        expect:
        ambiguities*.value == [root]
        ambiguities*.producers*.toSet() == [[first, second] as Set]
    }

    def 'equal costs outside the plan are no ambiguity'() {
        final var param = source('p', STRING)
        final var unused = intermediate('unused', STRING, 1, [param])
        produce(unused, 1, [param])
        produce(root, 5, [unused])
        produce(root, 1, [param])

        when:
        final var ambiguities = extract().ambiguities()

        then:
        0 * _

        expect:
        ambiguities.empty
    }

    def 'an ambiguity in a child scope is reported, and a shared value only one time'() {
        final var param = source('p', STRING)
        final var shared = intermediate('shared', STRING, 1, [param])
        produce(shared, 1, [param])
        final var mapping = scopeOwner(target('mapped'), 2, shared)
        final var childRoot = graph.elementResultOf(mapping).get()
        final var element = graph.valueFor(
                graph.elementResultOf(mapping).get().scope, new ElementLocation(), STRING, Nullability.NON_NULL)
        2.times { produce(childRoot, 5, [element]) }
        produce(root, 0, [shared, target('mapped'), shared])

        when:
        final var ambiguities = extract().ambiguities()

        then:
        0 * _

        expect:
        ambiguities*.value.toSet() == [shared, childRoot] as Set
        ambiguities.size() == 2
    }

    def 'a producer that needs the value itself is no alternative'() {
        final var a = target('a')
        final var b = target('b')
        final var c = target('c')
        produce(a, 0, [source('p', STRING)])
        produce(a, 0, [c])
        produce(b, 0, [a])
        produce(c, 0, [b])
        produce(root, 0, [a])

        when:
        final var ambiguities = extract().ambiguities()

        then:
        0 * _

        expect:
        ambiguities.empty
    }

    def 'a call on the mapper itself wins over an equal call on a used type, and the first used type over the second'() {
        final var param = source('p', STRING)
        final var calls = receivers.collect { landCall(root, it, param) }

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.ambiguities().empty
        plan.chosenProducer(root).get().is(calls[winner])

        where:
        receivers                                                      | winner
        [new FieldReceiver('first', 1), ThisReceiver.INSTANCE]         | 1
        [new FieldReceiver('second', 2), new FieldReceiver('first', 1)] | 1
    }

    def 'a shorter route through a used type wins over a longer own route'() {
        final var param = source('p', STRING)
        final var used = landCall(root, new FieldReceiver('second', 2), param)
        final var step = intermediate('step', STRING, 1, [param])
        landCall(root, ThisReceiver.INSTANCE, step)

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.chosenProducer(root).get().is(used)
    }

    def 'the losing producer subgraph remains in the underlying graph, unselected'() {
        final var param = source('p', STRING)
        produce(root, 1, [param])
        final var loser = produce(root, 5, [param])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        graph.producersOf(root).toList().size() == 2
        !plan.chosenProducer(root).get().is(loser)
    }

    def 'a total producer is preferred over a cheaper partial one (totality dominates cost)'() {
        final var param = source('p', STRING)
        producePartial(root, 1, [param]) // cheaper, but may throw on a valid input
        final var total = produce(root, 9, [param]) // pricier, but never throws

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.chosenProducer(root).get().is(total)
    }

    def 'a partial producer is chosen only as the sole producer'() {
        final var param = source('p', STRING)
        final var only = producePartial(root, 1, [param])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.chosenProducer(root).get().is(only)
    }

    def 'totality dominance counts partials transitively through ports, before cost'() {
        // two total heads for root: one fed through a partial intermediate (cheap), one all-total (pricier)
        final var pa = source('a', STRING)
        final var pb = source('b', STRING)
        final var viaPartial = intermediatePartial('ip', STRING, 0, [pa])
        final var viaTotal = intermediate('it', STRING, 8, [pb])
        produce(root, 0, [viaPartial]) // total head, but one partial in its subtree
        final var allTotal = produce(root, 0, [viaTotal]) // zero partials, but costs more

        when:
        final var plan = extract()

        // the all-total plan wins despite the higher cost
        then:
        0 * _

        expect:
        plan.chosenProducer(root).get().is(allTotal)
    }

    def 'reachability is derived from cost: a value reachable from a supply root is reachable, an orphan is not'() {
        final var param = source('p', STRING)
        produce(root, 1, [param])
        final var orphan = graph.valueFor(scope, new TargetLocation(TargetPath.of('orphan')), STRING, Nullability.NON_NULL)

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.reachable(param)
        plan.reachable(root)
        !plan.reachable(orphan)
    }

    def 'a producerless multi-segment ACCESS source value is unreachable, not a vacuous base case'() {
        // a single-segment param (LEAF) and an orphan multi-segment source value (ACCESS) with no accessor producer
        final var param = source('p', STRING)
        final var orphanAccess = graph.valueFor(
                scope, new SourceLocation(new AccessPath(['p', 'addr'])), STRING, Nullability.NON_NULL)

        when:
        final var plan = extract()

        // the LEAF param is a base case (reachable); the producerless ACCESS demand is unreachable
        then:
        0 * _

        expect:
        plan.reachable(param)
        !plan.reachable(orphanAccess)
    }

    def 'a zero-weight cycle is unreachable (well-foundedness: no value is reachable through its own cycle)'() {
        // a and b each produced only from the other, with weight 0 and no supply root feeding the cycle
        final var a = graph.valueFor(scope, new TargetLocation(TargetPath.of('a')), STRING, Nullability.NON_NULL)
        final var b = graph.valueFor(scope, new TargetLocation(TargetPath.of('b')), STRING, Nullability.NON_NULL)
        operation(a, 0, false, [b])
        operation(b, 0, false, [a])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        !plan.reachable(a)
        !plan.reachable(b)
    }

    def 'values that can produce each other cost the same in each reading order'() {
        final var leaf = source('p', STRING)
        final var a = target('a')
        final var b = target('b')
        final var fromLeaf = produce(a, 10, [leaf])
        produce(a, 1, [b])
        produce(b, 1, [a])
        produce(root, 0, [[a, b], [b, a]][order])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.cost(a) == Cost.finite(0, 10.0, 0)
        plan.cost(b) == Cost.finite(0, 11.0, 0)
        plan.cost(root) == Cost.finite(0, 21.0, 0)
        plan.chosenProducer(a).get().is(fromLeaf)

        where:
        order << [0, 1]
    }

    def 'a cycle without a weight never becomes a part of the plan'() {
        final var a = target('a')
        final var b = target('b')
        produce(a, 0, [b])
        final var fromA = produce(b, 0, [a])
        final var fromLeaf = produce(a, 0, [source('p', STRING)])
        produce(root, 0, [b])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.chosenProducer(b).get().is(fromA)
        plan.chosenProducer(a).get().is(fromLeaf)
    }

    def 'an operation that uses one value two times pays for it two times'() {
        final var a = intermediate('a', STRING, 3, [source('p', STRING)])
        produce(root, 1, [a, a])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.cost(root) == Cost.finite(0, 7.0, 0)
    }

    def 'the cost and the plan of an operation contain the result of its element edge'() {
        final var param = source('p', STRING)
        final var mapping = scopeOwner(root, 2, param)
        final var element = graph.valueFor(
                graph.elementResultOf(mapping).get().scope, new ElementLocation(), STRING, Nullability.NON_NULL)
        final var perElement = produce(graph.elementResultOf(mapping).get(), 5, [element])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.cost(root) == Cost.finite(0, 7.0, 0)
        plan.chosenProducer(graph.elementResultOf(mapping).get()).get().is(perElement)
    }

    def 'an operation without an input is reachable'() {
        final var constant = produce(root, 1, [])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.chosenProducer(root).get().is(constant)
        plan.reachable(constant)
    }

    def 'the plan contains each value that it produces and the chosen operation, but no leaf and nothing rejected'() {
        final var param = source('p', STRING)
        final var chosen = produce(root, 1, [param])
        final var rejected = produce(root, 2, [param])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.contains(root)
        plan.contains(chosen)
        !plan.contains(param)
        !plan.contains(rejected)
    }

    def 'a producer outside the plan is not chosen'() {
        final var param = source('p', STRING)
        produce(root, 1, [param])
        final var unused = intermediate('unused', STRING, 1, [param])

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.reachable(unused)
        plan.chosenProducer(unused).empty
    }

    def 'a result in a shared element scope is in the plan only if a chosen operation needs it'() {
        final var param = source('p', STRING)
        final var map = scopeOwner(root, 1, param)
        final var flatMap = scopeOwner(root, 2, param, FakeType.declared('Stream'))
        final var needed = graph.elementResultOf(map).get()
        final var notNeeded = graph.elementResultOf(flatMap).get()
        final var element = graph.valueFor(needed.scope, new ElementLocation(), STRING, Nullability.NON_NULL)
        [needed, notNeeded].each { produce(it, 1, [element]) }

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        notNeeded.scope.is(needed.scope)
        plan.chosenProducer(root).get().is(map)
        plan.contains(needed)
        plan.reachable(notNeeded)
        !plan.contains(notNeeded)
    }

    def 'an operation with an element edge is unreachable if the result for each element has no producer'() {
        // a scope-owning producer of root whose outer port is reachable but whose child return-root is never produced
        final var param = source('p', STRING)
        scopeOwner(root, 0, param)

        when:
        final var plan = extract()

        then:
        0 * _

        expect:
        plan.reachable(param)
        !plan.reachable(root)
    }

    // ---- helpers --------------------------------------------------------------------------------

    private ExtractedPlan extract() {
        ExtractedPlan.extract(graph)
    }

    private Value source(final String slot, final TypeMirror type) {
        graph.valueFor(scope, new SourceLocation(AccessPath.of(slot)), type, Nullability.NON_NULL)
    }

    private Value target(final String slot) {
        graph.valueFor(scope, new TargetLocation(TargetPath.of(slot)), STRING, Nullability.NON_NULL)
    }

    private Operation scopeOwner(
            final Value out, final int weight, final Value source, final TypeMirror elementOut = STRING) {
        graph.apply(new AddOperation('map', Stub(Codegen), weight, false,
                [new PortBinding(new Port('p0', source.type, source.nullness), av(source))],
                av(out),
                Optional.of(new ChildScopeDecl(STRING, Nullability.NON_NULL, elementOut, Nullability.NON_NULL, false)),
                [] as Set, [], Optional.empty()))
    }

    private Operation landCall(final Value out, final Receiver receiver, final Value source) {
        final var target = new MethodCandidate(new ResolvedMethod(Stub(ExecutableElement), STRING, [STRING], []), receiver)
        graph.apply(new AddOperation('call', Stub(Codegen), 1, false,
                [new PortBinding(new Port('p0', STRING, Nullability.NON_NULL), av(source))],
                av(out), Optional.empty(), [] as Set, [], Optional.of(target)))
    }

    private AddValue av(final Value value) {
        new AddValue(value.scope, value.loc, value.type, value.nullness)
    }

    /** A total producer of {@code out} with {@code weight}, fed by the given existing port-source Values. */
    private Operation produce(final Value out, final int weight, final List<Value> portSources) {
        operation(out, weight, false, portSources)
    }

    /** A partial producer (may throw on a structurally-valid input) — the totality rule deprioritises it. */
    private Operation producePartial(final Value out, final int weight, final List<Value> portSources) {
        operation(out, weight, true, portSources)
    }

    private Operation operation(final Value out, final int weight, final boolean partial, final List<Value> portSources) {
        final var ports = (0..<portSources.size()).collect { i ->
            new PortBinding(new Port('p' + i, portSources[i].type, portSources[i].nullness), av(portSources[i]))
        }
        graph.apply(new AddOperation('op' + operations++, Stub(Codegen), weight, partial, ports, av(out), Optional.empty(), [] as Set, [], Optional.empty()))
    }

    /** Mints an intermediate target Value of {@code type} produced with {@code weight} from {@code portSources}. */
    private Value intermediate(final String slot, final TypeMirror type, final int weight, final List<Value> portSources) {
        final var value = graph.valueFor(scope, new TargetLocation(TargetPath.of(slot)), type, Nullability.NON_NULL)
        produce(value, weight, portSources)
        value
    }

    /** Like {@link #intermediate} but produced by a partial operation. */
    private Value intermediatePartial(final String slot, final TypeMirror type, final int weight, final List<Value> portSources) {
        final var value = graph.valueFor(scope, new TargetLocation(TargetPath.of(slot)), type, Nullability.NON_NULL)
        producePartial(value, weight, portSources)
        value
    }
}
