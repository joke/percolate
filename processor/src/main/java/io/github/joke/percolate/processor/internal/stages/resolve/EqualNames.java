package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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

// Supplies the open properties of one target from the equally named properties of the sources of its mappings of equal
// names. Each supply is the binding of a single declaration, so the search does not know where it comes from. Only the
// number of the sources that have a name decides: their order and their types have no effect.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class EqualNames {

    private final SourceReads reads;
    private final SourcePathCheck sourcePaths;
    private final CreationCheck creation;

    @VisibleForTesting
    Result supply(final TargetCheck.Scope scope, final Request request) {
        // By the path that each mapping reads, so that a declaration that is repeated gives each error one time.
        final var declared = request.getFills().stream()
                .collect(groupingBy(fill -> pathOf(scope, fill), LinkedHashMap::new, toList()));
        final var sources = declared.values().stream()
                .flatMap(same -> source(scope, same.get(0)).stream())
                .collect(toUnmodifiableList());
        sources.forEach(
                source -> refuseRepeated(scope, source.getPath(), requireNonNull(declared.get(source.getPath()))));
        final var offers = request.getOpen().stream()
                .map(property -> offer(scope.getCtx(), property, sources))
                .filter(offer -> !offer.getSources().isEmpty())
                .collect(toUnmodifiableList());
        duplicates(scope, request.getPath(), offers);
        final var settled =
                offers.stream().map(offer -> offer.getProperty().getName()).collect(toUnmodifiableSet());
        // A repeated mapping has its error, so it is not also one without an effect.
        final var once = sources.stream()
                .filter(source -> isOnce(requireNonNull(declared.get(source.getPath()))))
                .collect(toUnmodifiableList());
        final var idle = idle(scope, request, once, offers);
        return new Result(
                offers.stream()
                        .filter(not(Offer::isDuplicate))
                        .map(offer -> supplied(scope, request.getPath(), offer))
                        .collect(toUnmodifiableList()),
                settled,
                idle,
                sources,
                unreadable(scope, request.getOpen(), settled, sources, offers),
                sources.size() < declared.size());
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

    // Why a source does not have a property that nothing supplies, although its class has the name. A source without
    // an effect says this in its own text.
    @VisibleForTesting
    List<String> unreadable(
            final TargetCheck.Scope scope,
            final List<Property> open,
            final Set<String> settled,
            final List<Source> sources,
            final List<Offer> offers) {
        return open.stream()
                .map(Property::getName)
                .filter(name -> !settled.contains(name))
                .flatMap(name -> sources.stream()
                        .filter(source -> offers.stream()
                                .anyMatch(offer -> offer.getSources().contains(source)))
                        .flatMap(source -> cannotRead(scope, source, name).stream()))
                .map(text -> "@MapAll " + text)
                .collect(toUnmodifiableList());
    }

    // The words of the error of a declared source path for a member that the generated class cannot use.
    @VisibleForTesting
    Optional<String> cannotRead(final TargetCheck.Scope scope, final Source source, final String name) {
        return source.getTypes().stream()
                .flatMap(type -> sourcePaths.hiddenReason(type, name, scope.getCtx()).stream())
                .findFirst()
                .map(reason -> "cannot read '" + scope.dotted(source.getPath(), name) + "': " + reason);
    }

    // The source of a mapping with its types, or empty if it is wrong; that is reported.
    @VisibleForTesting
    Optional<Source> source(final TargetCheck.Scope scope, final Fill fill) {
        final var path = pathOf(scope, fill);
        if (path.isEmpty()) {
            scope.getErrors().add(new NameError(fill.getSubject(), noSource(scope)));
            return Optional.empty();
        }
        final var wrong = sourcePaths.text(path, scope.getInputs(), scope.getCtx());
        if (wrong.isPresent()) {
            scope.getErrors().add(new NameError(fill.getSubject(), wrong.orElseThrow()));
            return Optional.empty();
        }
        return readable(scope, path, fill.getSubject());
    }

    // The declared path, or else the one parameter that needs no name; empty if the method has no such parameter.
    @VisibleForTesting
    List<String> pathOf(final TargetCheck.Scope scope, final Fill fill) {
        return fill.getSourcePath().isEmpty()
                ? scope.getInputs()
                        .implicit()
                        .map(input -> List.of(input.sourceName()))
                        .orElseGet(List::of)
                : fill.getSourcePath();
    }

    @VisibleForTesting
    String noSource(final TargetCheck.Scope scope) {
        final var names = scope.getInputs().getAll().stream()
                .filter(not(Input::isAmbient))
                .map(Input::getParameter)
                .collect(toUnmodifiableList());
        return "@MapAll needs a source, because the method has "
                + (names.isEmpty() ? "no parameter without @Ambient" : "more than one parameter: " + join(", ", names));
    }

    // A sequence has no properties of one object.
    @VisibleForTesting
    Optional<Source> readable(final TargetCheck.Scope scope, final List<String> path, final Subject subject) {
        final var ctx = scope.getCtx();
        final var types = sourcePaths.types(path, scope.getInputs(), ctx);
        final var sequence = types.stream()
                .filter(type -> reads.isSequence(creation.peeled(type, ctx), ctx))
                .findFirst();
        if (sequence.isPresent()) {
            scope.getErrors().add(new NameError(subject, intoSequence(path, sequence.orElseThrow())));
            return Optional.empty();
        }
        return Optional.of(new Source(path, types, subject));
    }

    @VisibleForTesting
    String intoSequence(final List<String> path, final TypeUse type) {
        return "the source '" + join(".", path) + "' is a " + type.text()
                + ", and @MapAll reads the properties of one object. Declare @MapAll on a method that converts one"
                + " element";
    }

    // The sources that have the property, by the question that a declared source path asks.
    @VisibleForTesting
    Offer offer(final ResolveCtx ctx, final Property property, final List<Source> sources) {
        return new Offer(
                property,
                sources.stream()
                        .filter(source -> source.getTypes().stream()
                                .anyMatch(type -> reads.reads(type, property.getName(), ctx)
                                        .findAny()
                                        .isPresent()))
                        .collect(toUnmodifiableList()));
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
                                .collect(joining(", "))
                        + ")")
                .collect(joining(", "));
        final var first = duplicates.get(0);
        final var name = first.getProperty().getName();
        return "more than one @MapAll supplies " + all + ". Add a @Map for each, such as @Map(target = \""
                + scope.dotted(path, name) + "\", source = \""
                + scope.dotted(first.getSources().get(0).getPath(), name) + "\")";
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

    // Each mapping that has none of the open properties.
    @VisibleForTesting
    List<NameError> idle(
            final TargetCheck.Scope scope,
            final Request request,
            final List<Source> sources,
            final List<Offer> offers) {
        return sources.stream()
                .filter(source ->
                        offers.stream().noneMatch(offer -> offer.getSources().contains(source)))
                .map(source -> new NameError(source.getSubject(), noEffect(scope, request, source)))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    String noEffect(final TargetCheck.Scope scope, final Request request, final Source source) {
        final var from = join(".", source.getPath());
        final var prefix = "@MapAll from '" + from + "' has no effect: ";
        if (request.getOpen().isEmpty()) {
            return prefix + request.getType() + " has no property without a declaration";
        }
        return prefix
                + request.getOpen().stream()
                        .flatMap(property -> cannotRead(scope, source, property.getName()).stream())
                        .findFirst()
                        .map(text -> "it " + text)
                        .orElseGet(() -> "'" + from + "' has no property with the name of an open property of "
                                + request.getType());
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

    // A resolved source, with each type that the value at its end can have.
    @Value
    static class Source {
        List<String> path;
        List<TypeUse> types;
        Subject subject;
    }

    // An open property with the sources that have it.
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

        List<Source> sources;

        // Why a source does not have a property that nothing supplies, although its class has the name.
        List<String> unreadable;

        // Whether a mapping has a wrong source, so that its properties are not known.
        boolean broken;
    }
}
