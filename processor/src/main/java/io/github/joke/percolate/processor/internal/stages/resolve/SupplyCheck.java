package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.construction.Property;
import io.github.joke.percolate.spi.directive.UnmappedLevel;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.directive.UnmappedLevel.ERROR;
import static io.github.joke.percolate.spi.directive.UnmappedLevel.WARN;
import static java.lang.String.join;
import static java.util.function.Function.identity;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;

// Which properties of a target have no supply, and what the error for them says.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class SupplyCheck {

    private final SourceReads reads;
    private final Suggestions suggestions;
    private final ConstructorNames constructorNames;

    // The properties that need a supply and that no declaration names.
    @VisibleForTesting
    List<Property> open(final Set<String> named, final List<Property> properties) {
        return properties.stream()
                .filter(property -> property.isDemanded() && !named.contains(property.getName()))
                .collect(toUnmodifiableList());
    }

    // Reports the properties without a supply, and gives the names of those that keep the default of their class,
    // because the level of the target is no error. A property that the target cannot be created without is always
    // one. One error names all of them. A mapping of equal names without an effect is a part of it, so that the two
    // are not two errors. A wrong declaration of a part can be the reason for no effect, so that is not said then.
    @VisibleForTesting
    Set<String> report(
            final TargetCheck.Scope scope,
            final TargetCheck.Built built,
            final List<String> path,
            final Set<String> named,
            final EqualNames.Result equal,
            final boolean faulty) {
        final var missing = open(named, built.getProperties()).stream()
                .filter(property -> !equal.getSettled().contains(property.getName()))
                .collect(toUnmodifiableList());
        final var unnamed = unnamed(scope, built, missing);
        if (unnamed.isPresent()) {
            scope.report(path, unnamed.orElseThrow());
            return Set.of();
        }
        final var idle = faulty ? List.<NameError>of() : equal.getIdle();
        final var left = leftOut(scope.getTargetLevel(), missing);
        refuse(scope, built, path, without(missing, left), equal, idle);
        warn(scope, built, path, left, equal);
        return left.stream().map(Property::getName).collect(toUnmodifiableSet());
    }

    // Without the names of the constructor, a property without a supply says nothing about the declarations. The one
    // error then is about the constructor.
    @VisibleForTesting
    Optional<String> unnamed(
            final TargetCheck.Scope scope, final TargetCheck.Built built, final List<Property> missing) {
        return missing.stream().anyMatch(Property::isMandatory)
                ? constructorNames.unknown(scope.getCtx(), built.getType(), built.getProperties())
                : Optional.empty();
    }

    // The properties that keep the default of their class without a declaration.
    @VisibleForTesting
    List<Property> leftOut(final UnmappedLevel level, final List<Property> missing) {
        return level == ERROR
                ? List.of()
                : missing.stream().filter(not(Property::isMandatory)).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    List<Property> without(final List<Property> missing, final List<Property> left) {
        return missing.stream().filter(not(left::contains)).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    void refuse(
            final TargetCheck.Scope scope,
            final TargetCheck.Built built,
            final List<String> path,
            final List<Property> missing,
            final EqualNames.Result equal,
            final List<NameError> idle) {
        if (missing.isEmpty()) {
            idle.forEach(found ->
                    scope.getErrors().add(new NameError(found.getSubject(), found.getMessage() + ". Remove it")));
            return;
        }
        scope.report(path, text(scope, built, path, missing, equal, idle));
    }

    @VisibleForTesting
    void warn(
            final TargetCheck.Scope scope,
            final TargetCheck.Built built,
            final List<String> path,
            final List<Property> left,
            final EqualNames.Result equal) {
        if (scope.getTargetLevel() == WARN && !left.isEmpty()) {
            scope.warn(path, text(scope, built, path, left, equal, List.of()));
        }
    }

    @VisibleForTesting
    String text(
            final TargetCheck.Scope scope,
            final TargetCheck.Built built,
            final List<String> path,
            final List<Property> missing,
            final EqualNames.Result equal,
            final List<NameError> idle) {
        return sentences(Stream.of(
                        Stream.of(nothingSets(scope, missing, built.getName(), path)),
                        proposals(scope, path, missing, built.getProperties(), equal.getSources()).stream(),
                        equal.getUnreadable().stream(),
                        idle.stream().map(NameError::getMessage))
                .flatMap(identity()));
    }

    // Each sentence one time. A question has its own mark at its end.
    @VisibleForTesting
    String sentences(final Stream<String> texts) {
        return texts.distinct()
                .reduce((text, next) -> text + (text.endsWith("?") ? " " : ". ") + next)
                .orElse("");
    }

    @VisibleForTesting
    String nothingSets(
            final TargetCheck.Scope scope, final List<Property> missing, final String type, final List<String> path) {
        final Function<Property, String> full = property -> scope.dotted(path, property.getName());
        final var names =
                missing.stream().map(full).map(name -> "'" + name + "'").collect(joining(", "));
        final var optional = missing.stream()
                .filter(not(Property::isMandatory))
                .map(full)
                .map(name -> "\"" + name + "\"")
                .collect(toUnmodifiableList());
        final var add = "nothing sets " + names + " of " + type + ". Add @Map(target = \"" + full.apply(missing.get(0))
                + "\", ...)" + (missing.size() > 1 ? " and one for each other name" : "");
        return add + ignoreProposal(optional);
    }

    // The second way for the properties that can be left out, each name with its quotes.
    @VisibleForTesting
    String ignoreProposal(final List<String> names) {
        if (names.isEmpty()) {
            return "";
        }
        final var list = names.stream().skip(1).findAny().isEmpty() ? names.get(0) : "{" + join(", ", names) + "}";
        return ", or keep the default of the class with @Ignore(target = " + list + ")";
    }

    // What the author probably wants for each missing property: a parameter with its name, or a property of a source
    // of a mapping of equal names with a similar name. A property that the target has too is none, because it is the
    // supply of that one.
    @VisibleForTesting
    List<String> proposals(
            final TargetCheck.Scope scope,
            final List<String> path,
            final List<Property> missing,
            final List<Property> properties,
            final List<EqualNames.Source> sources) {
        if (sources.isEmpty()) {
            return List.of();
        }
        final var taken = properties.stream().map(Property::getName).collect(toUnmodifiableSet());
        return missing.stream()
                .map(Property::getName)
                .flatMap(name -> Stream.concat(
                        parameter(scope, path, name).stream(), similar(scope, name, taken, sources).stream()))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    Optional<String> parameter(final TargetCheck.Scope scope, final List<String> path, final String name) {
        return scope.getInputs()
                .published(name)
                .map(input -> "The parameter '" + name + "' is a source only with @Map(target = \""
                        + scope.dotted(path, name) + "\", source = \"" + name + "\")");
    }

    @VisibleForTesting
    Optional<String> similar(
            final TargetCheck.Scope scope,
            final String name,
            final Set<String> taken,
            final List<EqualNames.Source> sources) {
        final var ctx = scope.getCtx();
        return sources.stream()
                .flatMap(source -> source.getTypes().stream()
                        .flatMap(type -> suggestions.similar(name, others(type, taken, ctx)).stream())
                        .map(found -> scope.dotted(source.getPath(), found)))
                .findFirst()
                .map(found -> "Did you mean '" + found + "'?");
    }

    // The properties of a source that no property of the target has.
    @VisibleForTesting
    List<String> others(final TypeUse type, final Set<String> taken, final ResolveCtx ctx) {
        return reads.properties(type, ctx).stream().filter(not(taken::contains)).collect(toUnmodifiableList());
    }
}
