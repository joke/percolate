package io.github.joke.percolate.processor.nullability;

import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.Math.min;
import static java.util.stream.IntStream.range;

// The nullness part of the one relation that decides if a value fits a demand (design D4 of change element-nullness).
// The caller knows that the types fit:
//
//   outermost                               only nullable for non-null does not fit
//   type argument and component of an array the nullness must be equal, at each depth
//   wildcard                                ? extends X accepts what fits X, ? super X is the reverse, ? accepts all
//
// A raw type has no type arguments, so there is nothing to compare.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class NullnessRelation {

    private final Types types;
    private final Supertypes supertypes;

    public boolean fits(final TypeUse value, final TypeUse demanded) {
        return value.getNullness().fits(demanded.getNullness()) && partsFit(value, demanded);
    }

    @VisibleForTesting
    boolean partsFit(final TypeUse value, final TypeUse demanded) {
        return demanded.getArguments().isEmpty()
                || asDemanded(value, demanded)
                        .filter(described -> !allPartsFit(described, demanded))
                        .isEmpty();
    }

    // The value as the type that is demanded, so that its parts are the same ones.
    @VisibleForTesting
    Optional<TypeUse> asDemanded(final TypeUse value, final TypeUse demanded) {
        return demanded.getType() instanceof ArrayType
                ? Optional.of(value)
                : supertypes.asSuper(value, (TypeElement) types.asElement(demanded.getType()));
    }

    @VisibleForTesting
    boolean allPartsFit(final TypeUse value, final TypeUse demanded) {
        return range(0, min(value.getArguments().size(), demanded.getArguments().size()))
                .allMatch(index -> partFits(value.argument(index), demanded.argument(index)));
    }

    @VisibleForTesting
    boolean partFits(final TypeUse part, final TypeUse demanded) {
        if (demanded.getType() instanceof WildcardType) {
            return boundFits(part, demanded);
        }
        return part.getNullness() == demanded.getNullness() && partsFit(part, demanded);
    }

    @VisibleForTesting
    boolean boundFits(final TypeUse part, final TypeUse wildcard) {
        final var inner = part.getType() instanceof WildcardType ? boundOf(part) : Optional.of(part);
        return inner.flatMap(value -> boundOf(wildcard)
                        .filter(bound -> !(isLowerBound(wildcard) ? fits(bound, value) : fits(value, bound))))
                .isEmpty();
    }

    @VisibleForTesting
    Optional<TypeUse> boundOf(final TypeUse wildcard) {
        return wildcard.getArguments().stream().findFirst();
    }

    @VisibleForTesting
    boolean isLowerBound(final TypeUse wildcard) {
        return ((WildcardType) wildcard.getType()).getSuperBound() != null;
    }
}
