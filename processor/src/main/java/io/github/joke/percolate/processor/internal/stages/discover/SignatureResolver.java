package io.github.joke.percolate.processor.internal.stages.discover;

import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import jakarta.inject.Inject;
import java.util.List;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.ExecutableType;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The one place a signature is resolved (design D2 of change resolve-generic-signatures): a method is read as a
// member of the type that contains it, so no later stage sees a type variable of a supertype. The thin
// javax.lang.model leaf of both discovery readers, covered end-to-end by the compile-based layer.
@CoverageIgnore
@RequiredArgsConstructor(onConstructor_ = @Inject)
final class SignatureResolver {

    private final Types types;

    @VisibleForTesting
    ResolvedMethod resolve(final TypeElement container, final ExecutableElement method) {
        final var signature = (ExecutableType) types.asMemberOf((DeclaredType) container.asType(), method);
        return new ResolvedMethod(
                method,
                signature.getReturnType(),
                List.copyOf(signature.getParameterTypes()),
                List.copyOf(signature.getThrownTypes()));
    }
}
