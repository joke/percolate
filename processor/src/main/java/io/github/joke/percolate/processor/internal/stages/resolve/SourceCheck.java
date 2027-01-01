package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.processor.model.IgnoredPath;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.directive.UnmappedLevel;
import jakarta.inject.Inject;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import lombok.With;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.directive.UnmappedLevel.ERROR;
import static io.github.joke.percolate.spi.directive.UnmappedLevel.IGNORE;
import static java.lang.String.join;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Which properties of a source nothing reads (design D5 of change check-unmapped-properties), and whether each ignored
// source is one that this check asks for. It asks after the names are resolved, so it does not matter whether a @Map or
// a mapping of equal names declares a path. A patch is checked at each level, and a value that it replaces is not
// asked for.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class SourceCheck {

    private static final String IGNORES = "@Ignore names '";
    private static final String NOT_ASKED = "', which percolate does not ask for: ";

    private final SourcePathCheck sourcePaths;
    private final CheckedObjects checkedObjects;
    private final SourceData data;
    private final PathMatch match;
    private final SourcePaths resolver;

    // Adds each violation to the errors or the warnings of the scope. A wrong or rejected declaration leaves a path out
    // of the tree, which would look like a property that nothing reads, so only the names are checked then.
    @VisibleForTesting
    void check(
            final TargetCheck.Scope scope,
            final MethodDirectives directives,
            final Binding binding,
            final boolean faulty) {
        final var ignored = directives.getIgnoredSources();
        final var level = directives.getLevels().getSource();
        if (isIdle(level, ignored, directives.getFills())) {
            return;
        }
        final var unknown = unknown(scope, strict(ignored));
        scope.getErrors().addAll(unknown);
        if (!faulty && unknown.isEmpty()) {
            resolved(scope, directives, binding, level);
        }
    }

    // Nothing to report and no name to check, so the types of the sources are not read.
    @VisibleForTesting
    boolean isIdle(final UnmappedLevel level, final List<IgnoredPath> ignored, final List<Fill> fills) {
        return level == IGNORE
                && ignored.isEmpty()
                && fills.stream().allMatch(fill -> fill.getOverPath().isEmpty());
    }

    // The check of a method whose names are all correct. A method that converts its complete source has no check.
    @VisibleForTesting
    void resolved(
            final TargetCheck.Scope scope,
            final MethodDirectives directives,
            final Binding binding,
            final UnmappedLevel level) {
        final var ignored = directives.getIgnoredSources();
        if (!isAssembled(binding)) {
            strict(ignored).forEach(path -> scope.getErrors()
                    .add(notAsked(path, "the method has no declaration that builds its target from parts")));
            return;
        }
        final var paths = paths(binding, scope.getCtx())
                .map(path -> resolver.resolve(path, scope.getInputs(), scope.getCtx()))
                .collect(toUnmodifiableList());
        final var objects = checkedObjects.of(scope, directives.getFills(), binding);
        final var wrong = strict(ignored).stream()
                .flatMap(path -> refusal(scope, path, paths, objects).stream())
                .collect(toUnmodifiableList());
        scope.getErrors().addAll(wrong);
        if (wrong.isEmpty()) {
            report(scope, level, objects, paths, leftOut(scope, ignored));
        }
    }

    // Each ignored path, resolved, also one that a reverse derives.
    @VisibleForTesting
    List<SourcePath> leftOut(final TargetCheck.Scope scope, final List<IgnoredPath> ignored) {
        return ignored.stream()
                .map(path -> resolver.resolve(path.getPath(), scope.getInputs(), scope.getCtx()))
                .collect(toUnmodifiableList());
    }

    // The paths that the author wrote. A path that a reverse derives is never wrong.
    @VisibleForTesting
    List<IgnoredPath> strict(final List<IgnoredPath> ignored) {
        return ignored.stream().filter(not(IgnoredPath::isLenient)).collect(toUnmodifiableList());
    }

    // A wrong name is wrong at each level.
    @VisibleForTesting
    List<NameError> unknown(final TargetCheck.Scope scope, final List<IgnoredPath> ignored) {
        return ignored.stream()
                .flatMap(path -> sourcePaths.text(path.getPath(), scope.getInputs(), scope.getCtx()).stream()
                        .map(text -> new NameError(path.getSubject(), "@Ignore: " + text)))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isAssembled(final Binding binding) {
        return binding.isBuilt() && !binding.isBound();
    }

    // Each source path of the tree of bindings.
    @VisibleForTesting
    Stream<List<String>> paths(final Binding binding, final ResolveCtx ctx) {
        final var declared = Stream.of(binding.getSourcePath()).filter(path -> !path.isEmpty());
        return concat(
                concat(declared, byName(binding, ctx)),
                binding.getMembers().values().stream().flatMap(member -> paths(member, ctx)));
    }

    // A method that gets the parameters by name reads each parameter with the name of one of its parameters. This check
    // runs before the search, so it counts each method with the name, which can only be too tolerant.
    @VisibleForTesting
    Stream<List<String>> byName(final Binding binding, final ResolveCtx ctx) {
        return binding.getUsing().filter(name -> binding.isByName()).stream()
                .flatMap(name -> ctx.callableMethods().named(name))
                .flatMap(method -> method.getMethod().getMethod().getParameters().stream())
                .map(parameter -> List.of(parameter.getSimpleName().toString()));
    }

    // A path reads a property if it ends at it, goes through it, or ends at an object that contains it: one of the two
    // paths starts with the other.
    @VisibleForTesting
    boolean isRead(final SourcePath property, final List<SourcePath> paths) {
        return paths.stream().anyMatch(path -> match.isSameStart(path, property));
    }

    // Why the check does not ask for an ignored path, or empty if it does. Its existence is checked before.
    @VisibleForTesting
    Optional<NameError> refusal(
            final TargetCheck.Scope scope,
            final IgnoredPath ignored,
            final List<SourcePath> paths,
            final Map<List<String>, Checked> objects) {
        final var path = resolver.resolve(ignored.getPath(), scope.getInputs(), scope.getCtx());
        if (isUncheckedAmbient(scope, path, objects)) {
            return Optional.of(notAsked(ignored, "it is a parameter with @Ambient"));
        }
        return used(ignored, path, paths, objects)
                .or(() -> ignored.getPath().size() == 1
                        ? Optional.empty()
                        : partRefusal(scope, path, paths, objects).map(reason -> notAsked(ignored, reason)));
    }

    // Why the value at the path is not lost, so that there is nothing to leave out, or empty if nothing uses it or
    // replaces it.
    @VisibleForTesting
    Optional<NameError> used(
            final IgnoredPath ignored,
            final SourcePath path,
            final List<SourcePath> paths,
            final Map<List<String>, Checked> objects) {
        if (isRead(path, paths)) {
            return Optional.of(new NameError(
                    ignored.getSubject(),
                    IGNORES + join(".", ignored.getPath()) + "', which the method reads. Remove it from @Ignore"));
        }
        return replacement(path, objects)
                .map(name -> notAsked(ignored, "a different declaration supplies '" + name + "'"));
    }

    // The target that a different declaration supplies, so that the value at the path is replaced.
    @VisibleForTesting
    Optional<String> replacement(final SourcePath path, final Map<List<String>, Checked> objects) {
        return objects.values().stream()
                .flatMap(object -> object.getReplaced().entrySet().stream())
                .filter(entry -> match.isSamePath(entry.getKey(), path))
                .map(Map.Entry::getValue)
                .findFirst();
    }

    // An @Ambient parameter is checked only where a mapping of equal names reads it, or a part of it.
    @VisibleForTesting
    boolean isUncheckedAmbient(
            final TargetCheck.Scope scope, final SourcePath path, final Map<List<String>, Checked> objects) {
        return scope.getInputs()
                        .published(path.names().get(0))
                        .filter(Input::isAmbient)
                        .isPresent()
                && objects.values().stream().noneMatch(object -> match.startsWith(path, object.getPath()));
    }

    // Why a property that nothing reads is not asked for.
    @VisibleForTesting
    Optional<String> partRefusal(
            final TargetCheck.Scope scope,
            final SourcePath path,
            final List<SourcePath> paths,
            final Map<List<String>, Checked> objects) {
        final var names = path.names().subList(0, path.getSegments().size() - 1);
        final var parent = resolver.resolve(names, scope.getInputs(), scope.getCtx());
        final var object = objects.values().stream()
                .filter(found -> match.isSamePath(found.getPath(), parent))
                .findFirst()
                .orElse(null);
        final var owner = join(".", names);
        if (object == null) {
            return Optional.of("it asks for the properties of a parameter and of a source of @MapAll only, and '"
                    + owner + "' is none");
        }
        return isRead(parent, paths)
                ? noData(scope, object, path)
                : Optional.of("nothing reads '" + owner + "', so only '" + owner + "' itself can be left out");
    }

    @VisibleForTesting
    Optional<String> noData(final TargetCheck.Scope scope, final Checked object, final SourcePath path) {
        return object.getProperties().stream().anyMatch(property -> match.isSamePath(property, path))
                ? Optional.empty()
                : Optional.of("it is no data of " + simpleName(scope, object)
                        + ", because it has no field and no abstract accessor");
    }

    @VisibleForTesting
    String simpleName(final TargetCheck.Scope scope, final Checked object) {
        final var ctx = scope.getCtx();
        return object.getPath().getTypes().stream()
                .map(type -> ctx.simpleName(data.value(type, ctx)))
                .findFirst()
                .orElse("");
    }

    @VisibleForTesting
    NameError notAsked(final IgnoredPath ignored, final String reason) {
        return new NameError(ignored.getSubject(), IGNORES + join(".", ignored.getPath()) + NOT_ASKED + reason);
    }

    // One message for each object, with all that nothing reads of it.
    @VisibleForTesting
    void report(
            final TargetCheck.Scope scope,
            final UnmappedLevel level,
            final Map<List<String>, Checked> objects,
            final List<SourcePath> paths,
            final List<SourcePath> left) {
        objects.values()
                .forEach(object ->
                        report(scope, object.getStanding() == Standing.PATCH ? ERROR : level, object, paths, left));
    }

    // The data of an object is not read if nothing is said about it.
    @VisibleForTesting
    void report(
            final TargetCheck.Scope scope,
            final UnmappedLevel level,
            final Checked object,
            final List<SourcePath> paths,
            final List<SourcePath> left) {
        if (level == IGNORE) {
            return;
        }
        final var found = level == ERROR ? scope.getErrors() : scope.getWarnings();
        message(scope, object, paths, left).ifPresent(text -> found.add(new NameError(object.getSubject(), text)));
    }

    // A parameter that nothing reads is named itself, and not its content.
    @VisibleForTesting
    Optional<String> message(
            final TargetCheck.Scope scope,
            final Checked object,
            final List<SourcePath> paths,
            final List<SourcePath> left) {
        return isRead(object.getPath(), paths)
                ? propertiesMessage(scope, object, paths, left)
                : parameterMessage(object.getPath(), left);
    }

    @VisibleForTesting
    Optional<String> parameterMessage(final SourcePath path, final List<SourcePath> left) {
        return isLeftOut(path, left) ? Optional.empty() : Optional.of(unreadParameter(join(".", path.names())));
    }

    @VisibleForTesting
    Optional<String> propertiesMessage(
            final TargetCheck.Scope scope,
            final Checked object,
            final List<SourcePath> paths,
            final List<SourcePath> left) {
        final var unread = object.getProperties().stream()
                .filter(property -> !isRead(property, paths)
                        && !isLeftOut(property, left)
                        && !isLeftOut(property, object.getReplaced().keySet()))
                .map(property -> join(".", property.names()))
                .collect(toUnmodifiableList());
        return unread.isEmpty() ? Optional.empty() : Optional.of(unreadProperties(unread, simpleName(scope, object)));
    }

    @VisibleForTesting
    boolean isLeftOut(final SourcePath property, final Collection<SourcePath> left) {
        return left.stream().anyMatch(path -> match.isSamePath(path, property));
    }

    @VisibleForTesting
    String unreadParameter(final String name) {
        return "nothing reads the parameter '" + name + "'. Map it with @Map(target = \"...\", source = \"" + name
                + "\"), or leave it out with @Ignore(source = \"" + name + "\")";
    }

    @VisibleForTesting
    String unreadProperties(final List<String> unread, final String type) {
        final var subject = "nothing reads "
                + unread.stream().map(path -> "'" + path + "'").collect(joining(", ")) + " of " + type + ". ";
        return subject + (unread.size() == 1 ? oneProperty(unread.get(0)) : severalProperties(unread));
    }

    @VisibleForTesting
    String oneProperty(final String path) {
        return "Map it with @Map(target = \"...\", source = \"" + path + "\"), or leave it out with @Ignore(source = \""
                + path + "\")";
    }

    @VisibleForTesting
    String severalProperties(final List<String> paths) {
        return "Map them with @Map(target = \"...\", source = \"" + paths.get(0)
                + "\") and one for each other name, or leave them out with @Ignore(source = {"
                + paths.stream().map(path -> "\"" + path + "\"").collect(joining(", ")) + "})";
    }

    // What an object is for the mappings with an over, the weakest first: none reads it, one reads it at its over path,
    // or one reads it at its source path, so that it is a patch and no value of it can be lost.
    enum Standing {
        PLAIN,
        BELOW,
        PATCH
    }

    // An object whose data is checked.
    @Value
    static class Checked {
        SourcePath path;
        Subject subject;

        Standing standing;

        // The properties of it that a different declaration replaces, each with the target that it supplies.
        Map<SourcePath, String> replaced;

        // The properties of it that are data.
        @With
        List<SourcePath> properties;
    }
}
