package io.github.joke.percolate.spi.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.List;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;

import static io.github.joke.percolate.spi.Port.byTypeOrDecline;
import static io.github.joke.percolate.spi.Weights.NOOP;
import static io.github.joke.percolate.spi.builtins.container.ContainerCopies.copyCode;

// Same-type identity assignment as a zero-cost unary OperationSpec (design D1), target-driven: for any demand
// it offers an identity that produces the target from a same-typed, same-nullness source — the value flows
// through unchanged. Its single port is reuse-only (byTypeOrDecline): the driver binds an in-scope source
// of the demanded type/nullness, or the operation does not apply — it never mints one. (You do not manufacture
// a value just to copy it to itself; a same-type produced value already feeds the target directly.) It reads no
// candidate.
//
// It makes no offer for a container that percolate copies: the source itself never becomes such a target (design D5 of
// change element-nullness).
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class DirectAssign implements ExpansionStrategy {

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var to = demand.target();
        if (copyCode(to.getType(), ctx).isPresent()) {
            return Stream.empty();
        }
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L", inputs.single());
        final var port = byTypeOrDecline("value", to);
        return Stream.of(Offer.of(OperationSpec.of("assign", codegen, NOOP, List.of(port), to)));
    }
}
