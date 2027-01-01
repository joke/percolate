package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.spi.construction.Property;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.String.join;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;

// The mappings of equal names that supply nothing, and the over paths that do.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class IdleMappings {

    private final ObjectSelection selection;

    // One error at most for each mapping without an effect.
    @VisibleForTesting
    List<NameError> idle(
            final TargetCheck.Scope scope,
            final EqualNames.Request request,
            final List<EqualNames.Mapping> mappings,
            final List<EqualNames.Offer> offers) {
        return mappings.stream()
                .flatMap(mapping -> without(scope, request, mapping, offers).stream())
                .collect(toUnmodifiableList());
    }

    // Only the source is named if it supplies nothing.
    @VisibleForTesting
    Optional<NameError> without(
            final TargetCheck.Scope scope,
            final EqualNames.Request request,
            final EqualNames.Mapping mapping,
            final List<EqualNames.Offer> offers) {
        final var source = mapping.getSource();
        if (!supplies(offers, source)) {
            return Optional.of(new NameError(source.getSubject(), noEffect(scope, request, source)));
        }
        return mapping.getOver()
                .filter(over -> !supplies(offers, over))
                .map(over -> new NameError(over.getSubject(), noOverEffect(scope, request, mapping, offers)));
    }

    @VisibleForTesting
    boolean supplies(final List<EqualNames.Offer> offers, final EqualNames.Source object) {
        return offers.stream().anyMatch(offer -> offer.getSources().contains(object));
    }

    @VisibleForTesting
    String noEffect(final TargetCheck.Scope scope, final EqualNames.Request request, final EqualNames.Source source) {
        final var from = join(".", source.getPath());
        final var prefix = "@MapAll from '" + from + "' has no effect: ";
        if (request.getOpen().isEmpty()) {
            return prefix + request.getType() + " has no property without a declaration";
        }
        return prefix
                + request.getOpen().stream()
                        .flatMap(property -> selection.cannotRead(scope, source, property.getName()).stream())
                        .findFirst()
                        .map(text -> "it " + text)
                        .orElseGet(() -> "'" + from + "' has no property with the name of an open property of "
                                + request.getType());
    }

    @VisibleForTesting
    String noOverEffect(
            final TargetCheck.Scope scope,
            final EqualNames.Request request,
            final EqualNames.Mapping mapping,
            final List<EqualNames.Offer> offers) {
        return "the over '" + join(".", mapping.getOver().orElseThrow().getPath()) + "' of @MapAll from '"
                + join(".", mapping.getSource().getPath()) + "' has no effect: "
                + overReason(scope, request, mapping, offers);
    }

    // Either others supply all that the object has, or it has nothing for the open properties.
    @VisibleForTesting
    String overReason(
            final TargetCheck.Scope scope,
            final EqualNames.Request request,
            final EqualNames.Mapping mapping,
            final List<EqualNames.Offer> offers) {
        final var over = mapping.getOver().orElseThrow();
        final var path = join(".", over.getPath());
        final var open = request.getOpen();
        if (open.stream().anyMatch(property -> selection.has(scope.getCtx(), over, property.getName()))) {
            return "'" + join(".", mapping.getSource().getPath()) + "' or a different declaration supplies all that '"
                    + path + "' has for " + request.getType();
        }
        final var settled =
                offers.stream().map(offer -> offer.getProperty().getName()).collect(toUnmodifiableSet());
        return open.stream()
                .map(Property::getName)
                .filter(name -> !settled.contains(name))
                .flatMap(name -> selection.cannotRead(scope, over, name).stream())
                .findFirst()
                .map(text -> "it " + text)
                .orElseGet(() ->
                        "'" + path + "' has no property with the name of an open property of " + request.getType());
    }
}
