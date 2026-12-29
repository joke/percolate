package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TextForm;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;

import static io.github.joke.percolate.spi.CompilerOption.oneOf;

/** Test-only: a form for no type, with an option. No service file of the tests names it. */
public final class MoneySymbolForm implements TextForm {

    @Override
    public Stream<CompilerOption> options() {
        return Stream.of(oneOf("money.symbol", "code", "sign"));
    }

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return false;
    }

    @Override
    public Optional<CodeBlock> literal(final String text, final TypeMirror type, final ResolveCtx ctx) {
        return Optional.empty();
    }
}
