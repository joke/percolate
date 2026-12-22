package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.processor.test.HarnessScope
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Port
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * Unit-tested mock-only: {@code ExtractedPlan} never inspects type structure (a {@link TypeMirror} is an opaque
 * identity carried through the graph), so a plain {@code Mock} stands in with no structural fake needed.
 */
@Tag('unit')
class ExtractedPlanSpec extends Specification {

    TypeMirror STRING = FakeType.declared('java.lang.String')

    final MapperGraph graph = new MapperGraph()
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

    def 'equal-cost producers select deterministically and stably'() {
        final var param = source('p', STRING)
        produce(root, 1, [param])
        produce(root, 1, [param])

        when:
        final var first = extract().chosenProducer(root).get()
        final var second = ExtractedPlan.extract(graph).chosenProducer(root).get()

        then:
        0 * _

        expect:
        first.is(second)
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

    def 'a scope-owning operation is unreachable when its child return-root has no producer'() {
        // a scope-owning producer of root whose outer port is reachable but whose child return-root is never produced
        final var param = source('p', STRING)
        graph.apply(new AddOperation('map', Stub(Codegen), 0, false,
                [new PortBinding(new Port('p0', param.type.get(), param.nullness.get()), av(param))],
                av(root),
                Optional.of(new ChildScopeDecl(STRING, Nullability.NON_NULL, STRING, Nullability.NON_NULL)), [] as Set, [], Optional.empty()))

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

    private AddValue av(final Value value) {
        new AddValue(value.scope, value.loc, value.type.get(), value.nullness.get())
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
            new PortBinding(new Port('p' + i, portSources[i].type.get(), portSources[i].nullness.get()), av(portSources[i]))
        }
        graph.apply(new AddOperation('op', Stub(Codegen), weight, partial, ports, av(out), Optional.empty(), [] as Set, [], Optional.empty()))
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
