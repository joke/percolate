package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.AddValue;
import io.github.joke.percolate.processor.internal.graph.Refusal;
import io.github.joke.percolate.processor.internal.graph.TargetLocation;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.ThisReceiver;
import io.github.joke.percolate.spi.TypeUse;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.processor.internal.graph.Location.child;
import static io.github.joke.percolate.spi.Port.OnMiss.MINT;
import static io.github.joke.percolate.spi.Port.OnMiss.REQUIRE;
import static io.github.joke.percolate.spi.Port.Selector.BY_NAME;

// Resolves one Port's feeding AddValue by its declared axes (design D5 of change decouple-engine-from-strategy-
// semantics, decomposed out of ExpandStage.Driver by decompose-engine-stages): a sub-target port mints a deeper
// child-target demand; otherwise the port is sourced by its Port.Selector (BY_TYPE matches the declared
// supply of the demand; BY_NAME resolves the scope's named input) and a miss is handled by its Port.OnMiss
// rule — DECLINE returns null, MINT mints a step at the place of the output, and REQUIRE records a
// refusal on output and returns null. The engine stays diagnostics-free for a DECLINE/MINT miss; a REQUIRE miss
// is the one case the engine itself reports, in port vocabulary, because an unsourceable required port is the
// engine failing its own declared contract.
@RequiredArgsConstructor
final class PortSourceResolver {

    private final SourceCandidates sourceCandidates;
    private final OperationLander operationLander;

    // The feeding AddValue for port on output, or null when the port finds no source. spec is the one the
    // port belongs to, which positions any REQUIRE-miss refusal.
    @VisibleForTesting
    @Nullable
    AddValue sourceForPort(
            final Value output,
            final String parentPath,
            final Port port,
            final @Nullable Value pinnedSource,
            final OperationSpec spec) {
        if (port.isSubTarget()) {
            return new AddValue(output.getScope(), child(parentPath, port.getName()), port.getUse());
        }
        final var bound = boundSource(output, port, pinnedSource);
        return bound != null ? operationLander.reuse(bound) : onMiss(output, port, spec);
    }

    @VisibleForTesting
    @Nullable
    Value boundSource(final Value output, final Port port, final @Nullable Value pinnedSource) {
        return port.getSelector() == BY_NAME
                ? sourceCandidates.byNameSource(output.getScope(), port)
                : sourceCandidates.matchingSource(output, port, pinnedSource);
    }

    @VisibleForTesting
    @Nullable
    AddValue onMiss(final Value output, final Port port, final OperationSpec spec) {
        if (port.getOnMiss() == MINT) {
            final var step = ((TargetLocation) output.getLoc()).asStep();
            return new AddValue(output.getScope(), step, port.getUse());
        }
        recordRequireRefusal(output, port, spec);
        return null;
    }

    @VisibleForTesting
    void recordRequireRefusal(final Value output, final Port port, final OperationSpec spec) {
        if (port.getOnMiss() == REQUIRE) {
            output.addInadmissible(
                    new Refusal(refusalSubject(spec), requireMissMessage(output, port) + callSuffix(spec)));
        }
    }

    // The call target when the mapper itself declares it. A method of a used type can come from a library without
    // source, so its refusal is positioned at the mapper type (Subjects.none()).
    @VisibleForTesting
    Subject refusalSubject(final OperationSpec spec) {
        return spec.getCallTarget()
                .filter(callTarget -> callTarget.getReceiver() instanceof ThisReceiver)
                .map(callTarget -> Subjects.of(callTarget.getMethod().getMethod(), null, null))
                .orElseGet(Subjects::none);
    }

    // Names the call when the position cannot: a call on another receiver is reported at the mapper type.
    @VisibleForTesting
    String callSuffix(final OperationSpec spec) {
        return spec.getCallTarget()
                .filter(callTarget -> !(callTarget.getReceiver() instanceof ThisReceiver))
                .map(callTarget -> " (required by " + spec.getLabel() + ")")
                .orElse("");
    }

    @VisibleForTesting
    String absence(final TypeUse declared, final TypeUse demanded) {
        return declared.getNullness().fits(demanded.getNullness()) ? "" : ", because the value can be null";
    }

    // Names the port, the binding name, and — for a resolvable-but-mismatched name — both types.
    @VisibleForTesting
    String requireMissMessage(final Value output, final Port port) {
        return sourceCandidates
                .byNameDeclaredType(output.getScope(), port)
                .map(declared -> "port '" + port.getName() + "' names scope input '" + port.getBindingName()
                        + "' of type " + declared.text() + ", not assignable to declared type "
                        + port.getUse().text() + absence(declared, port.getUse()))
                .orElseGet(() -> "port '" + port.getName() + "' names scope input '" + port.getBindingName()
                        + "', which no enclosing scope publishes");
    }
}
