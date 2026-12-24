package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.ProcessorOptions;
import io.github.joke.percolate.processor.internal.graph.ChildScope;
import io.github.joke.percolate.processor.internal.graph.Location;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.Operation;
import io.github.joke.percolate.processor.internal.graph.PortBinding;
import io.github.joke.percolate.processor.internal.graph.Refusal;
import io.github.joke.percolate.processor.internal.graph.Scope;
import io.github.joke.percolate.processor.internal.graph.TargetLocation;
import io.github.joke.percolate.processor.internal.graph.TargetNames;
import io.github.joke.percolate.processor.internal.graph.TargetPath;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.GoalSpec;
import io.github.joke.percolate.processor.model.MapperShape;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.BoundPort;
import io.github.joke.percolate.spi.ChildScopeSpec;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.SourceProjection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static java.util.stream.Collectors.toUnmodifiableList;

// The expansion driver (design D6/D9), a single uniform demand work-list over the bipartite graph: a demanded
// target Value asks "what produces this?", the full strategy set answers with OperationSpecs, and the driver
// lands each as an atomic AddOperation whose ports become new demands. There is no per-supply-mode branch (no
// assembly/bridge split) and the driver builds no Operation itself — every plan Operation, including nullness
// crossings and source accessors, originates from a strategy. Misfires are prevented structurally at emission
// time (assembly gates on the declared-bindings goal spec; conversions on a candidate type match), not by a
// routing branch.
//
// A landed Operation's ports are bound and re-demanded uniformly: a port named after a declared child becomes a
// deeper child-target demand; any other port reuses a source Value of the port's type and
// (assignment- compatible) nullness from the demand's declared supply — its own directive-pinned source, never a
// same-typed sibling — or, when none exists, a fresh intermediate at the output location that is itself re-demanded (a
// multi-hop conversion) and left unreachable if nothing produces it. A directive's source path is materialised
// by forward, target-bound descent when its FREE target is resolved (pinnedSource): the scope-input root LEAF
// is created, then each further segment's accessor (a descend strategy match) is landed against the type of the
// Value landed for the previous segment, advancing to the leaf — over-emitting every matching accessor per
// segment, with no typing pre-walk, no second strategy-invocation site, and no backward parent re-demand.
//
// After the work-list drains the graph is fully over-emitted; satisfaction is not computed here — a vertex is
// reachable iff its extraction cost is finite (ExtractedPlan), so there is no separate SAT pass.
@RequiredArgsConstructor
public final class ExpandStage implements Stage {

    private final List<ExpansionStrategy> strategies;
    private final List<SourceProjection> projections;
    private final Types types;
    private final Elements elements;
    private final NullabilityResolver resolver;
    private final ProcessorOptions options;

    @Override
    public void run(final MapperContext ctx) {
        final var shape = ctx.getShape();
        if (shape == null) {
            return;
        }
        final var graph = new MapperGraph();
        ctx.setGraph(graph);
        final var resolveCtx = new CompileResolveCtx(elements, types, ctx.getCallableMethods(), options.getRaw());
        ctx.setResolveCtx(resolveCtx);
        final var recording = new RecordingNullabilityResolver(resolver, ctx);
        new Driver(strategies, projections, recording, graph, ctx.getGoalSpecs(), resolveCtx).seedAndExpand(shape);
    }

    // One expansion run over a single graph (design D5, decomposed by change decompose-engine-stages into single-
    // method collaborators): an orchestrator composing TargetProducer (what a FREE demand admits),
    // SourcePathDescender (a directive's pinned source), PortBinder/PortSourceResolver (port sourcing),
    // SelfCallGuard, and OperationLander (landing), driven to fixpoint by ExpansionLoop. Package-visible and static
    // so the unit suite drives it directly with constructed strategies and an injected ResolveCtx, asserting on the
    // resulting MapperGraph. Production code reaches it only through .run(MapperContext).
    static final class Driver {

        private final MapperGraph graph;
        private final TargetProducer targetProducer;
        private final MissingSource missingSource;
        private final NullableResult nullableResult;
        private final SourcePathDescender sourcePathDescender;
        private final PortBinder portBinder;
        private final ResolveCtx resolveCtx;
        private final OperationLander operationLander;
        private final ExpansionLoop expansionLoop;

