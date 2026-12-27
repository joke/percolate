package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.processor.internal.graph.Expr.Step;
import io.github.joke.percolate.spi.EntryCodegen;
import io.github.joke.percolate.spi.ScopeBody;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// Renders a step that converts a key and a value: the names, each of the two bodies with its own local variables, and
// the expression that the codegen of the rule makes of them.
@RequiredArgsConstructor
class EntryExpression {

    private final MethodBody body;
    private final Locals locals;

    // The names are taken before the bodies are rendered, so a step inside of a body gets other ones.
    @VisibleForTesting
    CodeBlock expression(final Expr value, final Step step) {
        final var codegen = (EntryCodegen) step.getRule().getCodegen();
        final var source = body.operand(step.getOperands().get(0));
        final var result = locals.lambdaName(body.typeOf(value));
        final var entry = locals.newName("entry");
        final var key = scopeBody(step.getBodies().get(0), codegen.key(entry));
        final var converted = scopeBody(step.getBodies().get(1), codegen.value(entry));
        return codegen.weave(new EntryRenderContextImpl(source, entry, result, key, converted));
    }

    // One body, whose variable is read with reference.
    @VisibleForTesting
    ScopeBody scopeBody(final Expr.Body found, final CodeBlock reference) {
        locals.bind(found.getVariable().orElseThrow(), reference);
        final var declarations = body.declarations(found.getResult()).build();
        return new ScopeBody(declarations, body.inline(found.getResult()));
    }
}
