package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.BELOW;
import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.ONLY;
import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.TOP;
import static java.lang.String.join;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toUnmodifiableList;

// The objects that a mapping of equal names reads: its source, and the object at its over path. Both paths have the
// same rules, and their errors stand at the mapping.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class MappingSources {

    private final SourceReads reads;
    private final SourcePathCheck sourcePaths;
    private final SourcePaths paths;
    private final CreationCheck creation;

    // The mapping with its objects, or empty if one of them is wrong. Each wrong one is reported.
    @VisibleForTesting
    Optional<EqualNames.Mapping> mapping(final TargetCheck.Scope scope, final Fill fill) {
        if (fill.getOverPath().isEmpty()) {
            return source(scope, fill, ONLY)
                    .map(found ->
                            new EqualNames.Mapping(found, Optional.empty(), fill.isDerived(), fill.getExcluded()));
        }
        final var source = source(scope, fill, TOP);
        final var over = object(scope, fill.getOverPath(), fill.getSubject(), BELOW);
        return source.flatMap(top -> over.map(below -> new EqualNames.Mapping(top, Optional.of(below))));
    }

    // The object at the source path of a mapping, or empty if it is wrong; that is reported.
    @VisibleForTesting
    Optional<EqualNames.Source> source(final TargetCheck.Scope scope, final Fill fill, final EqualNames.Role role) {
        final var path = pathOf(scope, fill);
        if (path.isEmpty()) {
            scope.getErrors().add(new NameError(fill.getSubject(), noSource(scope)));
            return Optional.empty();
        }
        return object(scope, path, fill.getSubject(), role);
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

    // The path must exist, and a sequence has no properties of one object.
    @VisibleForTesting
    Optional<EqualNames.Source> object(
            final TargetCheck.Scope scope, final List<String> path, final Subject subject, final EqualNames.Role role) {
        final var ctx = scope.getCtx();
        final var wrong = sourcePaths.text(path, scope.getInputs(), ctx);
        if (wrong.isPresent()) {
            scope.getErrors().add(new NameError(subject, wrong.orElseThrow()));
            return Optional.empty();
        }
        final var types = paths.resolve(path, scope.getInputs(), ctx).getTypes();
        final var sequence = types.stream()
                .filter(type -> reads.isSequence(creation.peeled(type, ctx), ctx))
                .findFirst();
        if (sequence.isPresent()) {
            scope.getErrors().add(new NameError(subject, intoSequence(path, sequence.orElseThrow())));
            return Optional.empty();
        }
        return Optional.of(new EqualNames.Source(path, types, subject, role));
    }

    @VisibleForTesting
    String intoSequence(final List<String> path, final TypeUse type) {
        return "the source '" + join(".", path) + "' is a " + type.text()
                + ", and @MapAll reads the properties of one object. Declare @MapAll on a method that converts one"
                + " element";
    }
}
