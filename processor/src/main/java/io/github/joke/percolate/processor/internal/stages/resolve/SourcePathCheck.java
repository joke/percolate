package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.String.join;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Resolves each segment of a declared source path against the properties of its type, before anything is converted.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class SourcePathCheck {

    private static final String SOURCE = "the source \'";

    private final SourceReads reads;
    private final Suggestions suggestions;
    private final HiddenMembers hidden;

    @VisibleForTesting
    Optional<NameError> check(final Bind bind, final MethodInputs inputs, final ResolveCtx ctx) {
        final var path = bind.getSourcePath();
        if (path.isEmpty()) {
            return Optional.empty();
        }
        return text(path, inputs, ctx).map(text -> new NameError(bind.getSubject(), text));
    }

    // What is wrong with the path, or empty if each segment exists.
    @VisibleForTesting
    Optional<String> text(final List<String> path, final MethodInputs inputs, final ResolveCtx ctx) {
        if (path.contains("")) {
            return Optional.of(SOURCE + join(".", path) + "' is not a path. A path is names with a dot between them");
        }
        return inputs.published(path.get(0))
                .map(input -> walk(path, List.of(input.getType()), 1, ctx))
                .orElseGet(() -> Optional.of(inputs.unnamed().orElseGet(() -> unknownRoot(path, inputs, ctx))));
    }

    // Follows the segments from index on, with each type that the path so far can have.
    @VisibleForTesting
    Optional<String> walk(final List<String> path, final List<TypeUse> types, final int index, final ResolveCtx ctx) {
        if (index == path.size()) {
            return Optional.empty();
        }
        if (types.stream().allMatch(type -> reads.isSequence(type, ctx))) {
            return Optional.of(intoSequence(path, types.get(0), index));
        }
        final var next = types.stream()
                .flatMap(type -> reads.reads(type, path.get(index), ctx))
                .map(found -> found.getRead().getResult())
                .distinct()
                .collect(toUnmodifiableList());
        return next.isEmpty() ? Optional.of(unknown(path, types.get(0), index, ctx)) : walk(path, next, index + 1, ctx);
    }

    @VisibleForTesting
    String intoSequence(final List<String> path, final TypeUse type, final int index) {
        final var parent = join(".", path.subList(0, index));
        return SOURCE + join(".", path) + "' continues after '" + parent + "', which is a " + type.text()
                + ". A path cannot go into a sequence. Read '" + parent
                + "', and add a method that converts one element";
    }

    // Each type that the value at the end of the path can have, or none if the path does not exist.
    public List<TypeUse> types(final List<String> path, final MethodInputs inputs, final ResolveCtx ctx) {
        return path.stream()
                .limit(1)
                .flatMap(root -> inputs.published(root).stream())
                .map(Input::getType)
                .flatMap(type -> below(type, path, 1, ctx))
                .distinct()
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    Stream<TypeUse> below(final TypeUse type, final List<String> path, final int index, final ResolveCtx ctx) {
        return index == path.size()
                ? Stream.of(type)
                : reads.reads(type, path.get(index), ctx)
                        .flatMap(found -> below(found.getRead().getResult(), path, index + 1, ctx));
    }

    // A segment that only an unusable member answers to says so.
    @VisibleForTesting
    String unknown(final List<String> path, final TypeUse parent, final int index, final ResolveCtx ctx) {
        final var segment = path.get(index);
        return hiddenReason(parent, segment, ctx)
                .map(reason -> SOURCE + join(".", path) + "' cannot be read: " + reason)
                .orElseGet(() -> missing(path, parent, index, ctx));
    }

    // Why the segment would exist if the generated code could use each member, or empty if it would not.
    @VisibleForTesting
    Optional<String> hiddenReason(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        return hidden.reason(
                ctx, shown -> reads.reads(parent, segment, shown).findAny().isPresent());
    }

    @VisibleForTesting
    String missing(final List<String> path, final TypeUse parent, final int index, final ResolveCtx ctx) {
        final var names = reads.properties(parent, ctx);
        final var prefix = join(".", path.subList(0, index)) + ".";
        return SOURCE + join(".", path) + "' does not exist. "
                + suggestions.properties(ctx.simpleName(parent.getType()), names)
                + suggestions.proposal(prefix, path.get(index), names);
    }

    // The first segment names no parameter. A property of a parameter with this name is the most likely meaning.
    @VisibleForTesting
    String unknownRoot(final List<String> path, final MethodInputs inputs, final ResolveCtx ctx) {
        final var names = inputs.getAll().stream().map(Input::sourceName).collect(toUnmodifiableList());
        final var text = SOURCE + join(".", path) + "' does not exist. A source starts with a parameter"
                + (names.isEmpty() ? ", and the method has none." : ": " + join(", ", names) + ".");
        return text
                + owner(path.get(0), inputs, ctx)
                        .map(owner -> owner + "." + join(".", path))
                        .or(() -> suggestions.similar(path.get(0), names).map(found -> renamedRoot(found, path)))
                        .map(proposed -> " Did you mean '" + proposed + "'?")
                        .orElse("");
    }

    // The path with a different first segment.
    @VisibleForTesting
    String renamedRoot(final String root, final List<String> path) {
        return concat(Stream.of(root), path.stream().skip(1)).collect(joining("."));
    }

    // The name of the first parameter that has the property.
    @VisibleForTesting
    Optional<String> owner(final String property, final MethodInputs inputs, final ResolveCtx ctx) {
        return inputs.getAll().stream()
                .filter(input ->
                        reads.reads(input.getType(), property, ctx).findAny().isPresent())
                .map(Input::sourceName)
                .findFirst();
    }
}
