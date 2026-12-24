package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.PortBinding;
import io.github.joke.percolate.processor.internal.graph.Refusal;
import io.github.joke.percolate.processor.internal.graph.TargetNames;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Location.Role.FREE;
import static io.github.joke.percolate.spi.Port.Selector.BY_NAME;
import static io.github.joke.percolate.spi.Subjects.none;

// The refusal of an operation whose result can be null, for a demand that does not accept null (design D9 of change
// make-nullness-explicit). It states only why this operation is not used, because a different reason can also exist. It
// does not name the type of the demand: that type can belong to an intermediate value that the author did not write.
//
// If no port reads the source itself, a conversion of the source can also be missing. The refusal is then only a
// fallback.
//
// A result whose type argument has a different nullness is refused in the same way (design D4 of change
// element-nullness).
@RequiredArgsConstructor
final class NullableResult {

    private final TargetNames targetNames;

    @VisibleForTesting
    Refusal refusalFor(final Value demand, final OperationSpec spec, final List<PortBinding> ports) {
        return new Refusal(none(), "'" + spec.getLabel() + reason(demand, spec.getOutput()), !readsSource(ports));
    }

    @VisibleForTesting
    String reason(final Value demand, final TypeUse result) {
        return result.getNullness().fits(demand.getUse().getNullness())
                ? differentType(demand, result)
                : nullableResult(demand);
    }

    @VisibleForTesting
    String differentType(final Value demand, final TypeUse result) {
        return "' cannot produce " + targetNames.describe(demand) + ", because its result has the type " + result.text()
                + " and " + demand.getUse().text() + " is necessary. Declare the same nullness, or add a method that"
                + " converts it";
    }

    @VisibleForTesting
    String nullableResult(final Value demand) {
        return targetNames
                .declaredTarget(demand)
                .map(target -> "' cannot produce " + target
                        + ", because its result can be null and the target is not @Nullable. Make the target @Nullable,"
                        + (targetNames.isElement(demand) ? "" : " declare a defaultValue in @Map,")
                        + " or use a method whose result is not @Nullable")
                .orElseGet(() -> "' is not used for " + targetNames.describe(demand)
                        + ", because its result can be null and the next conversion does not accept null. Use a method"
                        + " whose result is not @Nullable");
    }

    @VisibleForTesting
    boolean readsSource(final List<PortBinding> ports) {
        return ports.stream()
                .filter(binding -> binding.getPort().getSelector() != BY_NAME)
                .anyMatch(binding -> binding.getSource().getLocation().role() != FREE);
    }
}
