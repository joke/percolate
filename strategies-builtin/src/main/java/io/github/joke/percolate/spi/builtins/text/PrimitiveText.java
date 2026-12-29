package io.github.joke.percolate.spi.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TextForm;
import java.util.Map;
import java.util.Optional;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static javax.lang.model.type.TypeKind.BOOLEAN;
import static javax.lang.model.type.TypeKind.BYTE;
import static javax.lang.model.type.TypeKind.CHAR;
import static javax.lang.model.type.TypeKind.DOUBLE;
import static javax.lang.model.type.TypeKind.FLOAT;
import static javax.lang.model.type.TypeKind.LONG;
import static javax.lang.model.type.TypeKind.SHORT;

// The eight primitive types and their wrappers. A text never becomes a boolean or a char: Boolean.parseBoolean("yes")
// gives false without an error.
@AutoService(Extension.class)
@NoArgsConstructor
public final class PrimitiveText implements TextForm {

    private static final Map<TypeKind, Class<?>> WRAPPERS = Map.of(
            BOOLEAN,
            Boolean.class,
            BYTE,
            Byte.class,
            SHORT,
            Short.class,
            CHAR,
            Character.class,
            TypeKind.INT,
            Integer.class,
            LONG,
            Long.class,
            FLOAT,
            Float.class,
            DOUBLE,
            Double.class);

    private static final Map<String, TypeKind> WRAPPED = Map.of(
            "java.lang.Boolean", BOOLEAN,
            "java.lang.Byte", BYTE,
            "java.lang.Short", SHORT,
            "java.lang.Character", CHAR,
            "java.lang.Integer", TypeKind.INT,
            "java.lang.Long", LONG,
            "java.lang.Float", FLOAT,
            "java.lang.Double", DOUBLE);

    // The method of the wrapper that gives the primitive value of a text.
    private static final Map<TypeKind, String> PARSERS = Map.of(
            BYTE,
            "parseByte",
            SHORT,
            "parseShort",
            TypeKind.INT,
            "parseInt",
            LONG,
            "parseLong",
            FLOAT,
            "parseFloat",
            DOUBLE,
            "parseDouble");

    private final PrimitiveLiterals literals = new PrimitiveLiterals();

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return valueKind(ctx.kind(type), type, ctx).isPresent();
    }

    // The literal of a wrapper is the literal of its primitive type, boxed.
    @Override
    public Optional<CodeBlock> literal(final String text, final TypeMirror type, final ResolveCtx ctx) {
        final var kind = ctx.kind(type);
        return valueKind(kind, type, ctx).flatMap(value -> literals.literal(text, value)
                .map(literal -> value == kind ? literal : boxed(value, literal)));
    }

    @Override
    public Optional<Codegen> toText(final TypeMirror type, final ResolveCtx ctx) {
        return Optional.of(code -> CodeBlock.of("$T.valueOf($L)", String.class, code.value()));
    }

    @Override
    public Optional<Codegen> fromText(final TypeMirror type, final ResolveCtx ctx) {
        final var kind = ctx.kind(type);
        return valueKind(kind, type, ctx).flatMap(value -> Optional.ofNullable(PARSERS.get(value))
                .map(parser -> code -> CodeBlock.of(
                        "$T.$L($L)", WRAPPERS.get(value), value == kind ? parser : "valueOf", code.value())));
    }

    // The kind of the primitive type that type is or wraps, or empty.
    @VisibleForTesting
    Optional<TypeKind> valueKind(final TypeKind kind, final TypeMirror type, final ResolveCtx ctx) {
        return WRAPPERS.containsKey(kind)
                ? Optional.of(kind)
                : Optional.ofNullable(WRAPPED.get(ctx.qualifiedName(type)));
    }

    @VisibleForTesting
    CodeBlock boxed(final TypeKind kind, final CodeBlock literal) {
        return CodeBlock.of("$T.valueOf($L)", WRAPPERS.get(kind), literal);
    }
}
