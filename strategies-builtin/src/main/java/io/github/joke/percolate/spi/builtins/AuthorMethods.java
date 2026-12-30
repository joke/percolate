package io.github.joke.percolate.spi.builtins;

import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ThisReceiver;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static javax.lang.model.element.Modifier.ABSTRACT;

// Whether the author has a method that gives a value of a type, whatever its parameters are. An abstract method of the
// mapper is none of the author, because percolate writes its body.
@NoArgsConstructor
public final class AuthorMethods {

    public boolean gives(final TypeMirror type, final ResolveCtx ctx) {
        final var methods = ctx.callableMethods();
        return methods != null && methods.producing(type).anyMatch(candidate -> !isGenerated(candidate));
    }

    @VisibleForTesting
    boolean isGenerated(final MethodCandidate candidate) {
        return candidate.getReceiver() instanceof ThisReceiver
                && candidate.getMethod().getMethod().getModifiers().contains(ABSTRACT);
    }
}
