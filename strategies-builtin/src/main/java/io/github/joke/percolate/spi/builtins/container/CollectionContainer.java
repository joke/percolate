package io.github.joke.percolate.spi.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Collections;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.container.StreamContainer.STREAM;

// What List and Set share: they differ only by their names.
abstract class CollectionContainer implements Sequence {

    private final Wildcards wildcards = new Wildcards();
    private final Unmodifiables unmodifiables = new Unmodifiables();

    // The interface of the collection.
    @OverrideOnly
    protected abstract Class<?> collectionType();

    // The name of the factory of Collections for one element. It takes null, and an array as one element.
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

    // The type argument is necessary: without it, javac finds the class of the result in some places, such as a list in
    // an Optional. Not toList of the collectors, which does not promise that the result can be changed, and not toSet,
    // which also loses the order of the source.
    @Override
    public Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(intermediate)
                .filter(STREAM::equals)
                .map(name -> unmodifiables.applied(target, collect(elements, target, ctx), ctx));
    }

    @VisibleForTesting
    CodeBlock collect(final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        return CodeBlock.of(
                "$L$Z.<$T<$T>>collect($T::new, $T::add, $T::addAll)",
                elements,
                collectionType(),
                wildcards.targetContent(target.argument(0), ctx).getType(),
                copyType(),
                collectionType(),
                collectionType());
    }

    // A list and a set of one element refuse each change, so the value of a modifiable target goes into a new
    // collection. Their factories take null, and an array as one element.
    @Override
    public CodeBlock wrap(final CodeBlock value, final TypeUse target, final ResolveCtx ctx) {
        return unmodifiables.isWrapped(target, ctx)
                ? CodeBlock.of(
                        "$T.$L$N($L)", Collections.class, unmodifiables.typeArguments(target, ctx), singleton(), value)
                : CodeBlock.of("new $T<>($T.$N($L))", copyType(), Collections.class, singleton(), value);
    }

    @Override
    public Optional<CodeBlock> copy(final CodeBlock sequence, final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(unmodifiables.applied(target, CodeBlock.of("new $T<>($L)", copyType(), sequence), ctx));
    }
}
