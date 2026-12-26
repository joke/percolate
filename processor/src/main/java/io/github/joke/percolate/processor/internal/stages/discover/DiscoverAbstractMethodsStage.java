package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.MapperShape;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static java.util.stream.Collectors.toUnmodifiableList;

// Reduces a mapper TypeElement to a MapperShape of its abstract, non-Object methods — the methods the mapper
// must implement. The genuinely compiler-backed member enumeration lives in the thin AbstractMethodReader; the
// pure keep/drop decision lives in AbstractMethodFilter. This stage is thin glue between them.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class DiscoverAbstractMethodsStage implements Stage {

    private final AbstractMethodReader reader;
    private final AbstractMethodFilter filter;
    private final SharedSignatures signatures;

    @Override
    public void run(final MapperContext ctx) {
        ctx.setShape(apply(ctx));
    }

    @VisibleForTesting
    MapperShape apply(final MapperContext ctx) {
        final var typeElement = ctx.getMapperType();
        final var methods = signatures.groups(filter.abstractMethods(reader.readMethods(typeElement))).stream()
                .map(declarations -> declarationOf(ctx, declarations))
                .collect(toUnmodifiableList());
        return new MapperShape(typeElement, methods);
    }

    // The one declaration that the mapper implements. A method that two supertypes declare needs one declaration that
    // satisfies both.
    @VisibleForTesting
    ResolvedMethod declarationOf(final MapperContext ctx, final List<ResolvedMethod> declarations) {
        return signatures.satisfyingAll(declarations).orElseGet(() -> {
            final var method = declarations.get(0).getMethod();
            ctx.report(error(
                            Subjects.none(),
                            "'" + method + "' is declared by two supertypes with different nullness, and neither"
                                    + " declaration satisfies both. Declare the method in the mapper")
                    .asPermanent());
            return declarations.get(0);
        });
    }
}
