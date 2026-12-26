package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.stages.expand.MemberAccess;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.WildcardType;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static java.util.Objects.requireNonNull;
import static javax.lang.model.element.ElementKind.CLASS;
import static javax.lang.model.element.ElementKind.INTERFACE;
import static javax.lang.model.element.Modifier.ABSTRACT;

// Which object a target with declared parts creates, and why it cannot be created.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class CreationCheck {

    private final Shapes shapes;
    private final HiddenMembers hidden;
    private final MemberAccess access;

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
    Optional<String> wildcard(final TypeUse type) {
        return type.getArguments().stream()
                .filter(argument -> argument.getType() instanceof WildcardType)
                .map(argument -> "a type with a wildcard cannot be created. Write a type argument instead")
                .findFirst();
    }

    // Why no strategy knows how the type is built.
    @VisibleForTesting
    String noForm(final TypeUse type, final ResolveCtx ctx) {
        return ctx.asTypeElement(type.getType())
                .flatMap(this::uncreatable)
                .or(() -> hidden.reason(ctx, shown -> shapes.of(type, shown)
                        .filter(form -> form.getShape().getRefusal().isEmpty())
                        .isPresent()))
                .orElse("it has no builder, it is no record, and it has no accessible constructor");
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
