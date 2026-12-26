package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Shape;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Goal.ARGUMENT;
import static java.lang.Character.toUpperCase;
import static java.lang.String.join;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;

// Resolves the declared parts of a target against the shape of its class: each name must exist, no declaration can
// contradict a different one, and each property needs a supply. The result is the tree with the names of the shape.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class TargetCheck {

    private static final String TARGET = "the target '";

    private final Shapes shapes;
    private final SourceReads reads;
    private final Suggestions suggestions;
    private final CreationCheck creation;
    private final PropertyTypes propertyTypes;
    private final HiddenMembers hidden;

    // The tree of binding for a target of the type. Each violation is added to the errors of the scope.
    @VisibleForTesting
    Binding check(final Scope scope, final Binding binding, final TypeUse type, final List<String> path) {
        if (!binding.isBuilt()) {
            return binding;
        }
        if (binding.isBound()) {
            scope.report(path, contradiction(binding, path));
            return binding;
        }
        return built(scope, binding, creation.peeled(type, scope.getCtx()), path);
    }

    @VisibleForTesting
    String contradiction(final Binding binding, final List<String> path) {
        final var part = concat(binding.declaredMembers().stream(), binding.getUnset().stream())
                .findFirst()
                .orElse("");
        return (path.isEmpty()
                        ? "the return value has a source or a constant, and its part '" + part + "' is declared too"
                        : TARGET + join(".", path) + "' and its part '" + join(".", path) + "." + part
                                + "' are both declared")
                + ". Remove one of them"
                + binding.getUsing()
                        .map(name -> ", or using = \"" + name + "\"")
                        .orElse("");
    }

    @VisibleForTesting
    Binding built(final Scope scope, final Binding binding, final TypeUse type, final List<String> path) {
        final var ctx = scope.getCtx();
        final var first = concat(binding.declaredMembers().stream(), binding.getUnset().stream())
                .findFirst()
                .map(name -> dotted(path, name))
                .orElse("");
        if (reads.isSequence(type, ctx)) {
            scope.getSequences().add(join(".", path));
            scope.report(path, intoSequence(type, first));
            return binding;
        }
        final var form = shapes.of(type, ctx).map(Shapes.Form::getShape);
        final var refusal = creation.wildcard(type).or(() -> form.map(Shape::getRefusal)
                .orElseGet(() -> Optional.of(creation.noForm(type, ctx)
                        + ". Add a method of your own that creates it, and remove '" + first + "'")));
        if (refusal.isPresent()) {
            scope.report(path, "percolate cannot create " + type.text() + ": " + refusal.orElseThrow());
            return binding;
        }
        return properties(
                scope,
                binding,
                new Built(
                        type, ctx.simpleName(type.getType()), form.orElseThrow().getProperties()),
                path);
    }

    @VisibleForTesting
    String intoSequence(final TypeUse type, final String part) {
        return TARGET + part + "' is a property of one element of " + type.text()
                + ", and a path cannot go into a sequence. Declare this @Map on a method that creates one element";
    }

    @VisibleForTesting
    Binding properties(final Scope scope, final Binding binding, final Built built, final List<String> path) {
        final var properties = built.getProperties();
        final var members = new LinkedHashMap<String, Binding>();
        final var selected = new LinkedHashMap<String, TypeUse>();
        binding.getMembers().forEach((name, member) -> member(scope, members, selected, name, member, built, path));
        final var unset = new LinkedHashSet<String>();
        binding.getUnset().forEach(name -> unset(scope, members.keySet(), name, built, path)
                .ifPresent(unset::add));
        // A rejected declaration is missing from the tree, so its target would look like one without a supply.
        if (!scope.isRejected()) {
            final var names = concat(binding.declaredMembers().stream(), binding.getUnset().stream());
            missing(scope, named(names, properties), properties, built.getName(), path);
        }
        return new Binding(binding.getOptions(), members, binding.getSourcePath(), binding.isBound(), unset, selected)
                .withBranches(binding.getBranches());
    }

    // Adds the member under the name of its property.
    @VisibleForTesting
    void member(
            final Scope scope,
            final Map<String, Binding> members,
            final Map<String, TypeUse> selected,
            final String name,
            final Binding member,
            final Built built,
            final List<String> path) {
        final var below = concat(path.stream(), Stream.of(name)).collect(toUnmodifiableList());
        if (ARGUMENT.equals(name)) {
            members.put(name, member);
            return;
        }
        match(name, built.getProperties())
                .ifPresentOrElse(
                        property -> supply(scope, members, selected, property, member, path),
                        () -> scope.report(below, unknown(scope, name, built, path)));
    }

    // Checks the parts of the member against the type that the property takes for its supply.
    @VisibleForTesting
    void supply(
            final Scope scope,
            final Map<String, Binding> members,
            final Map<String, TypeUse> selected,
            final Property property,
            final Binding member,
            final List<String> path) {
        final var below = concat(path.stream(), Stream.of(property.getName())).collect(toUnmodifiableList());
        // Without a selection, the parts of the member have no type to be checked against.
        final var chosen = propertyTypes.typeOf(scope, property, member, below);
        if (chosen.isEmpty()) {
            return;
        }
        final var type = chosen.orElseThrow();
        if (!property.getOverloads().isEmpty()) {
            selected.put(property.getName(), type);
        }
        add(scope, members, property, check(scope, member, type, below), path);
    }

    // Two names that stand for one property are one target.
    @VisibleForTesting
    void add(
            final Scope scope,
            final Map<String, Binding> members,
            final Property property,
            final Binding member,
            final List<String> path) {
        if (members.putIfAbsent(property.getName(), member) != null) {
            final var full = dotted(path, property.getName());
            scope.report(
                    concat(path.stream(), Stream.of(property.getName())).collect(toUnmodifiableList()),
                    "duplicate target '" + full + "'");
        }
    }

    // The property with the name, or else the one whose name differs only in the case of the first letter.
    @VisibleForTesting
    Optional<Property> match(final String name, final List<Property> properties) {
        return properties.stream()
                .filter(property -> property.getName().equals(name))
                .findFirst()
                .or(() -> properties.stream()
                        .filter(property -> capitalized(property.getName()).equals(capitalized(name)))
                        .findFirst());
    }

    @VisibleForTesting
    String capitalized(final String name) {
        return name.isEmpty() ? name : toUpperCase(name.charAt(0)) + name.substring(1);
    }

    // A name that only an unusable member answers to says so.
    @VisibleForTesting
    String unknown(final Scope scope, final String name, final Built built, final List<String> path) {
        final var prefix = path.isEmpty() ? "" : join(".", path) + ".";
        if (name.isEmpty()) {
            return TARGET + prefix + "' is not a path. A path is names with a dot between them";
        }
        return hidden.reason(scope.getCtx(), shown -> shapes.of(built.getType(), shown)
                        .filter(form ->
                                match(name, form.getShape().getProperties()).isPresent())
                        .isPresent())
                .map(reason -> TARGET + prefix + name + "' cannot be set: " + reason)
                .orElseGet(() -> missingName(name, built.getProperties(), built.getName(), prefix));
    }

    @VisibleForTesting
    String missingName(final String name, final List<Property> properties, final String type, final String prefix) {
        final var names = properties.stream().map(Property::getName).collect(toUnmodifiableList());
        return TARGET + prefix + name + "' does not exist: " + type + " has no property '" + name + "'."
                + existing(name, names, type, prefix);
    }

    // The properties that do exist and the one that the author probably meant, or nothing for a type without any.
    @VisibleForTesting
    String existing(final String name, final List<String> names, final String type, final String prefix) {
        return names.isEmpty()
                ? ""
                : " " + suggestions.properties(type, names) + suggestions.proposal(prefix, name, names);
    }

    // The canonical name of an unset property, or empty if it cannot be left out.
    @VisibleForTesting
    Optional<String> unset(
            final Scope scope,
            final Set<String> supplied,
            final String name,
            final Built built,
            final List<String> path) {
        final var property = match(name, built.getProperties());
        final var full = dotted(path, name);
        final var below = concat(path.stream(), Stream.of(name)).collect(toUnmodifiableList());
        final var reason = property.map(found -> unusable(found, supplied, built.getName(), full))
                .orElseGet(() -> Optional.of("@Unset names '" + full + "': " + unknown(scope, name, built, path)));
        reason.ifPresent(text -> scope.report(below, text));
        return reason.isPresent() ? Optional.empty() : property.map(Property::getName);
    }

    @VisibleForTesting
    Optional<String> unusable(
            final Property property, final Set<String> supplied, final String type, final String full) {
        if (supplied.contains(property.getName())) {
            return Optional.of("@Unset names '" + full + "', which has a @Map too. Remove one of them");
        }
        return property.isMandatory()
                ? Optional.of("@Unset names '" + full + "', and " + type + " cannot be created without it. Add"
                        + " @Map(target = \"" + full + "\", ...) and remove it from @Unset")
                : Optional.empty();
    }

    // The properties that a declaration names. A name that does not exist stands for the property that it looks like,
    // so that one wrong name gives one error.
    @VisibleForTesting
    Set<String> named(final Stream<String> names, final List<Property> properties) {
        final var all = properties.stream().map(Property::getName).collect(toUnmodifiableList());
        return names.flatMap(name ->
                        match(name, properties)
                                .map(Property::getName)
                                .or(() -> suggestions.similar(name, all))
                                .stream())
                .collect(toUnmodifiableSet());
    }

    // One error names all properties without a supply.
    @VisibleForTesting
    void missing(
            final Scope scope,
            final Set<String> named,
            final List<Property> properties,
            final String type,
            final List<String> path) {
        final var missing = properties.stream()
                .filter(property -> property.isDemanded() && !named.contains(property.getName()))
                .collect(toUnmodifiableList());
        if (!missing.isEmpty()) {
            scope.report(path, nothingSets(missing, type, path));
        }
    }

    @VisibleForTesting
    String nothingSets(final List<Property> missing, final String type, final List<String> path) {
        final Function<Property, String> full = property -> dotted(path, property.getName());
        final var names =
                missing.stream().map(full).map(name -> "'" + name + "'").collect(joining(", "));
        final var optional = missing.stream()
                .filter(not(Property::isMandatory))
                .map(full)
                .map(name -> "\"" + name + "\"")
                .collect(toUnmodifiableList());
        final var add = "nothing sets " + names + " of " + type + ". Add @Map(target = \"" + full.apply(missing.get(0))
                + "\", ...)" + (missing.size() > 1 ? " and one for each other name" : "");
        return add + unsetProposal(optional);
    }

    // The second way for the properties that can be left out, each name with its quotes.
    @VisibleForTesting
    String unsetProposal(final List<String> names) {
        if (names.isEmpty()) {
            return "";
        }
        final var list = names.stream().skip(1).findAny().isEmpty() ? names.get(0) : "{" + join(", ", names) + "}";
        return ", or keep the default of the class with @Unset(" + list + ")";
    }

    @VisibleForTesting
    String dotted(final List<String> path, final String name) {
        return path.isEmpty() ? name : join(".", path) + "." + name;
    }

    // A target that is built, with the properties of its form.
    @Value
    static class Built {
        TypeUse type;
        // The simple name of the type, as the texts of the errors use it.
        String name;
        List<Property> properties;
    }

    // What one method gives the check: its types, the place of each declaration, and the errors that it collects.
    @Value
    static class Scope {
        ResolveCtx ctx;
        Map<String, Subject> subjects;
        Subject method;
        List<NameError> errors;

        // Whether a declaration of the method is rejected, so that the tree does not have each of them.
        boolean rejected;

        MethodInputs inputs;

        // The paths of the sequences that a target path goes into.
        Set<String> sequences = new LinkedHashSet<>();

        // Whether the target lies in an element of a sequence, so that its source belongs to a method for one element.
        @VisibleForTesting
        boolean isInSequence(final List<String> target) {
            final var full = join(".", target);
            return sequences.stream().anyMatch(sequence -> sequence.isEmpty() || full.startsWith(sequence + "."));
        }

        // The error stands at the first declaration at or below path, else at the method.
        @VisibleForTesting
        void report(final List<String> path, final String message) {
            errors.add(new NameError(subjectOf(join(".", path)), message));
        }

        @VisibleForTesting
        Subject subjectOf(final String path) {
            return Optional.ofNullable(subjects.get(path))
                    .or(() -> subjects.entrySet().stream()
                            .filter(entry -> !path.isEmpty() && entry.getKey().startsWith(path + "."))
                            .map(Map.Entry::getValue)
                            .findFirst())
                    .orElse(method);
        }
    }
}
