package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.model.NamedMethod;
import io.github.joke.percolate.processor.model.Signatures;
import jakarta.inject.Inject;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Objects.requireNonNull;

// The name of a method that the author declared with using, resolved before the search as each other name.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class NamedMethodCheck {

    private final Suggestions suggestions;

    // What is wrong with the name, or empty if a method with the name can be called.
    @VisibleForTesting
    Optional<NameError> check(final NamedMethod method, final MapperContext ctx) {
        final var name = method.getName();
        return requireNonNull(ctx.getCallableMethods()).named(name).findAny().isPresent()
                ? Optional.empty()
                : Optional.of(
                        new NameError(method.getSubject(), unusable(name, ctx).orElseGet(() -> unknown(name, ctx))));
    }

    // A method with the name that the generated class cannot call says why.
    @VisibleForTesting
    Optional<String> unusable(final String name, final MapperContext ctx) {
        return ctx.getUnusableMethods().stream()
                .filter(method -> method.getMethod().getSimpleName().contentEquals(name))
                .findFirst()
                .map(method -> "using = \"" + name + "\" names '" + Signatures.of(method) + "', which "
                        + Signatures.whyUnusable(method) + ", so percolate cannot call it");
    }

    @VisibleForTesting
    String unknown(final String name, final MapperContext ctx) {
        return "using = \"" + name + "\": no method with the name '" + name
                + "' exists in the mapper or in a used type." + suggestions.proposal("", name, ctx.getMethodNames());
    }
}
