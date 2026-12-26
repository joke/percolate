package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.internal.stages.generate.component.ComponentModel;
import jakarta.inject.Inject;
import java.io.IOException;
import java.util.Optional;
import javax.annotation.processing.FilerException;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Subjects.none;

@SuppressWarnings("PMD.AvoidCatchingGenericException")
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class GenerateStage implements Stage {

    private final ComponentModelResolver componentModelResolver;
    private final BuildMethodBodies buildMethodBodies;
    private final AssembleMapperType assembleMapperType;
    private final UsedTypeCreationCheck usedTypeCreationCheck;

    @Override
    public void run(final MapperContext ctx) {
        // Skip a mapper that already has an error — whether scarred by an earlier stage, or unrealised
        // (recorded transient by RealisationDiagnosticsStage, deferred for a later round, or genuinely
        // un-realisable) — its graph is incomplete, so there is nothing to emit.
        if (ctx.hasErrors()) {
            return;
        }

        try {
            final var model = usableModel(ctx);
            if (model.isEmpty()) {
                return;
            }
            final var methodBodies = buildMethodBodies.build(ctx);
            // A method without a body: a strategy failed while it rendered.
            if (ctx.hasErrors()) {
                return;
            }
            assemble(ctx, methodBodies, model.get());
        } catch (final Throwable t) {
            ctx.report(
                    error(none(), "code generation failed: " + t.getMessage()).asPermanent());
        }
    }

    @VisibleForTesting
    void assemble(final MapperContext ctx, final MethodBodies methodBodies, final ComponentModel model)
            throws IOException {
        try {
            assembleMapperType.assemble(ctx, methodBodies, model);
        } catch (final FilerException e) {
            // Two types have one name: the name of a nested mapper contains '_', which a name can have itself.
            ctx.report(error(
                            none(),
                            "cannot create the class of this mapper: " + e.getMessage()
                                    + ". The class of a nested mapper Outer.Inner is Outer_InnerImpl. Rename the mapper"
                                    + " or the other type")
                    .asPermanent());
        }
    }

    // The selected component model, when it also has all it needs for this mapper.
    @VisibleForTesting
    Optional<ComponentModel> usableModel(final MapperContext ctx) {
        return componentModelResolver
                .resolve(ctx)
                .filter(model -> !model.createsUsedTypes() || usedTypeCreationCheck.check(ctx));
    }
}
