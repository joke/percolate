package io.github.joke.percolate.builtins.temporal;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.CompilerOption.checked;

// The zone of a conversion between an instant and a wall-clock reading, for each strategy that needs one. The
// precedence
// is fixed (design D4 of change add-temporal-type-mapping): a present @Map(zone = …) wins, frozen as ZoneId.of("…");
// else
// a present -Apercolate.time.zone=… processor option, also frozen; else the generated code reads ZoneId.systemDefault()
// at the consumer's runtime. The processor never reads its own build-JVM zone.
@NoArgsConstructor
final class MappingZone {

    private static final ClassName ZONE_ID = ClassName.get("java.time", "ZoneId");
    private static final String ZONE_KEY = "zone";

    // The processor-option key, read through the generic ResolveCtx.option(…) seam. Declared here, in the feature that
    // owns the option's meaning, rather than in a core class.
    private static final String TIME_ZONE_OPTION = "percolate.time.zone";

    private final TemporalValues values = new TemporalValues();

    // The option of the zone, for each strategy that reads it.
    @VisibleForTesting
    CompilerOption option() {
        return checked(TIME_ZONE_OPTION, "a zone such as Europe/Berlin or +01:00", values::isZone);
    }

    // The declared zone of the binding. A strategy that uses the zone must stamp this input as consumed.
    @VisibleForTesting
    Optional<DirectiveInput> declared(final Goal goal) {
        return goal.option(ZONE_KEY);
    }

    @VisibleForTesting
    CodeBlock expression(final Optional<DirectiveInput> declared, final ResolveCtx ctx) {
        return declared.flatMap(DirectiveInput::getValue)
                .or(() -> ctx.option(TIME_ZONE_OPTION))
                .map(zone -> CodeBlock.of("$T.of($S)", ZONE_ID, zone))
                .orElseGet(() -> CodeBlock.of("$T.systemDefault()", ZONE_ID));
    }
}
