package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Container;
import io.github.joke.percolate.spi.NonNullContent;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;

// The presence type reactor.core.publisher.Mono. Its value cannot be read without blocking, which only the module
// reactor-blocking does.
@AutoService({Container.class, NonNullContent.class})
@NoArgsConstructor
public final class MonoContainer implements Presence, NonNullContent {

    static final String MONO = "reactor.core.publisher.Mono";

    // By name, so that the processor path needs no reactor-core.
    private static final ClassName TYPE = ClassName.get("reactor.core.publisher", "Mono");

    // A Mono never emits null.
    @Override
    public Set<String> typeNames() {
        return Set.of(MONO);
    }

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isType(type, MONO);
    }

    @Override
    public Optional<TypeElement> erasure(final ResolveCtx ctx) {
        return Optional.ofNullable(ctx.typeElementNamed(MONO));
    }

    @Override
    public Nullability contentNullness() {
        return NON_NULL;
    }

    @Override
    public CodeBlock wrap(final CodeBlock value) {
        return CodeBlock.of("$T.just($L)", TYPE, value);
    }

    @Override
    public CodeBlock ofNullable(final CodeBlock value) {
        return CodeBlock.of("$T.justOrEmpty($L)", TYPE, value);
    }

    // Mono.justOrEmpty also takes an Optional.
    @Override
    public CodeBlock adopt(final Presence other, final CodeBlock value) {
        return other.asOptional(value).map(this::ofNullable).orElseGet(() -> Presence.super.adopt(other, value));
    }
}
