package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.construction.Property;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Which object supplies a name: the source of a mapping of equal names, else the object at its over path. Only the
// names decide. This is the one place of the rule.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ObjectSelection {

    private final SourceReads reads;
    private final SourcePathCheck sourcePaths;

    // By the question that a declared source path asks.
    @VisibleForTesting
    boolean has(final ResolveCtx ctx, final EqualNames.Source object, final String name) {
        return object.getTypes().stream()
                .anyMatch(type -> reads.reads(type, name, ctx).findAny().isPresent());
    }

    // The object of the mapping that supplies the property, or empty if neither has it.
    @VisibleForTesting
    Optional<EqualNames.Source> supplier(final ResolveCtx ctx, final EqualNames.Mapping mapping, final String name) {
        return concat(Stream.of(mapping.getSource()), mapping.getOver().stream())
                .filter(object -> !mapping.excludes(name) && has(ctx, object, name))
                .findFirst();
    }

    // The property with the object of each mapping that supplies it.
    @VisibleForTesting
    EqualNames.Offer offer(final ResolveCtx ctx, final Property property, final List<EqualNames.Mapping> mappings) {
        return new EqualNames.Offer(
                property,
                mappings.stream()
                        .flatMap(mapping -> supplier(ctx, mapping, property.getName()).stream())
                        .collect(toUnmodifiableList()));
    }

    // The words of the error of a declared source path for a member that the generated class cannot use.
    @VisibleForTesting
    Optional<String> cannotRead(final TargetCheck.Scope scope, final EqualNames.Source object, final String name) {
        return object.getTypes().stream()
                .flatMap(type -> sourcePaths.hiddenReason(type, name, scope.getCtx()).stream())
                .findFirst()
                .map(reason -> "cannot read '" + scope.dotted(object.getPath(), name) + "': " + reason);
    }

    // The over of a mapping does not replace a member of its source that cannot be read, because the value of the
    // source would then be lost without a message. Gives the mappings with such an error. A rejected declaration can
    // be the one for the property, so nothing is said then.
    @VisibleForTesting
    List<EqualNames.Mapping> refuseBlocked(
            final TargetCheck.Scope scope,
            final List<EqualNames.Mapping> mappings,
            final List<EqualNames.Offer> offers) {
        return mappings.stream()
                .filter(mapping -> mapping.getOver()
                        .map(over -> blocked(scope, mapping, over, offers))
                        .orElse(false))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean blocked(
            final TargetCheck.Scope scope,
            final EqualNames.Mapping mapping,
            final EqualNames.Source over,
            final List<EqualNames.Offer> offers) {
        final var source = mapping.getSource();
        final var errors = offers.stream()
                .filter(offer -> offer.getSources().contains(over))
                .flatMap(offer -> cannotRead(scope, source, offer.getProperty().getName()).stream())
                .map(text -> new NameError(source.getSubject(), "@MapAll " + text))
                .collect(toUnmodifiableList());
        if (!scope.isRejected()) {
            scope.getErrors().addAll(errors);
        }
        return !errors.isEmpty();
    }

    // Why an object does not have a property that nothing supplies, although its class has the name. An object without
    // an effect says this in its own text.
    @VisibleForTesting
    List<String> unreadable(
            final TargetCheck.Scope scope,
            final List<Property> open,
            final Set<String> settled,
            final List<EqualNames.Source> objects,
            final List<EqualNames.Offer> offers) {
        return open.stream()
                .map(Property::getName)
                .filter(name -> !settled.contains(name))
                .flatMap(name -> objects.stream()
                        .filter(object -> offers.stream()
                                .anyMatch(offer -> offer.getSources().contains(object)))
                        .flatMap(object -> cannotRead(scope, object, name).stream()))
                .map(text -> "@MapAll " + text)
                .collect(toUnmodifiableList());
    }
}
