package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.spi.Body;
import io.github.joke.percolate.spi.Premise;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static lombok.AccessLevel.PACKAGE;

// One body of a step, rendered as a lambda or apart, when the code asks for it.
@RequiredArgsConstructor
final class StepBody implements Body {

    private final MethodBody method;
    private final Locals locals;
    private final Expr mapped;
    private final Expr.Step step;
    private final Premise premise;
    private final Expr result;

    // Empty if the code reads the variable itself, or if the body has none.
    private final Optional<String> name;

    // How the code reads the variable, if it states it.
    @Getter(PACKAGE)
    private final Optional<CodeBlock> read;

    @Getter(value = PACKAGE, lazy = true)
    private final CodeBlock content = locals.isolated(() -> method.lambdaBody(mapped, step, result));

    @Getter(value = PACKAGE, lazy = true)
    private final Apart apart = locals.isolated(this::renderApart);

    @Override
    public CodeBlock lambda() {
        return CodeBlock.of("$N -> $L", variable(), getContent());
    }

    @Override
    public boolean isIdentity() {
        // Not content.toString(): that drops the code after a wrap mark, until JavaPoet flushes it.
        return name.isPresent()
                && keepsType()
                && CodeBlock.of("$L\n", getContent()).toString().equals(name.get() + "\n");
    }

    @Override
    public String variable() {
        return name.orElseThrow(() -> step.defect("the step '"
                + step.getRule().getLabel() + "' has no variable with a name of its own for the body '"
                + premise.getName() + "'"));
    }

    @Override
    public CodeBlock declarations() {
        return getApart().getDeclarations();
    }

    @Override
    public CodeBlock value() {
        return getApart().getValue();
    }

    @VisibleForTesting
    boolean keepsType() {
        return method.isSameType(
                premise.getVariable().orElseThrow().getType(), premise.getType().getType());
    }

    @VisibleForTesting
    Apart renderApart() {
        final var declarations = method.declarations(result).build();
        return new Apart(declarations, method.inline(result));
    }

    @Value
    static class Apart {
        CodeBlock declarations;
        CodeBlock value;
    }
}
