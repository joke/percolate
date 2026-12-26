package io.github.joke.percolate.spi.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The fluent convention: a static no-arg builder() on the target, setters named exactly after the property,
// and a no-arg build(). Covers Lombok @Builder, AutoValue, and most hand-written builders. Everything structural
// lives in BuilderAssembly; this class is only the convention.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class FluentBuilder extends BuilderAssembly {

    private static final String ENTRY = "builder";

    @Override
    @VisibleForTesting
    protected Optional<TypeUse> builderFor(
            final TypeUse target, final TypeElement targetElement, final ResolveCtx ctx) {
        return staticFactoryBuilder(target, ENTRY, ctx);
    }

    @Override
    @VisibleForTesting
    protected CodeBlock entryCall(final TypeUse target, final TypeElement targetElement, final TypeUse builder) {
        return factoryCall(target, targetElement, ENTRY);
    }

    @Override
    @VisibleForTesting
    protected String labelHead(final TypeElement targetElement, final TypeUse builder) {
        return targetElement.getSimpleName() + "." + ENTRY;
    }

    // A builder whose methods all start with "with" follows that convention instead.
    @Override
    @VisibleForTesting
    protected boolean follows(final List<String> methods) {
        return methods.isEmpty()
                || !methods.stream().allMatch(name -> prefixed("with", name).isPresent());
    }

    @Override
    @VisibleForTesting
    protected int rank() {
        return 0;
    }
}
