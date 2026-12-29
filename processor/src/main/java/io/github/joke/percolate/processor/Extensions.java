package io.github.joke.percolate.processor;

import io.github.joke.percolate.spi.Extension;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Comparator.comparing;
import static java.util.Objects.requireNonNullElse;
import static java.util.stream.Collectors.toUnmodifiableList;

// The extensions of a compilation: one ServiceLoader call, and one instance of each registered class. They are ordered
// by their class names, so that the generated code and the errors are repeatable. The order has no effect on the
// selected plan.
@Singleton
@NoArgsConstructor(onConstructor_ = @Inject)
class Extensions {

    @Getter(lazy = true)
    private final Loaded loaded = load();

    @VisibleForTesting
    List<Extension> getAll() {
        return getLoaded().getAll();
    }

    // What a constructor threw, by the name of its class.
    @VisibleForTesting
    Map<String, Throwable> getFailures() {
        return getLoaded().getFailures();
    }

    // Each extension that has the role, in the same order. A class with two roles is in both lists with one instance.
    @VisibleForTesting
    <T> List<T> of(final Class<T> role) {
        return getAll().stream().filter(role::isInstance).map(role::cast).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    Loaded load() {
        final var loaded = new Loaded(new ArrayList<>(), new LinkedHashMap<>());
        ServiceLoader.load(Extension.class, ProcessorModule.class.getClassLoader()).stream()
                .sorted(comparing(provider -> provider.type().getName()))
                .forEach(provider -> create(provider, loaded));
        return loaded;
    }

    // Creates the extension of provider. The class is known before the instance, so a failure names it.
    @VisibleForTesting
    void create(final ServiceLoader.Provider<Extension> provider, final Loaded into) {
        try {
            into.getAll().add(provider.get());
        } catch (final ServiceConfigurationError e) {
            into.getFailures().put(provider.type().getName(), requireNonNullElse(e.getCause(), e));
        }
    }

    @Value
    static class Loaded {
        List<Extension> all;
        Map<String, Throwable> failures;
    }
}
