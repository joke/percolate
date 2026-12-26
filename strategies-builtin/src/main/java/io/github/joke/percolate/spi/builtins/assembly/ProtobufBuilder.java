package io.github.joke.percolate.spi.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The protobuf convention: a static no-arg newBuilder() on the target, setters named setX, and a no-arg build().
// It differs from FluentBuilder on both naming axes, which is what proves the archetype is not secretly
// Lombok-shaped.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class ProtobufBuilder extends BuilderAssembly {

    private static final String ENTRY = "newBuilder";
    private static final int PLACE = 1;

    @Override
    @VisibleForTesting
    protected Optional<TypeElement> builderFor(final TypeElement targetElement, final ResolveCtx ctx) {
        return staticFactoryBuilder(targetElement, ENTRY, ctx);
    }

    @Override
    @VisibleForTesting
    protected CodeBlock entryCall(final TypeElement targetElement, final TypeElement builderElement) {
        return CodeBlock.of("$T.$N()", ClassName.get(targetElement), ENTRY);
    }

    @Override
    @VisibleForTesting
    protected String labelHead(final TypeElement targetElement, final TypeElement builderElement) {
        return targetElement.getSimpleName() + "." + ENTRY;
    }

    @Override
    @VisibleForTesting
    protected Optional<String> property(final String method) {
        return prefixed("set", method);
    }

    @Override
    @VisibleForTesting
    protected boolean follows(final List<String> methods) {
        return methods.stream().anyMatch(name -> property(name).isPresent());
    }

    @Override
    @VisibleForTesting
    protected int rank() {
        return PLACE;
    }
}
