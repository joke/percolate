package io.github.joke.percolate.builtins;

import io.github.joke.percolate.spi.type.TypeUse;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import lombok.experimental.UtilityClass;

import static java.util.stream.Collectors.joining;
import static javax.lang.model.type.TypeKind.DECLARED;

// Composes the human-readable, fully-typed label a built-in strategy attaches to its
// io.github.joke.percolate.spi.conversion.Rule (which the debug views show). Type names are reduced to
// their simple form recursively (generic arguments included); a conversion reads as from→to with the glyph
// arrow. Best-effort for a debug label — never the basis of a behavioural decision.
@UtilityClass
public class Labels {

    public static final String ARROW = "→";

    // The simple name of the type of use, recursing into generic arguments. A use that was built without its parts
    // keeps the arguments of its type.
    public static String simple(final TypeUse use) {
        return simple(use.getType());
    }

    // A conversion label from→to of two uses.
    public static String conversion(final TypeUse from, final TypeUse to) {
        return conversion(from.getType(), to.getType());
    }

    // The simple name of type, recursing into generic arguments (e.g. Optional<Set<Address>>).
    public static String simple(final TypeMirror type) {
        if (type.getKind() != DECLARED) {
            return type.toString();
        }
        final var declared = (DeclaredType) type;
        final var name = declared.asElement().getSimpleName().toString();
        final var args = declared.getTypeArguments();
        if (args.isEmpty()) {
            return name;
        }
        return name + '<' + args.stream().map(Labels::simple).collect(joining(", ")) + '>';
    }

    // A conversion label from→to (e.g. int→long, int→Integer).
    public static String conversion(final TypeMirror from, final TypeMirror to) {
        return simple(from) + ARROW + simple(to);
    }
}
