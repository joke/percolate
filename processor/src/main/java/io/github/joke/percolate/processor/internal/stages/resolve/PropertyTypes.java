package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.stages.expand.NamedCalls;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Goal.ARGUMENT;
import static java.lang.String.join;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Which type of a property that accepts more than one takes the supply of one member.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class PropertyTypes {

    // The number of types that is a selection.
    private static final Set<Integer> SELECTION = Set.of(1);

    private final Shapes shapes;
    private final SourcePathCheck sourcePaths;
    private final Overloads overloads;
    private final CreationCheck creation;
    private final NamedCalls calls;

    // Empty if the types of the property do not give one selection; that is reported.
    @VisibleForTesting
    Optional<TypeUse> typeOf(
            final TargetCheck.Scope scope, final Property property, final Binding member, final List<String> path) {
        return property.getOverloads().isEmpty()
                ? Optional.of(property.getType())
                : chosen(scope, property, member, path);
    }

    // A wrong source path is reported on its own, so it selects nothing here.
    @VisibleForTesting
    Optional<TypeUse> chosen(
            final TargetCheck.Scope scope, final Property property, final Binding member, final List<String> path) {
        final var source = sourcePath(member);
        final var sources = sourcePaths.types(source, scope.getInputs(), scope.getCtx());
        return isUnread(source, sources)
                ? Optional.of(property.getType())
                : single(
                        scope,
                        property,
                        member,
                        member.getUsing()
                                .map(name -> results(name, property.getType(), member, sources, scope))
                                .orElse(sources),
                        path);
    }

    // With a named method only the result of the methods that are selected for the source types selects. If no method
    // takes a source, each result of the name counts, and the search says why none can be called.
    @VisibleForTesting
    List<TypeUse> results(
            final String name,
            final TypeUse target,
            final Binding member,
            final List<TypeUse> sources,
            final TargetCheck.Scope scope) {
        final var ctx = scope.getCtx();
        final var selected = member.isByName()
                ? calls.resultsByName(name, target, scope.getInputs(), ctx)
                : bySource(name, target, sources, scope);
        return selected.isEmpty() ? declared(name, ctx) : selected;
    }

    @VisibleForTesting
    List<TypeUse> bySource(
            final String name, final TypeUse target, final List<TypeUse> sources, final TargetCheck.Scope scope) {
        return sources.stream()
                .flatMap(source -> calls.results(name, source, target, scope.getInputs(), scope.getCtx()).stream())
                .distinct()
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    List<TypeUse> declared(final String name, final ResolveCtx ctx) {
        return requireNonNull(ctx.callableMethods())
                .named(name)
                .map(MethodCandidate::getMethod)
                .map(method -> ctx.typeUse(method.getReturnType(), method.getMethod()))
                .distinct()
                .collect(toUnmodifiableList());
    }

    // With a default, the source stands below the member.
    @VisibleForTesting
    List<String> sourcePath(final Binding member) {
        return member.member(ARGUMENT).map(Binding::getSourcePath).orElseGet(member::getSourcePath);
    }

    @VisibleForTesting
    boolean isUnread(final List<String> source, final List<TypeUse> sources) {
        return !source.isEmpty() && sources.isEmpty();
    }

    // The selected type.
    @VisibleForTesting
    Optional<TypeUse> single(
            final TargetCheck.Scope scope,
            final Property property,
            final Binding member,
            final List<TypeUse> sources,
            final List<String> path) {
        final var candidates = property.types();
        final var left = sources.isEmpty()
                ? unsourced(member, candidates, scope.getCtx())
                : sourced(member, candidates, sources, scope.getCtx());
        if (SELECTION.contains(left.size())) {
            return Optional.of(left.get(0));
        }
        scope.report(path, undecided(path, candidates, sources, member.getUsing()));
        return Optional.empty();
    }

    // If the source can be absent and no default stands in for it, a type that accepts that wins.
    @VisibleForTesting
    List<TypeUse> sourced(
            final Binding member, final List<TypeUse> candidates, final List<TypeUse> sources, final ResolveCtx ctx) {
        final var values =
                sources.stream().map(source -> creation.peeled(source, ctx)).collect(toUnmodifiableList());
        final var selected = overloads.select(accepting(member, candidates, sources, ctx), sources, values, ctx);
        return selected.isEmpty() ? overloads.select(candidates, sources, values, ctx) : selected;
    }

    // The types that accept the absence of the source; none matters if the source is always there, or with a default.
    @VisibleForTesting
    List<TypeUse> accepting(
            final Binding member, final List<TypeUse> candidates, final List<TypeUse> sources, final ResolveCtx ctx) {
        return member.member(ARGUMENT).isEmpty() && sources.stream().anyMatch(source -> source.canBeAbsent(ctx))
                ? candidates.stream()
                        .filter(candidate -> candidate.canBeAbsent(ctx))
                        .collect(toUnmodifiableList())
                : List.of();
    }

    // Without a source, only a target with declared parts tells the types apart: it can only be one whose form has
    // properties, and of these one that has each declared name.
    @VisibleForTesting
    List<TypeUse> unsourced(final Binding member, final List<TypeUse> candidates, final ResolveCtx ctx) {
        if (!member.isBuilt()) {
            return candidates;
        }
        final var shaped = candidates.stream()
                .filter(candidate -> !properties(candidate, ctx).isEmpty())
                .collect(toUnmodifiableList());
        final var named = shaped.stream()
                .filter(candidate -> hasAll(properties(candidate, ctx), member))
                .collect(toUnmodifiableList());
        return named.isEmpty() ? shaped : named;
    }

    @VisibleForTesting
    List<Property> properties(final TypeUse type, final ResolveCtx ctx) {
        return shapes.of(type, ctx).map(form -> form.getShape().getProperties()).orElseGet(List::of);
    }

    // Whether each declared name is that of a property. The case of a first letter does not matter here.
    @VisibleForTesting
    boolean hasAll(final List<Property> properties, final Binding member) {
        return concat(member.declaredMembers().stream(), member.getIgnored().stream())
                .allMatch(name -> properties.stream()
                        .anyMatch(property -> property.getName().equalsIgnoreCase(name)));
    }

    @VisibleForTesting
    String undecided(
            final List<String> path,
            final List<TypeUse> candidates,
            final List<TypeUse> sources,
            final Optional<String> using) {
        final var kind =
                using.map(name -> "the result type of '" + name + "', ").orElse("the source type ");
        final var from = sources.isEmpty()
                ? "nothing tells which one is meant"
                : kind + sources.get(0).text() + (using.isPresent() ? "," : "") + " does not select one of them";
        return "the target '" + join(".", path) + "' accepts "
                + candidates.stream().map(TypeUse::text).sorted().collect(joining(" and "))
                + ", and " + from + ". Add a method of your own that gives one of these types, or one that creates "
                + "the object";
    }
}
