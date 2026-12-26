package io.github.joke.percolate.spi.builtins.assembly;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.IncomingValues;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.builtins.Labels;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Rule.Kind.BUILD;
import static io.github.joke.percolate.spi.builtins.assembly.ConstructionPreference.CONSTRUCTOR;
import static io.github.joke.percolate.spi.builtins.assembly.ConstructionPreference.weightOf;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;

// Creates the target type with one of its constructors: one rule with one member premise for each parameter, named
// after
// the parameter and with the type use of the parameter. A constructor is a candidate only if the names of its
// parameters
// are exactly the declared members of the goal. So a constructor without parameters never replaces the mapping that the
// author declared, and the assembly never goes on without end.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class ConstructorCall implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var targetType = goal.target();
        final var typeElement = ctx.asTypeElement(targetType.getType()).orElse(null);
        if (typeElement == null) {
            return Stream.empty();
        }
        final var declared = goal.members();
        if (declared.isEmpty()) {
            // A leaf demand (no declared children) is never assembled: a zero-arg constructor must not vacuously
            // satisfy it (no silent sourcing). Assembly fires only for a target level with declared children.
            return Stream.empty();
        }
        final var weight = weight(ctx);
        return ctx.membersOf(typeElement)
                .flatMap(member -> candidateConstructor(member, declared, ctx))
                .map(ctor -> buildSpec(ctor, typeElement, targetType, weight, ctx));
    }

    // Prices this strategy against the author's declared construction preference (design D4 of change
    // add-builder-assembly). The plan fold is minimum-cost, so a lower rank takes the lower weight. This strategy
    // asks the shared parser for its own form's weight and names no other form's token — myopia holds.
    @VisibleForTesting
    int weight(final ResolveCtx ctx) {
        return weightOf(CONSTRUCTOR, ctx.option(ConstructionPreference.KEY));
    }

    // member as the constructor this demand can call — non-private, its parameter names exactly the declared
    // children — or nothing. The narrowing cast is a plain cast rather than a mapping step: an element that
    // answers isConstructor is executable by construction, so a mapped cast would only be untestable ceremony.
    @VisibleForTesting
    Stream<ExecutableElement> candidateConstructor(
            final Element member, final Set<String> declared, final ResolveCtx ctx) {
        if (!ctx.isConstructor(member)) {
            return Stream.empty();
        }
        final var ctor = (ExecutableElement) member;
        return !ctx.isPrivate(ctor) && parameterNames(ctor).equals(declared) ? Stream.of(ctor) : Stream.empty();
    }

    @VisibleForTesting
    Set<String> parameterNames(final ExecutableElement ctor) {
        return ctor.getParameters().stream()
                .map(param -> param.getSimpleName().toString())
                .collect(toUnmodifiableSet());
    }

    @VisibleForTesting
    Rule buildSpec(
            final ExecutableElement ctor,
            final TypeElement typeElement,
            final TypeUse targetType,
            final int weight,
            final ResolveCtx ctx) {
        final var premises = ctor.getParameters().stream()
                .map(param -> Premise.member(param.getSimpleName().toString(), ctx.typeUse(param.asType(), param)))
                .collect(toUnmodifiableList());
        final var premiseNames = premises.stream().map(Premise::getName).collect(toUnmodifiableList());
        return Rule.of(
                BUILD,
                constructorLabel(typeElement, premises),
                weight,
                buildCodegen(typeElement, premiseNames),
                premises);
    }

    @VisibleForTesting
    String constructorLabel(final TypeElement typeElement, final List<Premise> premises) {
        final var params = premises.stream()
                .map(premise -> Labels.simple(premise.getType().getType()))
                .collect(joining(", "));
        return "new " + typeElement.getSimpleName() + "(" + params + ")";
    }

    @VisibleForTesting
    OperationCodegen buildCodegen(final TypeElement typeElement, final List<String> premiseNames) {
        return inputs -> renderConstructorCall(typeElement, premiseNames, inputs);
    }

    // CodeBlock.joining is JavaPoet's own collector, not Collectors.joining, which is already static-imported
    // here under the same simple name.
    @SuppressWarnings("PMD.UseStaticImports")
    @VisibleForTesting
    CodeBlock renderConstructorCall(
            final TypeElement typeElement, final List<String> premiseNames, final IncomingValues inputs) {
        final var args = premiseNames.stream().map(inputs::byName).collect(CodeBlock.joining(", "));
        return CodeBlock.builder()
                .add("new $T($L)", ClassName.get(typeElement), args)
                .build();
    }
}
