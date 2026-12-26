package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.processor.nullability.NullnessRelation;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Comparator.comparing;
import static java.util.stream.IntStream.range;

// A type can inherit one method from two supertypes. Both declarations are then one method of the type, and one of
// them must satisfy both: its result fits each declared result, and it takes each value that a declaration takes.
// Discovery asks here both for the abstract methods and for the callable ones, so that both keep the same
// declaration.
@RequiredArgsConstructor(onConstructor_ = @Inject)
final class SharedSignatures {

    private final Types types;
    private final NullabilityResolver nullness;
    private final NullnessRelation relation;

    // The methods that are one method, together, in the order of their first declaration.
    @VisibleForTesting
    List<List<ResolvedMethod>> groups(final List<ResolvedMethod> methods) {
        final var groups = new ArrayList<List<ResolvedMethod>>();
        methods.forEach(method -> groups.stream()
                .filter(group -> isSame(group.get(0), method))
                .findFirst()
                .ifPresentOrElse(group -> group.add(method), () -> groups.add(new ArrayList<>(List.of(method)))));
        return groups;
    }

    // Whether two methods of one receiver are one method: the same name and the same parameter types.
    @VisibleForTesting
    boolean isSame(final ResolvedMethod first, final ResolvedMethod second) {
        final var firstParameters = first.getParameterTypes();
        final var secondParameters = second.getParameterTypes();
        return first.getMethod()
                        .getSimpleName()
                        .toString()
                        .equals(second.getMethod().getSimpleName().toString())
                && firstParameters.size() == secondParameters.size()
                && range(0, firstParameters.size())
                        .allMatch(i -> types.isSameType(firstParameters.get(i), secondParameters.get(i)));
    }

    // The declaration that satisfies all of them. The name of the declaring type decides between equal ones, so the
    // order of the declarations has no meaning.
    @VisibleForTesting
    Optional<ResolvedMethod> satisfyingAll(final List<ResolvedMethod> declarations) {
        return declarations.stream()
                .sorted(comparing(method -> String.valueOf(method.getMethod().getEnclosingElement())))
                .filter(candidate -> declarations.stream().allMatch(other -> satisfies(candidate, other)))
                .findFirst();
    }

    @VisibleForTesting
    boolean satisfies(final ResolvedMethod candidate, final ResolvedMethod other) {
        return candidate.equals(other) || (hasFittingResult(candidate, other) && takesAllOf(candidate, other));
    }

    @VisibleForTesting
    boolean hasFittingResult(final ResolvedMethod candidate, final ResolvedMethod other) {
        return types.isAssignable(candidate.getReturnType(), other.getReturnType())
                && relation.fits(result(candidate), result(other));
    }

    @VisibleForTesting
    boolean takesAllOf(final ResolvedMethod candidate, final ResolvedMethod other) {
        return range(0, candidate.getParameterTypes().size())
                .allMatch(i -> relation.fits(parameter(other, i), parameter(candidate, i)));
    }

    @VisibleForTesting
    TypeUse result(final ResolvedMethod method) {
        return use(method.getReturnType(), method);
    }

    @VisibleForTesting
    TypeUse parameter(final ResolvedMethod method, final int index) {
        return nullness.resolve(
                method.getParameterTypes().get(index),
                method.getMethod().getParameters().get(index));
    }

    @VisibleForTesting
    TypeUse use(final TypeMirror type, final ResolvedMethod method) {
        return nullness.resolve(type, method.getMethod());
    }
}