        Driver(
                final List<ExpansionStrategy> strategies,
                final List<SourceProjection> projections,
                final NullabilityResolver resolver,
                final MapperGraph graph,
                final Map<Scope, GoalSpec> goalSpecs,
                final ResolveCtx resolveCtx) {
            this.graph = graph;
            this.resolveCtx = resolveCtx;
            final var applier = new Applier();
            final var deduplicator = new SpecDeduplicator();
            final var implicitSource = new ImplicitSource(goalSpecs);
            this.missingSource = new MissingSource(goalSpecs, implicitSource);
            final var sourceCandidates = new SourceCandidates(graph, applier, resolveCtx, implicitSource);
            final var unifier = new Unifier(resolveCtx);
            final var grounding = new Grounding(
                    new SourceWidener(resolveCtx, projections),
                    new BindingEnumerator(unifier),
                    new SpecInstantiator(resolveCtx));
            final var targetNames = new TargetNames();
            this.nullableResult = new NullableResult(targetNames);
            this.targetProducer = new TargetProducer(
                    strategies,
                    goalSpecs,
                    sourceCandidates,
                    grounding,
                    resolveCtx,
                    resolver,
                    deduplicator,
                    targetNames);
            this.operationLander = new OperationLander(graph, applier);
            final var portSourceResolver = new PortSourceResolver(sourceCandidates, operationLander);
            this.portBinder = new PortBinder(portSourceResolver);
            this.sourcePathDescender = new SourcePathDescender(
                    strategies, resolveCtx, resolver, graph, applier, operationLander, deduplicator);
            final var seeder = new Seeder(graph, applier, resolver, goalSpecs);
            this.expansionLoop = new ExpansionLoop(seeder, this::expandValue);
        }

        // Test-only seam (package-visible): assembles a Driver from already-constructed collaborators, so the unit
        // suite can mock TargetProducer/SourcePathDescender/PortBinder/OperationLander and exercise .land/.expandValue
        // in isolation, per engine-test-quality's orchestrator scenario. resolveCtx backs only the built-in self-call
        // Constraint.
        Driver(
                final MapperGraph graph,
                final TargetProducer targetProducer,
                final MissingSource missingSource,
                final NullableResult nullableResult,
                final SourcePathDescender sourcePathDescender,
                final PortBinder portBinder,
                final ResolveCtx resolveCtx,
                final OperationLander operationLander,
                final ExpansionLoop expansionLoop) {
            this.graph = graph;
            this.targetProducer = targetProducer;
            this.missingSource = missingSource;
            this.nullableResult = nullableResult;
            this.sourcePathDescender = sourcePathDescender;
            this.portBinder = portBinder;
            this.resolveCtx = resolveCtx;
            this.operationLander = operationLander;
            this.expansionLoop = expansionLoop;
        }

        // Self-seeds one return-root demand per abstract method into the empty graph, then drains the work-list.
        @VisibleForTesting
        void seedAndExpand(final MapperShape shape) {
            expansionLoop.seedAndExpand(shape);
        }

        // One step of expansion (the ExpansionLoop.Expander this driver installs): a FREE target demand asks
        // TargetProducer what it admits and SourcePathDescender for its directive-pinned source, then lands each
        // admitted spec, enqueueing every follow-up demand a landed operation's ports and child scope raise. ACCESS
        // (source-path Values produced by forward descent), LEAF (parameter/element roots), and CONSTANT are base
        // cases: nothing to expand. A return value without a declared source is still expanded, because a producer may
        // need no source; the recorded refusal explains the miss if none does.
        @VisibleForTesting
        void expandValue(final Value value, final Consumer<Value> enqueue) {
            if (value.getLoc().role() != Location.Role.FREE) {
                return;
            }
            missingSource.refusalFor(value).ifPresent(value::addInadmissible);
            final var pinnedSource = pinnedSource(value);
            final var specs = targetProducer.produce(value, pinnedSource);
            final var takeovers = landAll(value, specs, this::takesOverBinding, pinnedSource);
            final var others = landAll(
                    value,
                    specs,
                    spec -> !takesOverBinding(spec) && (takeovers.isEmpty() || readsSource(spec)),
                    pinnedSource);
            Stream.concat(takeovers.stream(), others.stream())
                    .forEach(operation -> enqueueFollowUps(operation, enqueue));
        }

        // The operations that land for the specs that selected accepts.
        @VisibleForTesting
        List<Operation> landAll(
                final Value value,
                final List<OperationSpec> specs,
                final Predicate<OperationSpec> selected,
                final @Nullable Value pinnedSource) {
            return specs.stream()
                    .filter(selected)
                    .map(spec -> land(value, spec, pinnedSource))
                    .flatMap(Optional::stream)
                    .collect(toUnmodifiableList());
        }

        // Whether the child scope of spec uses the binding of its target. If such an operation lands, it is the only
        // user of that binding (design D5 of change make-nullness-explicit): an operation that does not read the source
        // would ignore that the source is absent.
        @VisibleForTesting
        boolean takesOverBinding(final OperationSpec spec) {
            return spec.getChildScope().filter(ChildScopeSpec::isOwnerBinding).isPresent();
        }

