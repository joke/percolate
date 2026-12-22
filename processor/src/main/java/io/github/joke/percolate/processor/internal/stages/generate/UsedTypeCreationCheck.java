package io.github.joke.percolate.processor.internal.stages.generate;

import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.model.UsedType;
import jakarta.inject.Inject;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static javax.lang.model.element.Modifier.ABSTRACT;
import static javax.lang.model.element.Modifier.PRIVATE;
import static javax.lang.model.element.Modifier.PUBLIC;
import static javax.lang.model.element.Modifier.STATIC;
import static javax.lang.model.element.NestingKind.MEMBER;
import static javax.lang.model.util.ElementFilter.constructorsIn;

// Proves that a component model which creates the used types can do so. The thin javax.lang.model leaf of that
// decision, covered end-to-end by the compile-based layer.
@CoverageIgnore
@RequiredArgsConstructor(onConstructor_ = @Inject)
final class UsedTypeCreationCheck {

    private final Elements elements;
    private final MapperTypeDecisions decisions;

    // Reports every used type that cannot be created, and returns whether there was none.
    @VisibleForTesting
    boolean check(final MapperContext ctx) {
        final var mapperType = ctx.getMapperType();
        var creatable = true;
        for (final var used : ctx.getUsedTypes()) {
            final var problem = problem(used, mapperType);
            problem.ifPresent(
                    message -> ctx.report(error(used.getPosition(), message).asPermanent()));
            creatable &= problem.isEmpty();
        }
        return creatable;
    }

    @VisibleForTesting
    Optional<String> problem(final UsedType used, final TypeElement mapperType) {
        final var type = used.getType();
        final var subject = "the default component model cannot create used type " + type.getQualifiedName() + ": ";
        final var cause = used.isMapper() ? implementationProblem(type, mapperType) : handwritten(type, mapperType);
        return cause.map(subject::concat);
    }

    @VisibleForTesting
    Optional<String> handwritten(final TypeElement type, final TypeElement mapperType) {
        return shapeProblem(type).or(() -> constructorProblem(type, mapperType));
    }

    // Why no instance of a type of this shape can exist on its own, or empty when one can.
    @VisibleForTesting
    Optional<String> shapeProblem(final TypeElement type) {
        if (isAbstractType(type)) {
            return Optional.of("it is an interface or an abstract class");
        }
        return isInner(type) ? Optional.of("it is an inner class") : Optional.empty();
    }

    @VisibleForTesting
    boolean isAbstractType(final TypeElement type) {
        return type.getKind().isInterface() || type.getModifiers().contains(ABSTRACT);
    }

    @VisibleForTesting
    boolean isInner(final TypeElement type) {
        return type.getNestingKind() == MEMBER && !type.getModifiers().contains(STATIC);
    }

    // A mapper's implementation that is already compiled must be creatable; one that this compilation still
    // generates is.
    @VisibleForTesting
    Optional<String> implementationProblem(final TypeElement usedMapper, final TypeElement mapperType) {
        final var packageName =
                elements.getPackageOf(usedMapper).getQualifiedName().toString();
        final var simpleName = decisions.implementationName(usedMapper.getSimpleName());
        final var implementation =
                elements.getTypeElement(packageName.isEmpty() ? simpleName : packageName + "." + simpleName);
        return implementation == null ? Optional.empty() : constructorProblem(implementation, mapperType);
    }

    @VisibleForTesting
    Optional<String> constructorProblem(final TypeElement type, final TypeElement mapperType) {
        final var samePackage = elements.getPackageOf(type).equals(elements.getPackageOf(mapperType));
        final var constructors = constructorsIn(type.getEnclosedElements());
        final var accessible = constructors.isEmpty()
                || constructors.stream()
                        .anyMatch(constructor -> constructor.getParameters().isEmpty()
                                && !constructor.getModifiers().contains(PRIVATE)
                                && (samePackage || constructor.getModifiers().contains(PUBLIC)));
        return accessible
                ? Optional.empty()
                : Optional.of(type.getQualifiedName() + " has no accessible constructor without parameters");
    }
}
