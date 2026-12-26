package io.github.joke.percolate.spi.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Collections;
import java.util.Optional;
import java.util.stream.Collectors;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;

import static io.github.joke.percolate.spi.builtins.container.StreamContainer.STREAM;

// What List and Set share: they differ only by their names.
abstract class CollectionContainer implements Sequence {

    // The interface of the collection, which also has the factory of.
    @OverrideOnly
    protected abstract Class<?> collectionType();

    // The name of the factory of Collectors.
    @OverrideOnly
    protected abstract String collector();

    // The name of the factory of Collections for one element that can be null.
    @OverrideOnly
    protected abstract String singleton();

    // The class of a copy. It keeps the order of the source.
    @OverrideOnly
    protected abstract Class<?> copyType();

    @Override
    public Optional<TypeElement> erasure(final ResolveCtx ctx) {
        return Optional.ofNullable(ctx.typeElementNamed(collectionType().getCanonicalName()));
    }

    @Override
    public String intermediate() {
        return STREAM;
    }

    @Override
    public CodeBlock open(final CodeBlock sequence) {
        return CodeBlock.of("$L$Z.stream()", sequence);
    }

    @Override
    public Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(CodeBlock.of("$L$Z.collect($T.$N())", elements, Collectors.class, collector()))
                .filter(code -> STREAM.equals(intermediate));
    }

    // of rejects null, and takes an array as a list of elements.
    @Override
    public CodeBlock wrap(final CodeBlock value, final TypeUse element, final ResolveCtx ctx) {
        if (element.isNullable()) {
            return CodeBlock.of("$T.$N($L)", Collections.class, singleton(), value);
        }
        return ctx.isArray(element.getType())
                ? CodeBlock.of("$T.<$T>of($L)", collectionType(), element.getType(), value)
                : CodeBlock.of("$T.of($L)", collectionType(), value);
    }

    @Override
    public Optional<CodeBlock> copy(final CodeBlock sequence) {
        return Optional.of(CodeBlock.of("new $T<>($L)", copyType(), sequence));
    }
}