        @VisibleForTesting
        boolean readsSource(final OperationSpec spec) {
            return spec.getPorts().stream().anyMatch(port -> !port.isSubTarget());
        }

        // The source that value declares. The target of a null-safe mapping stands on the element instead of the source
        // path of its binding.
        @VisibleForTesting
        @Nullable
        Value pinnedSource(final Value value) {
            final var scope = value.getScope();
            final var path = targetProducer.pinnedSourcePath(scope, ((TargetLocation) value.getLoc()).getPath());
            if (!path.isEmpty() && isNullSafeTarget(value)) {
                return sourcePathDescender.element((ChildScope) scope);
            }
            return sourcePathDescender.pinnedSource(scope, path, targetProducer.pinnedDirective(value));
        }

        @VisibleForTesting
        boolean isNullSafeTarget(final Value value) {
            if (!(value.getScope() instanceof ChildScope)) {
                return false;
            }
            final var child = (ChildScope) value.getScope();
            return child.getNullSafeSource().isPresent()
                    && child.getTarget().equals(((TargetLocation) value.getLoc()).getPath());
        }

        // Every demand a landed operation raises: one per port source, plus its result for each element.
        @VisibleForTesting
        void enqueueFollowUps(final Operation operation, final Consumer<Value> enqueue) {
            graph.inputsOf(operation).forEach(enqueue);
        }

        // Turns spec into a landed Operation bound by pinnedSource-ranked sources, or empty when a port can't be
        // sourced (PortBinder) or an admissibility Constraint refuses (design D8 of change decouple-engine-from-
        // strategy-semantics) — a pure function of its inputs, raising no follow-up demand itself (the caller
        // enqueues).
        @VisibleForTesting
        Optional<Operation> land(final Value output, final OperationSpec spec, final @Nullable Value pinnedSource) {
            final var parentPath = ((TargetLocation) output.getLoc()).getPath().toString();
            return portBinder
                    .bind(output, parentPath, spec, pinnedSource)
                    .filter(ports -> admissible(output, spec, ports))
                    .filter(ports -> honoursNullness(output, spec, ports))
                    .map(ports -> operationLander.landOperation(spec, ports, operationLander.outputOf(output)));
        }

        // The self-call rule for the target at path in scope, judged by the source path of its binding. An element
        // scope has no binding, so it draws on the supply of the target that it is an element of.
        @VisibleForTesting
        SelfCallConstraint selfCallConstraint(final Scope scope, final TargetPath path) {
            if (scope.bindingScope() instanceof ChildScope) {
                return selfCallConstraint(scope.parent().orElseThrow(), ((ChildScope) scope).getTarget());
            }
            return new SelfCallConstraint(
                    resolveCtx, scope.bindingScope(), targetProducer.pinnedSourcePath(scope, path));
        }

        // Whether the result of spec fits the demand. If not, the reason is recorded on output.
        @VisibleForTesting
        boolean honoursNullness(final Value output, final OperationSpec spec, final List<PortBinding> ports) {
            final var fits = spec.getOutputNullness().fits(output.getNullness());
            if (!fits) {
                output.addInadmissible(nullableResult.refusalFor(output, spec, ports));
            }
            return fits;
        }

        // Applies every constraint bearing on output's demand — the engine's own self-call rule plus whatever a reader
        // attached — as a conjunction, recording each refusal on output's inadmissible list (design D2). There is
        // exactly one admissibility mechanism: this method, not a second bespoke guard. The self-call is only a
        // fallback reason: the declared method is one of many routes, and the author did not ask for it.
        @VisibleForTesting
        boolean admissible(final Value output, final OperationSpec spec, final List<PortBinding> ports) {
            final var boundPorts = ports.stream()
                    .map(binding -> new BoundPort(binding.getPort(), binding.getSource()))
                    .collect(toUnmodifiableList());
            final var selfCall =
                    selfCallConstraint(output.getScope(), ((TargetLocation) output.getLoc()).getPath())
                            .check(spec, boundPorts)
                            .stream()
                            .map(refusal -> new Refusal(refusal.getSubject(), refusal.getMessage(), true));
            final var declared = targetProducer.constraintsFor(output).stream()
                    .map(constraint -> constraint.check(spec, boundPorts))
                    .flatMap(Optional::stream)
                    .map(refusal -> new Refusal(refusal.getSubject(), refusal.getMessage()));
            final var refusals = Stream.concat(selfCall, declared).collect(toUnmodifiableList());
            refusals.forEach(output::addInadmissible);
            return refusals.isEmpty();
        }
    }
}
