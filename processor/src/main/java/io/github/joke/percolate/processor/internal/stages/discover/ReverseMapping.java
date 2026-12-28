package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.ReverseDeclaration;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.Subject;
import jakarta.inject.Inject;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;

// Gives a method that is a reverse the declarations that it takes from its first method. Each error of this stands at
// the declaration of the reverse.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class ReverseMapping {

    private final FirstMethodSelection selection;
    private final ReverseDerivation derivation;

    // The own declarations of a method that is no reverse, else with the derived ones.
    @VisibleForTesting
    MethodDirectives apply(final ReadMethod method, final List<ReadMethod> all, final MapperContext ctx) {
        final var declarations = method.getReverses();
        if (declarations.isEmpty()) {
            return method.getDirectives();
        }
        final var second = declarations.stream().skip(1).findFirst();
        if (second.isPresent()) {
            report(
                    ctx,
                    method,
                    second.orElseThrow().getSubject(),
                    "the method is declared as a reverse two times. Remove one of the declarations");
            return method.getDirectives();
        }
        return derived(method, declarations.get(0), all, ctx);
    }

    @VisibleForTesting
    MethodDirectives derived(
            final ReadMethod method,
            final ReverseDeclaration declaration,
            final List<ReadMethod> all,
            final MapperContext ctx) {
        final var selected = selection.select(method, declaration, all, ctx);
        selected.getError().ifPresent(text -> report(ctx, method, declaration.getSubject(), text));
        return selected.getFirst()
                .map(first -> derive(method, first, declaration.getSubject(), ctx))
                .orElseGet(method::getDirectives);
    }

    @VisibleForTesting
    MethodDirectives derive(
            final ReadMethod method, final ReadMethod first, final Subject subject, final MapperContext ctx) {
        final var derived = derivation.derive(first.getDirectives(), method.getDirectives(), subject);
        derived.getErrors().forEach(text -> report(ctx, method, subject, text));
        return derivation.merged(method.getDirectives(), derived);
    }

    @VisibleForTesting
    void report(final MapperContext ctx, final ReadMethod method, final Subject subject, final String text) {
        final var reverse = method.getDirectives().getMethod();
        ctx.report(reverse.getMethod(), error(subject, Signatures.of(reverse) + ": " + text));
    }
}
