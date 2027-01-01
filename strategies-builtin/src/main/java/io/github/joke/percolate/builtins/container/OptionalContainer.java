package io.github.joke.percolate.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;
import java.util.Optional;
import lombok.NoArgsConstructor;

// The presence type java.util.Optional.
@AutoService(Extension.class)
@NoArgsConstructor
public final class OptionalContainer implements Presence {

    static final String OPTIONAL = "java.util.Optional";

    @Override
    public String typeName() {
        return OPTIONAL;
    }

    @Override
    public boolean acceptsNull() {
        return true;
    }

    @Override
    public Codegen wrap() {
        return ofNullable();
    }

    @Override
    public Codegen ofNullable() {
        return code -> CodeBlock.of("$T.ofNullable($L)", Optional.class, code.value());
    }

    @Override
    public Optional<Codegen> valueOrNull() {
        return Optional.of(code -> CodeBlock.of("$L$Z.orElse(null)", code.value()));
    }

    @Override
    public Optional<Codegen> withDefault(final Codegen value) {
        return Optional.of(
                code -> CodeBlock.of("$L$Z.or(() -> $T.of($L))", code.value(), Optional.class, value.render(code)));
    }

    @Override
    public Optional<Codegen> asOptional() {
        return Optional.of(CodeContext::value);
    }
}
