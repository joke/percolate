package io.github.joke.percolate.spi;

import io.github.joke.percolate.spi.container.Container;
import io.github.joke.percolate.spi.container.ContainerView;
import io.github.joke.percolate.spi.container.Presence;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.type.TypeQuestions;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;

import static io.github.joke.percolate.spi.container.Container.ARRAY;

/** The questions about the extensions on the processor path. */
public interface ExtensionQuestions extends TypeQuestions {

    /** Each {@link Sequence} and {@link Presence} on the processor path. */
    List<Container> containers();

    /**
     * The form that describes the text of {@code type}, or empty. If more than one form is for the type, percolate
     * refuses the mapping itself and names them, and this method does not return.
     */
    Optional<TextForm> textForm(TypeUse type);

    /** {@code use} as the container that it is itself, or empty. */
    default Optional<ContainerView> containerOf(final TypeUse use) {
        if (use.getArguments().isEmpty()) {
            return Optional.empty();
        }
        return containers().stream()
                .filter(container -> isContainer(use, container))
                .findFirst()
                .map(container -> new ContainerView(container, use));
    }

    /** {@code use} as the container that it is or extends: a class that implements {@code List<A>} is one. */
    default Optional<ContainerView> viewOf(final TypeUse use) {
        return containerOf(use).or(() -> containers().stream()
                // No declaration has the type name of arrays, so an array container gives no supertype.
                .flatMap(container -> asSuper(use, container.typeName())
                        .filter(supertype -> !supertype.getArguments().isEmpty())
                        .map(supertype -> new ContainerView(container, supertype))
                        .stream())
                .findFirst());
    }

    /** Whether {@code type} is {@code container} itself. */
    default boolean isContainer(final TypeUse type, final Container container) {
        final var name = container.typeName();
        return ARRAY.equals(name) ? isArray(type) : isType(type, name);
    }
}
