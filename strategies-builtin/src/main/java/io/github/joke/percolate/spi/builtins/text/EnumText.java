package io.github.joke.percolate.spi.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TextForm;
import java.util.Optional;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.TypeUse.nonNull;

// The text of an enum is the name of its constant. It uses name(), because an enum can override toString().
@AutoService(Extension.class)
@NoArgsConstructor
public final class EnumText implements TextForm {

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isEnum(type);
    }

    // The constant itself, so that the generated code does not search for it.
    @Override
    public Optional<CodeBlock> literal(final String text, final TypeMirror type, final ResolveCtx ctx) {
        return ctx.members(nonNull(type))
                .filter(member -> member.getKind() == Member.Kind.ENUM_CONSTANT)
                .map(Member::getName)
                .filter(text::equals)
                .findFirst()
                .map(name -> CodeBlock.of("$L.$L", typeName(type), name));
    }

    @Override
    public Optional<Codegen> toText(final TypeMirror type, final ResolveCtx ctx) {
        return Optional.of(code -> CodeBlock.of("$L$Z.name()", code.value()));
    }

    @Override
    public Optional<Codegen> fromText(final TypeMirror type, final ResolveCtx ctx) {
        return Optional.of(code -> CodeBlock.of("$L.valueOf($L)", typeName(type), code.value()));
    }

    @VisibleForTesting
    CodeBlock typeName(final TypeMirror type) {
        return CodeBlock.of("$T", type);
    }
}
