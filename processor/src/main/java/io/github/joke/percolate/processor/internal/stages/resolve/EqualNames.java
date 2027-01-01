package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.construction.Property;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.String.join;
import static java.util.Objects.requireNonNull;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;

// Supplies the open properties of one target from the equally named properties of the objects of its mappings of equal
// names. Each supply is the binding of a single declaration, so the search does not know where it comes from. Only the
// names decide which object of a mapping supplies, and only the number of the mappings that have a name decides between
// them: their order and their types have no effect.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class EqualNames {

    private final MappingSources sources;
    private final ObjectSelection selection;
    private final IdleMappings idleMappings;

    @VisibleForTesting
    Result supply(final TargetCheck.Scope scope, final Request request) {
        // By the path that each mapping reads, so that a declaration that is repeated gives each error one time.
        final var declared = request.getFills().stream()
                .collect(groupingBy(fill -> sources.pathOf(scope, fill), LinkedHashMap::new, toList()));
        final var mappings = declared.values().stream()
                .flatMap(same -> sources.mapping(scope, same.get(0)).stream())
                .collect(toUnmodifiableList());
        mappings.stream()
                .map(mapping -> mapping.getSource().getPath())
                .forEach(path -> refuseRepeated(scope, path, requireNonNull(declared.get(path))));
        final var offers = request.getOpen().stream()
                .map(property -> selection.offer(scope.getCtx(), property, mappings))
                .filter(offer -> !offer.getSources().isEmpty())
                .collect(toUnmodifiableList());
        duplicates(scope, request.getPath(), offers);
        final var blocked = selection.refuseBlocked(scope, mappings, offers);
        final var settled =
                offers.stream().map(offer -> offer.getProperty().getName()).collect(toUnmodifiableSet());
        // A repeated or blocked mapping has its error, so it is not also one without an effect.
        final var checked = mappings.stream()
                .filter(mapping -> !blocked.contains(mapping) && !mapping.isDerived())
                .filter(mapping ->
                        isOnce(requireNonNull(declared.get(mapping.getSource().getPath()))))
                .collect(toUnmodifiableList());
        final var idle = idleMappings.idle(scope, request, checked, offers);
        final var objects = mappings.stream().flatMap(Mapping::objects).collect(toUnmodifiableList());
        return new Result(
                offers.stream()
                        .filter(not(Offer::isDuplicate))
                        .map(offer -> supplied(scope, request.getPath(), offer))
                        .collect(toUnmodifiableList()),
                settled,
                idle,
                objects,
                selection.unreadable(scope, request.getOpen(), settled, objects, offers),
                mappings.size() < declared.size());
    }

    @VisibleForTesting
    boolean isOnce(final List<Fill> same) {
        return same.stream().skip(1).findAny().isEmpty();
    }

    @VisibleForTesting
    void refuseRepeated(final TargetCheck.Scope scope, final List<String> path, final List<Fill> same) {
        same.stream().skip(1).findFirst().ifPresent(again -> scope.getErrors()
                .add(new NameError(
                        again.getSubject(),
                        "@MapAll from '" + join(".", path) + "' is declared two times. Remove one of them")));
    }

    // One error names all properties that more than one source has. A rejected declaration can be the one that resolves
    // them, so nothing is said then.
    @VisibleForTesting
    void duplicates(final TargetCheck.Scope scope, final List<String> path, final List<Offer> offers) {
        final var duplicates = offers.stream().filter(Offer::isDuplicate).collect(toUnmodifiableList());
        if (!scope.isRejected() && !duplicates.isEmpty()) {
            final var first = duplicates.get(0);
            scope.getErrors()
                    .add(new NameError(first.getSources().get(0).getSubject(), duplicateText(scope, path, duplicates)));
        }
    }

    @VisibleForTesting
    String duplicateText(final TargetCheck.Scope scope, final List<String> path, final List<Offer> duplicates) {
        final var all = duplicates.stream()
                .map(offer -> "'" + scope.dotted(path, offer.getProperty().getName()) + "' ("
                        + offer.getSources().stream()
                                .map(source -> scope.dotted(
                                        source.getPath(), offer.getProperty().getName()))
                                .distinct()
                                .collect(joining(", "))
                        + ")")
                .collect(joining(", "));
        final var first = duplicates.get(0);
        final var name = first.getProperty().getName();
        final var layered = duplicates.stream()
                .flatMap(offer -> offer.getSources().stream())
                .anyMatch(source -> source.getRole() != Role.ONLY);
        return "more than one @MapAll supplies " + all + ". Add a @Map for each, such as @Map(target = \""
                + scope.dotted(path, name) + "\", source = \""
                + scope.dotted(first.getSources().get(0).getPath(), name) + "\")"
                + (layered ? "" : ", or declare with 'over' which object wins");
    }

    // The binding that a @Map of the property would declare. An error of it stands at the mapping of equal names.
    @VisibleForTesting
    Supplied supplied(final TargetCheck.Scope scope, final List<String> path, final Offer offer) {
        final var name = offer.getProperty().getName();
        final var source = offer.getSources().get(0);
        scope.getSubjects().putIfAbsent(scope.dotted(path, name), source.getSubject());
        final var sourcePath =
                concat(source.getPath().stream(), List.of(name).stream()).collect(toUnmodifiableList());
        return new Supplied(offer.getProperty(), new Binding(List.of(), Map.of(), sourcePath, true, Set.of()));
    }

    // The mappings of equal names of a target, and what they can supply: its properties without a declaration.
    @Value
    static class Request {
        List<Fill> fills;
        List<Property> open;
        List<String> path;
        // The simple name of the type of the target, as the texts of the errors use it.
        String type;
    }

    // What an object is for its mapping: the only one, the one at the source path that is laid over a second one, or
    // that second one.
    enum Role {
        ONLY,
        TOP,
        BELOW
    }

    // A resolved object of a mapping, with each type that the value at the end of its path can have.
    @Value
    static class Source {
        List<String> path;
        List<TypeUse> types;
        Subject subject;
        Role role;
    }

    // A mapping with the object at its source path and, if it has one, the object at its over path.
    @Value
    @AllArgsConstructor
    static class Mapping {
        Source source;
        Optional<Source> over;

        // Whether a reverse derives the mapping, and the properties that it does not supply then.
        boolean derived;
        Set<String> excluded;

        Mapping(final Source source, final Optional<Source> over) {
            this(source, over, false, Set.of());
        }

        // Without the case: in case of doubt the mapping supplies less, and the usual check reports the property.
        @VisibleForTesting
        boolean excludes(final String property) {
            return excluded.stream().anyMatch(property::equalsIgnoreCase);
        }

        @VisibleForTesting
        Stream<Source> objects() {
            return concat(Stream.of(source), over.stream());
        }
    }

    // An open property with the object of each mapping that supplies it.
    @Value
    static class Offer {
        Property property;
        List<Source> sources;

        @VisibleForTesting
        boolean isDuplicate() {
            return sources.stream().skip(1).findAny().isPresent();
        }
    }

    @Value
    static class Supplied {
        Property property;
        Binding binding;
    }

    @Value
    static class Result {
        List<Supplied> supplied;

        // The properties that a source has, also the ones that more than one has.
        Set<String> settled;

        // The mappings without an effect.
        List<NameError> idle;

        // Each object of each mapping.
        List<Source> sources;

        // Why a source does not have a property that nothing supplies, although its class has the name.
        List<String> unreadable;

        // Whether a mapping has a wrong source, so that its properties are not known.
        boolean broken;
    }
}
