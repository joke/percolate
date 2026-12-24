package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.NonNullContent;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ScopeCodegen;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NULLABLE;

// The java.util.Optional presence container. It supplies no collect and no iterate: an Optional is presence and not a
// sequence, so an empty one never disappears from a list without an error. .mapPresence() maps the wrapped value
// (opt.map) as a functor lift; .wrap() lifts a scalar via ofNullable; .unwrap() gives null for an empty one.
@AutoService({ExpansionStrategy.class, NonNullContent.class})
@NoArgsConstructor
public final class OptionalContainer extends StreamContainer implements NonNullContent {

    static final String OPTIONAL = "java.util.Optional";

    @Override
    public Set<String> typeNames() {
        return Set.of(OPTIONAL);
    }

    @Override
    @VisibleForTesting
    protected boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isOptional(type);
    }

    @Override
    @VisibleForTesting
    protected TypeUse element(final TypeUse type, final ResolveCtx ctx) {
        return type.argument(0);
    }

    @Override
    @VisibleForTesting
    protected Optional<TypeElement> kindErasure(final ResolveCtx ctx) {
        return Optional.ofNullable(ctx.typeElementNamed(OPTIONAL));
    }

    @Override
    public Optional<UnarySnippet> wrap() {
        return Optional.of(scalar -> CodeBlock.of("$T.ofNullable($L)", Optional.class, scalar));
    }

    @Override
    @VisibleForTesting
    protected Nullability wrapNullness() {
        return NULLABLE;
    }

    @Override
    public Optional<UnarySnippet> unwrap() {
        return Optional.of(wrapper -> CodeBlock.of("$L$Z.orElse(null)", wrapper));
    }

    @Override
    public Optional<ScopeCodegen> mapPresence() {
        return Optional.of((operand, var, body) -> CodeBlock.of("$L$Z.map($N -> $L)", operand, var, body));
    }
}
