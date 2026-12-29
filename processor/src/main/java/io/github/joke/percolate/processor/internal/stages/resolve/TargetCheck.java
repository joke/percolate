package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Shape;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.UnmappedLevel;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Goal.ARGUMENT;
import static java.lang.Character.toUpperCase;
import static java.lang.String.join;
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
    private final EqualNames equalNames;
    private final SupplyCheck supplies;
    private final ConstructorNames constructorNames;
    private final SequenceTexts sequences;

    // The tree of binding for a target of the type. Each violation is added to the errors of the scope.
    @VisibleForTesting
    Binding check(final Scope scope, final Binding binding, final TypeUse type, final List<String> path) {
        if (!binding.isBuilt()) {
            return binding;
        }
        if (binding.isBound()) {
            refuseBound(scope, binding, path);
            return binding;
        }
        return built(scope, binding, creation.peeled(type, scope.getCtx()), path);
    }

    // A target with a source has no declared parts, and no mapping of equal names fills it.
    @VisibleForTesting
    void refuseBound(final Scope scope, final Binding binding, final List<String> path) {
        if (binding.declaredMembers().isEmpty() && binding.getIgnored().isEmpty()) {
            scope.getErrors()
                    .add(new NameError(
                            binding.getFills().get(0).getSubject(),
                            described(path) + " has a @Map and a @MapAll. Remove one of them"));
            return;
        }
        scope.report(path, contradiction(binding, path));
    }

    @VisibleForTesting
    String described(final List<String> path) {
        return path.isEmpty() ? "the return value" : TARGET + join(".", path) + "'";
    }

    @VisibleForTesting
    String contradiction(final Binding binding, final List<String> path) {
        final var part = concat(binding.declaredMembers().stream(), binding.getIgnored().stream())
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
        final var first = concat(binding.declaredMembers().stream(), binding.getIgnored().stream())
                .findFirst()
                .map(name -> scope.dotted(path, name))
                .orElse("");
        if (reads.isSequence(type, ctx)) {
            scope.getSequences().add(join(".", path));
            scope.report(path, sequences.of(described(path), type, first));
            return binding;
        }
        final var form = shapes.of(type, ctx).map(Shapes.Form::getShape);
        final var refusal = creation.wildcard(type)
                .or(() -> form.map(Shape::getRefusal).orElseGet(() -> Optional.of(noForm(type, ctx, first))));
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
    String noForm(final TypeUse type, final ResolveCtx ctx, final String part) {
        final var declaration = part.isEmpty() ? "the @MapAll" : "'" + part + "'";
        return creation.noForm(type, ctx) + ". Add a method of your own that creates it, and remove " + declaration;
    }

    @VisibleForTesting
    Binding properties(final Scope scope, final Binding binding, final Built built, final List<String> path) {
        final var properties = built.getProperties();
        final var lost = misnamed(scope, binding, built);
        if (lost.isPresent()) {
            scope.report(path, lost.orElseThrow());
            return binding;
        }
        final var members = new LinkedHashMap<String, Binding>();
        final var selected = new LinkedHashMap<String, TypeUse>();
        final var before = scope.getErrors().size();
        binding.getMembers().forEach((name, member) -> member(scope, members, selected, name, member, built, path));
        final var ignored = new LinkedHashSet<String>();
        binding.getIgnored().forEach(name -> ignore(scope, members.keySet(), name, built, path)
                .ifPresent(ignored::add));
        // A wrong declaration of a part can be the reason why a mapping of equal names has no effect.
        final var faulty = scope.getErrors().size() > before;
        final var named = named(concat(binding.declaredMembers().stream(), binding.getIgnored().stream()), properties);
        final var equal = equalNames.supply(
                scope,
                new EqualNames.Request(binding.getFills(), supplies.open(named, properties), path, built.getName()));
        equal.getSupplied()
                .forEach(found -> supply(scope, members, selected, found.getProperty(), found.getBinding(), path));
        // A rejected declaration is missing from the tree, so its target would look like one without a supply.
        if (!scope.isRejected() && !equal.isBroken()) {
            ignored.addAll(supplies.report(scope, built, path, named, equal, faulty));
        }
        return new Binding(binding.getOptions(), members, binding.getSourcePath(), binding.isBound(), ignored, selected)
                .withBranches(binding.getBranches());
    }

    // Without the names of the constructor, a name that does not exist says nothing about the declarations.
    @VisibleForTesting
    Optional<String> misnamed(final Scope scope, final Binding binding, final Built built) {
        return exists(binding, built.getProperties())
                ? Optional.empty()
                : constructorNames.unknown(scope.getCtx(), built.getType(), built.getProperties());
    }

    // Whether each declared and each ignored name is a property.
    @VisibleForTesting
    boolean exists(final Binding binding, final List<Property> properties) {
        return concat(binding.declaredMembers().stream(), binding.getIgnored().stream())
                .allMatch(name -> match(name, properties).isPresent());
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
            final var full = scope.dotted(path, property.getName());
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

    // The canonical name of an ignored property, or empty if it cannot be left out.
    @VisibleForTesting
    Optional<String> ignore(
            final Scope scope,
            final Set<String> supplied,
            final String name,
            final Built built,
            final List<String> path) {
        final var property = match(name, built.getProperties());
        final var full = scope.dotted(path, name);
        final var below = concat(path.stream(), Stream.of(name)).collect(toUnmodifiableList());
        final var reason = property.map(found -> unusable(found, supplied, built.getName(), full))
                .orElseGet(() -> Optional.of("@Ignore names '" + full + "': " + unknown(scope, name, built, path)));
        reason.ifPresent(text -> scope.report(below, text));
        return reason.isPresent() ? Optional.empty() : property.map(Property::getName);
    }

    @VisibleForTesting
    Optional<String> unusable(
            final Property property, final Set<String> supplied, final String type, final String full) {
        if (supplied.contains(property.getName())) {
            return Optional.of("@Ignore names '" + full + "', which has a @Map or a @MapAll too. Remove one of them");
        }
        return property.isMandatory()
                ? Optional.of("@Ignore names '" + full + "', and " + type + " cannot be created without it. Add"
                        + " @Map(target = \"" + full + "\", ...) and remove it from @Ignore")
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

        // How a property of the target that nothing sets is reported.
        UnmappedLevel targetLevel;

        // What the check found that is no error.
        List<NameError> warnings;

        // The paths of the sequences that a target path goes into.
        Set<String> sequences = new LinkedHashSet<>();

        // The name of a member as the author writes it.
        @VisibleForTesting
        String dotted(final List<String> path, final String name) {
            return path.isEmpty() ? name : join(".", path) + "." + name;
        }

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

        // The warning stands where the error would stand.
        @VisibleForTesting
        void warn(final List<String> path, final String message) {
            warnings.add(new NameError(subjectOf(join(".", path)), message));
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
