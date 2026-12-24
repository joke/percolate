package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.ExtractedPlan;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.MethodScope;
import io.github.joke.percolate.processor.internal.graph.Operation;
import io.github.joke.percolate.processor.internal.graph.TargetPath;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.Port;
import jakarta.inject.Inject;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Collections.newSetFromMap;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toUnmodifiableSet;

// The consumption-tracked directive-option rail's diagnostic half (design D3/D7 of change decouple-engine-from-
// strategy-semantics): after expansion, for every explicitly bound target path (one a reader called bind at),
// computes declared − consumed where consumed is the union of Operation.getConsumed() stamped over the winning
// plan reachable from that path's target Value. Every leftover input is reported as a permanent compile error
// at its own DirectiveInput.getSubject() — the input was declared but had no effect on the generated code. A
// strategy that read no input stamps nothing, so an input consumed by a non-winning candidate still diagnoses
// (design decision: reflects what the generated code actually does, not what was merely attempted). An input-
// only path with no bind (e.g. a @MapEnum table, attached only at the empty root) is deliberately out of scope:
// when the sole strategy for that demand is refused outright (design D6's bound), nothing ever consumes
// anything and this rail would otherwise report a spurious "no effect" ahead of — and, per
// RealisationDiagnosticsStage's once-erred guard, in place of — the strategy's own, more specific refusal
// message. A method without a plan is skipped: its missing plan is the error, and no option can have an effect without
// one.
// This is a read-only pass over the plan that code generation renders; it mutates neither the graph nor the plan, and
// names no annotation.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ValidateOptionConsumptionStage implements Stage {

    @Override
    public void run(final MapperContext ctx) {
        final var methodDirectives = ctx.getMethodDirectives();
        final var plan = ctx.getPlan();
        if (methodDirectives == null || plan == null) {
            return;
        }
        methodDirectives.forEach(directives -> checkMethod(directives, plan.getGraph(), plan, ctx));
    }

    @VisibleForTesting
    void checkMethod(
            final MethodDirectives directives,
            final MapperGraph graph,
            final ExtractedPlan plan,
            final MapperContext ctx) {
        final var scope = new MethodScope(directives.getMethod());
        if (!plan.reachable(graph.returnRootIn(scope))) {
            return;
        }
        // An input of an argument is also an input of its target, whose plan contains the argument.
        final var boundPaths = directives.getBinds().stream()
                .map(bind -> new TargetPath(bind.getTargetPath()))
                .filter(not(TargetPath::isArgument))
                .map(TargetPath::toString)
                .collect(toUnmodifiableSet());
        directives.getInputsByTarget().entrySet().stream()
                .filter(entry -> boundPaths.contains(entry.getKey()))
                .forEach(entry -> checkPath(entry.getKey(), entry.getValue(), scope, graph, plan, ctx));
    }

    @VisibleForTesting
    void checkPath(
            final String path,
            final List<DirectiveInput> declared,
            final MethodScope scope,
            final MapperGraph graph,
            final ExtractedPlan plan,
            final MapperContext ctx) {
        if (declared.isEmpty()) {
            return;
        }
        final var consumed = targetValue(graph, plan, scope, path)
                .map(target -> consumedInputs(graph, plan, target))
                .orElseGet(Set::of);
        declared.stream()
                .filter(input -> !consumed.contains(input))
                .forEach(input -> ctx.report(Diagnostic.error(
                                input.getSubject(),
                                "'" + input.getKey() + "' has no effect on "
                                        + (path.isEmpty() ? "the return value" : "'" + path + "'")
                                        + ": no production in the winning plan consumed it")
                        .asPermanent()));
    }

    // The consumed-input union over every Operation the winning plan reaches from target.
    @VisibleForTesting
    Set<DirectiveInput> consumedInputs(final MapperGraph graph, final ExtractedPlan plan, final Value target) {
        final var ops = new HashSet<Operation>();
        collectWinningOps(graph, plan, target, ops, newSeenSet());
        final var inputs = new HashSet<DirectiveInput>();
        ops.forEach(op -> inputs.addAll(op.getConsumed()));
        return inputs;
    }

    @VisibleForTesting
    void collectWinningOps(
            final MapperGraph graph,
            final ExtractedPlan plan,
            final Value value,
            final Set<Operation> ops,
            final Set<Value> seen) {
        if (!seen.add(value)) {
            return;
        }
        plan.chosenProducer(value).ifPresent(producer -> descendInto(graph, plan, producer, ops, seen));
    }

    // Records producer and recurses into everything it consumes: each port source, and its child scope's root.
    @VisibleForTesting
    void descendInto(
            final MapperGraph graph,
            final ExtractedPlan plan,
            final Operation producer,
            final Set<Operation> ops,
            final Set<Value> seen) {
        ops.add(producer);
        graph.inputsOf(producer).forEach(input -> collectWinningOps(graph, plan, input, ops, seen));
    }

    @VisibleForTesting
    @SuppressWarnings("IdentityHashMapUsage")
    Set<Value> newSeenSet() {
        return newSetFromMap(new IdentityHashMap<>());
    }

    // The Value that the plan produces for the target at path, walked from the method's return value. Empty if the plan
    // assembles no such target, so that no operation of a rejected route counts.
    @VisibleForTesting
    Optional<Value> targetValue(
            final MapperGraph graph, final ExtractedPlan plan, final MethodScope scope, final String path) {
        var target = Optional.of(graph.returnRootIn(scope));
        for (final var name : splitPath(path)) {
            target = target.flatMap(parent -> memberOf(graph, plan, parent, name));
        }
        return target;
    }

    // The member of target that the plan uses under name. The assembly makes target itself, or a value that the plan
    // converts to it, for example the value of an Optional.
    @VisibleForTesting
    Optional<Value> memberOf(final MapperGraph graph, final ExtractedPlan plan, final Value target, final String name) {
        return plan.chosenProducer(target)
                .flatMap(producer -> subTargetOf(graph, producer, name).or(() -> graph.inputsOf(producer)
                        .filter(input -> isSameTarget(target, input))
                        .flatMap(input -> memberOf(graph, plan, input, name).stream())
                        .findFirst()));
    }

    @VisibleForTesting
    Optional<Value> subTargetOf(final MapperGraph graph, final Operation assembly, final String name) {
        return assembly.getPorts().stream()
                .filter(Port::isSubTarget)
                .map(Port::getName)
                .filter(name::equals)
                .findFirst()
                .flatMap(port -> graph.portSource(assembly, port));
    }

    // Whether input is an intermediate value of the same declared target, also inside a child with its binding.
    @VisibleForTesting
    boolean isSameTarget(final Value target, final Value input) {
        return input.getLoc().isSamePlace(target.getLoc())
                && input.getScope().bindingScope().equals(target.getScope().bindingScope());
    }

    @VisibleForTesting
    List<String> splitPath(final String path) {
        if (path.isEmpty()) {
            return List.of();
        }
        return List.of(path.split("\\.", -1));
    }
}
