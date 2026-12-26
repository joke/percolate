package io.github.joke.percolate.spi.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.TypeName;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.builtins.Labels.simple;

// The side-located convention: the builder is a separate type named <Target>Builder sitting beside the target
// rather than nested in it, constructed directly (new MyClassBuilder()), with setters named after the declared
// child and a no-arg build().
//
// The name is only where the search STARTS — the match is decided structurally, so a same-named type that is
// private, has no accessible no-arg constructor, or carries no build() producing the target simply does not
// match, and each property of a match still needs a supply.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class SideLocatedBuilder extends BuilderAssembly {

    private static final String SUFFIX = "Builder";
    private static final int PLACE = 2;

    @Override
    @VisibleForTesting
    protected Optional<TypeUse> builderFor(
            final TypeUse target, final TypeElement targetElement, final ResolveCtx ctx) {
        return Optional.ofNullable(ctx.typeElementNamed(builderName(targetElement)))
                .flatMap(builder -> builderOf(builder, target, ctx))
                .filter(builder -> hasNoArgConstructor(builder, ctx));
    }

    // The sibling builder's fully-qualified name: the target's own, suffixed. A nested target yields
    // com.example.Outer.InnerBuilder, which is exactly where a side-located builder for it would sit.
    @VisibleForTesting
    String builderName(final TypeElement targetElement) {
        return targetElement.getQualifiedName() + SUFFIX;
    }

    // The builder with the type arguments of the target, if it declares as many type parameters.
    @VisibleForTesting
    Optional<TypeUse> builderOf(final TypeElement builder, final TypeUse target, final ResolveCtx ctx) {
        final var parameters = builder.getTypeParameters().size();
        if (parameters == 0) {
            return Optional.of(nonNull(builder.asType()));
        }
        if (parameters != target.getArguments().size()) {
            return Optional.empty();
        }
        final var arguments = target.getArguments().toArray(TypeUse[]::new);
        final var mirrors = target.getArguments().stream().map(TypeUse::getType).toArray(TypeMirror[]::new);
        return Optional.of(nonNull(ctx.declaredType(builder, mirrors), arguments));
    }

    @VisibleForTesting
    boolean hasNoArgConstructor(final TypeUse builder, final ResolveCtx ctx) {
        return ctx.members(builder)
                .anyMatch(member ->
                        member.isConstructor() && member.getParameters().isEmpty());
    }

    @Override
    @VisibleForTesting
    protected CodeBlock entryCall(final TypeUse target, final TypeElement targetElement, final TypeUse builder) {
        return CodeBlock.of("new $T()", TypeName.get(builder.getType()));
    }

    @Override
    @VisibleForTesting
    protected String labelHead(final TypeElement targetElement, final TypeUse builder) {
        return "new " + simple(builder.getType());
    }

    @Override
    @VisibleForTesting
    protected boolean follows(final List<String> methods) {
        return true;
    }

    @Override
    @VisibleForTesting
    protected int rank() {
        return PLACE;
    }
}
