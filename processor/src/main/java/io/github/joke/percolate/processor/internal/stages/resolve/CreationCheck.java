package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.stages.expand.MemberAccess;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.construction.Construction;
import io.github.joke.percolate.spi.container.ContainerView;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.joining;
import static javax.lang.model.element.ElementKind.CLASS;
import static javax.lang.model.element.ElementKind.INTERFACE;
import static javax.lang.model.element.Modifier.ABSTRACT;
import static javax.lang.model.type.TypeKind.WILDCARD;

// Which object a target with declared parts creates, and why it cannot be created.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class CreationCheck {

    private final Shapes shapes;
    private final HiddenMembers hidden;
    private final MemberAccess access;
    private final List<Construction> constructions;

    // An Optional or a Mono around the object is not the object: its parts are those of the value.
    @VisibleForTesting
    TypeUse peeled(final TypeUse type, final ResolveCtx ctx) {
        return ctx.containerOf(type.withNullness(NON_NULL))
                .filter(ContainerView::isPresence)
                .map(view -> peeled(view.element(), ctx))
                .orElse(type);
    }

    // No object has a wildcard as its type argument.
    @VisibleForTesting
    Optional<String> wildcard(final TypeUse type, final ResolveCtx ctx) {
        return type.getArguments().stream()
                .filter(argument -> ctx.kind(argument) == WILDCARD)
                .map(argument -> "a type with a wildcard cannot be created. Write a type argument instead")
                .findFirst();
    }

    // Why no form of construction applies to the type.
    @VisibleForTesting
    String noForm(final TypeUse type, final ResolveCtx ctx) {
        return ctx.asTypeElement(type)
                .flatMap(this::uncreatable)
                .or(() -> hidden.reason(ctx, shown -> shapes.of(type, shown)
                        .filter(form -> form.getShape().getRefusal().isEmpty())
                        .isPresent()))
                .orElseGet(() -> unavailable(type, ctx));
    }

    // What each form says about the type, each text one time.
    @VisibleForTesting
    String unavailable(final TypeUse type, final ResolveCtx ctx) {
        final var reasons = constructions.stream()
                .flatMap(construction -> construction.unavailable(type, ctx).stream())
                .distinct()
                .collect(joining("; "));
        return reasons.isEmpty() ? "no form of construction applies to it" : reasons;
    }

    // Why no constructor of the class can be called, if it is the class itself that prevents it.
    @VisibleForTesting
    Optional<String> uncreatable(final TypeElement element) {
        return abstraction(element).or(() -> inner(element));
    }

    @VisibleForTesting
    Optional<String> abstraction(final TypeElement element) {
        if (element.getKind() == INTERFACE) {
            return Optional.of("it is an interface without a builder");
        }
        return Optional.of("it is an abstract class without a builder")
                .filter(reason ->
                        element.getKind() == CLASS && element.getModifiers().contains(ABSTRACT));
    }

    @VisibleForTesting
    Optional<String> inner(final TypeElement element) {
        return access.isInner(element)
                ? Optional.of("it is an inner class, so it needs an instance of "
                        + requireNonNull(element.getEnclosingElement()).getSimpleName())
                : Optional.empty();
    }
}
