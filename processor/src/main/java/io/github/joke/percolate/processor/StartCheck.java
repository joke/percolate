package io.github.joke.percolate.processor;

import io.github.joke.percolate.processor.internal.stages.ExtensionGuard;
import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.accessor.Accessor;
import io.github.joke.percolate.spi.construction.Construction;
import io.github.joke.percolate.spi.container.Container;
import io.github.joke.percolate.spi.container.Presence;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.processing.Messager;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.processor.ProcessorOptions.CLASSES_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.DEBUG_GRAPHS;
import static io.github.joke.percolate.processor.ProcessorOptions.DOC_TAGS;
import static io.github.joke.percolate.processor.ProcessorOptions.HELPERS_STATIC;
import static io.github.joke.percolate.processor.ProcessorOptions.HELPERS_VISIBILITY;
import static io.github.joke.percolate.processor.ProcessorOptions.LOCALS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.LOCALS_VAR;
import static io.github.joke.percolate.processor.ProcessorOptions.METHODS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.NULLNESS_DEFAULT;
import static io.github.joke.percolate.processor.ProcessorOptions.NULLNESS_UNREADABLE;
import static io.github.joke.percolate.processor.ProcessorOptions.PARAMETERS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.UNMAPPED_SOURCE;
import static io.github.joke.percolate.processor.ProcessorOptions.UNMAPPED_TARGET;
import static io.github.joke.percolate.spi.CompilerOption.oneOf;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;
import static javax.tools.Diagnostic.Kind.ERROR;

// The check before the first mapper, one time for each compilation. Each extension can be created, has a role and can
// state its options, and each container has one kind. Each option has a value that it takes, so a spelling mistake
// never selects a default. After an error percolate generates no mapper.
@Singleton
@RequiredArgsConstructor(onConstructor_ = @Inject)
class StartCheck {

    private static final List<Class<? extends Extension>> ROLES = List.of(
            Conversion.class,
            RuleStrategy.class,
            Accessor.class,
            Construction.class,
            Sequence.class,
            Presence.class,
            TextForm.class,
            DirectiveReader.class);

    private final Extensions extensions;
    private final ExtensionGuard guard;
    private final Messager messager;
    private final Set<String> declaredNames = new LinkedHashSet<>();

    // The names of the options that extensions declare. Empty before the check.
    @VisibleForTesting
    Set<String> extensionOptions() {
        return Set.copyOf(declaredNames);
    }

    // Reports each problem, and gives whether there is none.
    @VisibleForTesting
    boolean check(final Map<String, String> options) {
        final var problems = new ArrayList<String>();
        extensions.getFailures().forEach((name, thrown) -> problems.add(guard.failure(name, thrown)));
        final var declared = extensions.getAll().stream()
                .flatMap(extension -> checked(extension, options, problems))
                .collect(toUnmodifiableList());
        declared.forEach(option -> declaredNames.add(option.getName()));
        values(own(), options).forEach(problems::add);
        problems.stream().distinct().forEach(problem -> messager.printMessage(ERROR, problem));
        return problems.isEmpty();
    }

    // Adds what is wrong with extension to problems, and gives its options.
    @VisibleForTesting
    Stream<CompilerOption> checked(
            final Extension extension, final Map<String, String> options, final List<String> problems) {
        role(extension).ifPresent(problems::add);
        kinds(extension).ifPresent(problems::add);
        container(extension, problems);
        final var declared = options(extension, problems);
        accepted(extension, declared, options, problems);
        return declared.stream();
    }

    // The option of an extension decides with code of the extension which values it takes.
    @VisibleForTesting
    void accepted(
            final Extension extension,
            final List<CompilerOption> declared,
            final Map<String, String> options,
            final List<String> problems) {
        guard.attempt(
                        () -> values(declared.stream(), options).collect(toUnmodifiableList()),
                        thrown ->
                                problems.add(guard.failure(extension.getClass().getName(), thrown)))
                .ifPresent(problems::addAll);
    }

    @VisibleForTesting
    Optional<String> role(final Extension extension) {
        return ROLES.stream().anyMatch(role -> role.isInstance(extension))
                ? Optional.empty()
                : Optional.of("the extension " + extension.getClass().getName() + " has no role. Implement one of "
                        + ROLES.stream().map(Class::getSimpleName).collect(joining(", ")));
    }

    @VisibleForTesting
    Optional<String> kinds(final Extension extension) {
        return extension instanceof Sequence && extension instanceof Presence
                ? Optional.of("the extension " + extension.getClass().getName()
                        + " is a Sequence and a Presence. A container has one kind")
                : Optional.empty();
    }

    // The engine asks a container for its type name and for null elements before and during the search, so a failure
    // is reported here.
    @VisibleForTesting
    void container(final Extension extension, final List<String> problems) {
        if (extension instanceof Container) {
            guard.attempt(
                    () -> statements((Container) extension),
                    thrown -> problems.add(guard.failure(extension.getClass().getName(), thrown)));
        }
    }

    @VisibleForTesting
    String statements(final Container container) {
        final var takesNull = container instanceof Sequence && ((Sequence) container).acceptsNullElements();
        return container.typeName() + takesNull;
    }

    @VisibleForTesting
    List<CompilerOption> options(final Extension extension, final List<String> problems) {
        return guard.attempt(
                        () -> extension.options().collect(toUnmodifiableList()),
                        thrown ->
                                problems.add(guard.failure(extension.getClass().getName(), thrown)))
                .orElseGet(List::of);
    }

    @VisibleForTesting
    Stream<String> values(final Stream<CompilerOption> declared, final Map<String, String> options) {
        return declared.filter(option -> options.containsKey(option.getName()))
                .filter(option -> !option.accepts(options.get(option.getName())))
                .map(option -> problem(option, options.get(option.getName())));
    }

    @VisibleForTesting
    String problem(final CompilerOption option, final @Nullable String value) {
        final var given = value == null ? "no value" : "the value '" + value + "'";
        return "the option " + option.getName() + " has " + given + ". It takes " + option.getValues();
    }

    // The options that the engine reads itself. An unknown component model is an error where the class is made.
    @VisibleForTesting
    Stream<CompilerOption> own() {
        return concat(
                Stream.of(
                                DEBUG_GRAPHS,
                                LOCALS_FINAL,
                                LOCALS_VAR,
                                PARAMETERS_FINAL,
                                METHODS_FINAL,
                                CLASSES_FINAL,
                                DOC_TAGS,
                                HELPERS_STATIC)
                        .map(CompilerOption::flag),
                Stream.of(
                        oneOf(NULLNESS_DEFAULT, "nonnull", "nullable"),
                        oneOf(NULLNESS_UNREADABLE, "error", "ignore"),
                        oneOf(HELPERS_VISIBILITY, "private", "package", "protected", "public"),
                        oneOf(UNMAPPED_TARGET, "error", "warn", "ignore"),
                        oneOf(UNMAPPED_SOURCE, "error", "warn", "ignore")));
    }
}
