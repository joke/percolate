package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.NameAllocator;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.spi.Body;
import io.github.joke.percolate.spi.Premise;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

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

    // The names that were taken before the first rendering of the body.
    private @Nullable NameAllocator start;

    private boolean isRenderedApart;

    @Getter(value = PACKAGE, lazy = true)
    private final CodeBlock content = rendering(this::renderContent);

    @Getter(value = PACKAGE, lazy = true)
    private final Apart apart = rendering(this::renderApart);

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
    <T> T rendering(final Supplier<T> body) {
        final var first = start;
        if (first == null) {
            start = locals.snapshot();
            return locals.isolated(body);
        }
        return locals.replayed(first, () -> locals.isolated(body));
    }

    @VisibleForTesting
    boolean keepsType() {
        return method.isSameType(
                premise.getVariable().orElseThrow().getType(), premise.getType().getType());
    }

    // Statements that were rendered apart are a call of their helper method. The lambda calls it too, so that no helper
    // method stays without a call.
    @VisibleForTesting
    CodeBlock renderContent() {
        return isRenderedApart && result.getStep().filter(method::isStatements).isPresent()
                ? method.returned(declarations().toBuilder(), value())
                : method.lambdaBody(mapped, step, result);
    }

    @VisibleForTesting
    Apart renderApart() {
        isRenderedApart = true;
        final var declarations = method.declarations(result).build();
        return new Apart(declarations, method.inline(result));
    }

    @Value
    static class Apart {
        CodeBlock declarations;
        CodeBlock value;
    }
}
