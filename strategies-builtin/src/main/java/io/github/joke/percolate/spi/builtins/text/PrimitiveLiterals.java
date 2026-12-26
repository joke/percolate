package io.github.joke.percolate.spi.builtins.text;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import javax.lang.model.type.TypeKind;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static java.lang.String.format;
import static javax.lang.model.type.TypeKind.BOOLEAN;
import static javax.lang.model.type.TypeKind.BYTE;
import static javax.lang.model.type.TypeKind.CHAR;
import static javax.lang.model.type.TypeKind.DOUBLE;
import static javax.lang.model.type.TypeKind.FLOAT;
import static javax.lang.model.type.TypeKind.LONG;
import static javax.lang.model.type.TypeKind.SHORT;

// The literal of a text for a primitive type. It is strict and lossless: a char is exactly one character, a boolean is
// "true" or "false", a number that is out of range has no literal, and the text is never trimmed.
@NoArgsConstructor
class PrimitiveLiterals {

    private static final int SINGLE_CHAR_LENGTH = 1;
    private static final int FIRST_PRINTABLE = 0x20;
    private static final int LAST_PRINTABLE = 0x7e;

    private static final Set<String> BOOLEAN_LITERALS = Set.of("true", "false");

    // The escapes of the characters that a char literal cannot have as they are.
    private static final Map<Character, String> CHAR_ESCAPES = Map.of(
            '\'', "\\'",
            '\\', "\\\\",
            '\n', "\\n",
            '\r', "\\r",
            '\t', "\\t",
            '\b', "\\b",
            '\f', "\\f");

    private final Map<TypeKind, Function<String, Optional<CodeBlock>>> literals = Map.of(
            BOOLEAN,
            this::booleanLiteral,
            BYTE,
            this::byteLiteral,
            SHORT,
            this::shortLiteral,
            TypeKind.INT,
            this::intLiteral,
            LONG,
            this::longLiteral,
            CHAR,
            this::charLiteral,
            FLOAT,
            this::floatLiteral,
            DOUBLE,
            this::doubleLiteral);

    @VisibleForTesting
    Optional<CodeBlock> literal(final String text, final TypeKind kind) {
        return Optional.ofNullable(literals.get(kind)).flatMap(literal -> literal.apply(text));
    }

    @VisibleForTesting
    Optional<CodeBlock> booleanLiteral(final String text) {
        return BOOLEAN_LITERALS.contains(text) ? Optional.of(CodeBlock.of("$L", text)) : Optional.empty();
    }

    @VisibleForTesting
    Optional<CodeBlock> byteLiteral(final String text) {
        return integral(text, Byte.MIN_VALUE, Byte.MAX_VALUE, "(byte) ", "");
    }

    @VisibleForTesting
    Optional<CodeBlock> shortLiteral(final String text) {
        return integral(text, Short.MIN_VALUE, Short.MAX_VALUE, "(short) ", "");
    }

    @VisibleForTesting
    Optional<CodeBlock> intLiteral(final String text) {
        return integral(text, Integer.MIN_VALUE, Integer.MAX_VALUE, "", "");
    }

    @VisibleForTesting
    Optional<CodeBlock> longLiteral(final String text) {
        return integral(text, Long.MIN_VALUE, Long.MAX_VALUE, "", "L");
    }

    @VisibleForTesting
    Optional<CodeBlock> floatLiteral(final String text) {
        return parseFloat(text).filter(Float::isFinite).map(value -> CodeBlock.of("$L", value + "f"));
    }

    @VisibleForTesting
    Optional<CodeBlock> doubleLiteral(final String text) {
        return parseDouble(text).filter(Double::isFinite).map(value -> CodeBlock.of("$L", value.toString()));
    }

    @VisibleForTesting
    Optional<CodeBlock> charLiteral(final String text) {
        if (text.length() != SINGLE_CHAR_LENGTH) {
            return Optional.empty();
        }
        return Optional.of(CodeBlock.of("$L", "'" + escape(text.charAt(0)) + "'"));
    }

    @VisibleForTesting
    Optional<CodeBlock> integral(
            final String text, final long min, final long max, final String castPrefix, final String suffix) {
        final var value = parseLong(text);
        if (value == null || value < min || value > max) {
            return Optional.empty();
        }
        return Optional.of(CodeBlock.of("$L", castPrefix + value + suffix));
    }

    @VisibleForTesting
    Optional<Float> parseFloat(final String text) {
        try {
            return Optional.of(Float.parseFloat(text));
        } catch (final NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    @VisibleForTesting
    Optional<Double> parseDouble(final String text) {
        try {
            return Optional.of(Double.parseDouble(text));
        } catch (final NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    @VisibleForTesting
    @Nullable
    Long parseLong(final String text) {
        try {
            return Long.parseLong(text);
        } catch (final NumberFormatException ignored) {
            return null;
        }
    }

    @VisibleForTesting
    String escape(final char c) {
        final var known = CHAR_ESCAPES.get(c);
        if (known != null) {
            return known;
        }
        if (c < FIRST_PRINTABLE || c > LAST_PRINTABLE) {
            return format("\\u%04x", (int) c);
        }
        return String.valueOf(c);
    }
}
