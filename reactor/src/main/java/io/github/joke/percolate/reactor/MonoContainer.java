package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;
import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The presence type reactor.core.publisher.Mono. Its value cannot be read without blocking, which only the module
// reactor-blocking does.
@AutoService(Extension.class)
@NoArgsConstructor
public final class MonoContainer implements Presence {

    static final String MONO = "reactor.core.publisher.Mono";

    // By name, so that the processor path needs no reactor-core.
    private static final ClassName TYPE = ClassName.get("reactor.core.publisher", "Mono");

    @Override
    public String typeName() {
        return MONO;
    }

    @Override
    public boolean acceptsNull() {
        return false;
    }

    @Override
    public Codegen wrap() {
        return code -> CodeBlock.of("$T.just($L)", TYPE, code.value());
    }

    @Override
    public Codegen ofNullable() {
        return code -> CodeBlock.of("$T.justOrEmpty($L)", TYPE, code.value());
    }

    @Override
    public Optional<Codegen> withDefault(final Codegen value) {
        return Optional.of(code -> CodeBlock.of("$L$Z.defaultIfEmpty($L)", code.value(), value.render(code)));
    }

    @Override
    public Codegen adopt(final Presence other) {
        return ofNullable()
                .after(other.asOptional()
                        .orElseGet(() -> optionalOf(other.valueOrNull().orElseThrow())));
    }

    @VisibleForTesting
    Codegen optionalOf(final Codegen value) {
        return code -> CodeBlock.of("$T.ofNullable($L)", Optional.class, value.render(code));
    }
}
