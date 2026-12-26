package io.github.joke.percolate.spi.builtins;

import io.github.joke.percolate.Ambient;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ThisReceiver;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static javax.lang.model.element.Modifier.ABSTRACT;

// Whether the author has a method for a pair of types. The nullness is ignored: a method that does not fit because of
// it is an error of the mapper, which a built-in conversion must not hide. A method that returns a narrower type, such
// as Short for an int, is one for a different pair. An abstract method of the mapper is none of the author, because
// percolate writes its body.
@NoArgsConstructor
public final class AuthorMethods {

    private static final int ONE = 1;

    public boolean converts(final TypeMirror source, final TypeMirror target, final ResolveCtx ctx) {
        final var methods = ctx.callableMethods();
        return methods != null
                && methods.producing(target)
                        .filter(candidate -> !isGenerated(candidate) && returns(candidate, target, ctx))
                        .anyMatch(candidate -> accepts(candidate, source, ctx));
    }

    // Whether a method of the author gives a value of type, whatever its parameters are.
    public boolean gives(final TypeMirror type, final ResolveCtx ctx) {
        final var methods = ctx.callableMethods();
        return methods != null && methods.producing(type).anyMatch(candidate -> !isGenerated(candidate));
    }

    @VisibleForTesting
    boolean isGenerated(final MethodCandidate candidate) {
        return candidate.getReceiver() instanceof ThisReceiver
                && candidate.getMethod().getMethod().getModifiers().contains(ABSTRACT);
    }

    // Whether the result is target or its box: the result fits target, and target fits the result.
    @VisibleForTesting
    boolean returns(final MethodCandidate candidate, final TypeMirror target, final ResolveCtx ctx) {
        return ctx.isAssignable(target, candidate.getMethod().getReturnType());
    }

    // Whether exactly one parameter is not @Ambient, and it takes the source.
    @VisibleForTesting
    boolean accepts(final MethodCandidate candidate, final TypeMirror source, final ResolveCtx ctx) {
        final var method = candidate.getMethod();
        final var parameters = method.getMethod().getParameters();
        final var mapped = range(0, parameters.size())
                .filter(index -> parameters.get(index).getAnnotation(Ambient.class) == null)
                .mapToObj(index -> method.getParameterTypes().get(index))
                .collect(toUnmodifiableList());
        return mapped.size() == ONE && ctx.isAssignable(source, mapped.get(0));
    }
}
