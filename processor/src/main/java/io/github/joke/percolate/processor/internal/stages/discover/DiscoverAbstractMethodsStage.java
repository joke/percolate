package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.MapperShape;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.util.stream.Collectors.toUnmodifiableList;
import static javax.lang.model.type.TypeKind.VOID;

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
        if (!typeElement.getTypeParameters().isEmpty()) {
            ctx.report(
                    error(none(), "a mapper cannot have type parameters. Declare a mapper with the types that you need")
                            .asPermanent());
            return new MapperShape(typeElement, List.of());
        }
        final var methods = signatures.groups(filter.abstractMethods(reader.readMethods(typeElement))).stream()
                .map(declarations -> declarationOf(ctx, declarations))
                .filter(method -> isSupported(ctx, method))
                .collect(toUnmodifiableList());
        return new MapperShape(typeElement, methods);
    }

    // Whether percolate can implement a method of this shape. If it cannot, the reason is reported.
    @VisibleForTesting
    boolean isSupported(final MapperContext ctx, final ResolvedMethod method) {
        final var reason = unsupported(method);
        reason.ifPresent(text -> ctx.report(error(
                        Subjects.of(method.getMethod(), null, null),
                        "'" + method.getMethod().getSimpleName() + "': " + text)
                .asPermanent()));
        return reason.isEmpty();
    }

    @VisibleForTesting
    Optional<String> unsupported(final ResolvedMethod method) {
        if (!method.getMethod().getTypeParameters().isEmpty()) {
            return Optional.of(
                    "a mapper method cannot have type parameters. Declare a method with the types that you" + " need");
        }
        return method.getReturnType().getKind() == VOID
                ? Optional.of("a mapper method cannot return void. Declare a method that returns the result")
                : Optional.empty();
    }

    // The one declaration that the mapper implements. A method that two supertypes declare needs one declaration that
    // satisfies both, and the declarations must say the same to percolate.
    @VisibleForTesting
    ResolvedMethod declarationOf(final MapperContext ctx, final List<ResolvedMethod> declarations) {
        if (!signatures.haveEqualDirectives(ctx, declarations)) {
            return conflicting(ctx, declarations, "with different mapping declarations");
        }
        if (!signatures.haveEqualMarks(declarations)) {
            return conflicting(ctx, declarations, "with different marks for modifiability, such as @Unmodifiable");
        }
        return signatures
                .satisfyingAll(declarations)
                .orElseGet(() -> conflicting(
                        ctx,
                        declarations,
                        "with different nullness or checked exceptions, and neither declaration satisfies both"));
    }

    @VisibleForTesting
    ResolvedMethod conflicting(
            final MapperContext ctx, final List<ResolvedMethod> declarations, final String difference) {
        final var method = declarations.get(0).getMethod();
        ctx.report(error(
                        none(),
                        "'" + method + "' is declared by two supertypes " + difference
                                + ". Declare the method in the mapper")
                .asPermanent());
        return declarations.get(0);
    }
}
