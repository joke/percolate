package io.github.joke.percolate.processor;

import io.github.joke.percolate.spi.Extension;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.ServiceLoader;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Comparator.comparing;
import static java.util.stream.Collectors.toUnmodifiableList;

// The extensions of a compilation: one ServiceLoader call, and one instance of each registered class. They are ordered
// by their class names, so that the generated code and the errors are repeatable. The order has no effect on the
// selected plan.
@Singleton
@NoArgsConstructor(onConstructor_ = @Inject)
class Extensions {

    @Getter(lazy = true)
    private final List<Extension> all = load();

    // Each extension that has the role, in the same order. A class with two roles is in both lists with one instance.
    <T> List<T> of(final Class<T> role) {
        return getAll().stream().filter(role::isInstance).map(role::cast).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    List<Extension> load() {
        return ServiceLoader.load(Extension.class, ProcessorModule.class.getClassLoader()).stream()
                .sorted(comparing(provider -> provider.type().getName()))
                .map(ServiceLoader.Provider::get)
                .collect(toUnmodifiableList());
    }
}
