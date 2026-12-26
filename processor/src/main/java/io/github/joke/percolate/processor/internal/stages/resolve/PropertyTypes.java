package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.String.join;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;

// Which type of a property that accepts more than one takes the supply of one member.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class PropertyTypes {

    // The number of types that is a selection.
    private static final Set<Integer> SELECTION = Set.of(1);

    private final Shapes shapes;
    private final SourcePathCheck sourcePaths;
    private final Overloads overloads;
    private final CreationCheck creation;

    @VisibleForTesting
    TypeUse typeOf(
            final TargetCheck.Scope scope, final Property property, final Binding member, final List<String> path) {
        return property.getOverloads().isEmpty() ? property.getType() : chosen(scope, property, member, path);
    }

    // A wrong source path is reported on its own, so it selects nothing here.
    @VisibleForTesting
    TypeUse chosen(
            final TargetCheck.Scope scope, final Property property, final Binding member, final List<String> path) {
        final var sources = sources(scope, member);
        return isUnread(member, sources) ? property.getType() : single(scope, property, member, sources, path);
    }

    @VisibleForTesting
    boolean isUnread(final Binding member, final List<TypeUse> sources) {
        return !member.getSourcePath().isEmpty() && sources.isEmpty();
    }

    // Each type that the source of the member can have, without the presence around it.
    @VisibleForTesting
    List<TypeUse> sources(final TargetCheck.Scope scope, final Binding member) {
        return sourcePaths.types(member.getSourcePath(), scope.getInputs(), scope.getCtx()).stream()
                .map(source -> creation.peeled(source, scope.getCtx()))
                .collect(toUnmodifiableList());
    }

    // The selected type. Without one, that is an error, and the first type of the property stands for it.
    @VisibleForTesting
    TypeUse single(
            final TargetCheck.Scope scope,
            final Property property,
            final Binding member,
            final List<TypeUse> sources,
            final List<String> path) {
        final var candidates = property.types();
        final var left = sources.isEmpty()
                ? unsourced(member, candidates, scope.getCtx())
                : overloads.select(candidates, sources, scope.getCtx());
        if (!SELECTION.contains(left.size())) {
            scope.report(path, undecided(path, candidates, sources));
        }
        return left.stream().findFirst().orElse(property.getType());
    }

    // Without a source, only a target with declared parts tells the types apart: it can only be one that has a form.
    @VisibleForTesting
    List<TypeUse> unsourced(final Binding member, final List<TypeUse> candidates, final ResolveCtx ctx) {
        return member.isBuilt()
                ? candidates.stream()
                        .filter(candidate -> shapes.of(candidate, ctx).isPresent())
                        .collect(toUnmodifiableList())
                : candidates;
    }

    @VisibleForTesting
    String undecided(final List<String> path, final List<TypeUse> candidates, final List<TypeUse> sources) {
        final var from = sources.isEmpty()
                ? "nothing tells which one is meant"
                : "the source type " + sources.get(0).text() + " does not select one of them";
        return "the target '" + join(".", path) + "' accepts "
                + candidates.stream().map(TypeUse::text).sorted().collect(joining(" and "))
                + ", and " + from + ". Add a method of your own that gives one of these types, or one that creates "
                + "the object";
    }
}
