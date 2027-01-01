package io.github.joke.percolate.builtins.container;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Collections;
import java.util.Optional;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.container.StreamContainer.STREAM;
import static io.github.joke.percolate.spi.code.Codegen.inferred;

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
    public String typeName() {
        return collectionType().getCanonicalName();
    }

    @Override
    public String intermediate() {
        return STREAM;
    }

    @Override
    public Codegen open() {
        return code -> CodeBlock.of("$L$Z.stream()", code.value());
    }

    @Override
    public Optional<Codegen> close(final String intermediate, final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(intermediate)
                .filter(STREAM::equals)
                .map(name -> code -> unmodifiables.applied(target, collect(code.value(), target, ctx), ctx));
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
    // A wrapper of Collections names its type arguments. Without one, the diamond takes its type from the place.
    @Override
    public Codegen wrap(final TypeUse target, final ResolveCtx ctx) {
        return unmodifiables.isWrapped(target, ctx)
                ? code -> CodeBlock.of(
                        "$T.$L$N($L)",
                        Collections.class,
                        unmodifiables.typeArguments(target, ctx),
                        singleton(),
                        code.value())
                : inferred(code ->
                        CodeBlock.of("new $T<>($T.$N($L))", copyType(), Collections.class, singleton(), code.value()));
    }

    @Override
    public Optional<Codegen> copy(final TypeUse target, final ResolveCtx ctx) {
        final Codegen copy =
                code -> unmodifiables.applied(target, CodeBlock.of("new $T<>($L)", copyType(), code.value()), ctx);
        return Optional.of(unmodifiables.isWrapped(target, ctx) ? copy : inferred(copy));
    }
}
