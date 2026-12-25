package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.processor.internal.graph.Expr.Step;
import io.github.joke.percolate.spi.BodyCodegen;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ScopeCodegen;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.SourceVersion;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// Renders the values of one method. Each body, of the method or of a lambda, is a list of local variables and one
// result; a chain with one input stays inline, so a fluent pipeline is one expression.
@RequiredArgsConstructor
final class MethodBody {

    private final Locals locals;
    private final MemberPlan members;
    private final LocalStyle style;
    private final TypeNameRenderer typeNames;
    private final ResolveCtx ctx;
    private final SourceVersion sourceVersion;

    @VisibleForTesting
    CodeBlock render(final Expr result) {
        return statements(result).orElseGet(() -> declarations(result)
                .addStatement("return $L", inline(result))
                .build());
    }

    // The complete body, if the rule of result renders statements and no expression.
    @VisibleForTesting
    Optional<CodeBlock> statements(final Expr result) {
        return result.getStep()
                .filter(step -> step.getRule().getCodegen() instanceof BodyCodegen)
                .map(step -> ((BodyCodegen) step.getRule().getCodegen())
                        .render(new BodyRenderContextImpl(incoming(step), sourceVersion)));
    }

    @VisibleForTesting
    CodeBlock.Builder declarations(final Expr result) {
        final var builder = CodeBlock.builder();
        final var needed = new LinkedHashSet<Expr>();
        result.getStep().ifPresent(step -> collect(step, needed));
        needed.forEach(value -> declare(builder, value));
        return builder;
    }

    @VisibleForTesting
    void declare(final CodeBlock.Builder builder, final Expr value) {
        final var name = locals.declare(value);
        builder.addStatement(
                "$L$L $N = $L",
                style.isMakeFinal() ? "final " : "",
                style.isUseVar() ? CodeBlock.of("var") : CodeBlock.of("$T", typeNames.render(typeOf(value))),
                name,
                inline(value));
    }

    // The local variables that step needs, each after the ones that it needs itself.
    @VisibleForTesting
    void collect(final Step step, final Set<Expr> needed) {
        step.getOperands().stream()
                .filter(operand -> !needed.contains(operand) && !locals.isDeclared(operand))
                .forEach(operand -> need(operand, needed));
    }

    @VisibleForTesting
    void need(final Expr operand, final Set<Expr> needed) {
        operand.getStep().ifPresent(inner -> collect(inner, needed));
        if (locals.isLocal(operand)) {
            needed.add(operand);
        }
    }

    @VisibleForTesting
    CodeBlock lambdaBody(final Expr result) {
        final var statements = statements(result);
        if (statements.isPresent()) {
            return block(statements.get());
        }
        final var declarations = declarations(result);
        return declarations.isEmpty()
                ? result(result)
                : block(declarations.addStatement("return $L", result(result)).build());
    }

    // A lambda body stands inside a statement, and JavaPoet does not nest statements: $] suspends the outer one and $[
    // resumes it.
    @VisibleForTesting
    CodeBlock block(final CodeBlock statements) {
        return CodeBlock.builder().add("{\n$>$]").add(statements).add("$[$<}").build();
    }

    // The result of a lambda. In a nested mapping, the compiler finds the type of the lambda only from this
    // expression. For list.stream().map(i -> i) of a List<Integer>, it finds no List<Number>. A cast gives it.
    @VisibleForTesting
    CodeBlock result(final Expr result) {
        final var type = typeOf(result);
        final var isSubtype = result.getStep()
                .flatMap(step -> step.getRule()
                        .getCall()
                        .map(call -> call.getMethod().getReturnType())
                        .or(() -> passedOn(step, type)))
                .filter(actual -> !ctx.isPrimitive(actual) && !ctx.isSameType(actual, type))
                .isPresent();
        return isSubtype ? CodeBlock.of("($T) $L", typeNames.render(type), inline(result)) : inline(result);
    }

    // The type of the source of a step that gives its one input unchanged, or a copy of it. An array has the type of
    // the premise already, see argument.
    @VisibleForTesting
    Optional<TypeMirror> passedOn(final Step step, final TypeMirror type) {
        return step.getOperands().size() == 1
                        && !ctx.isArray(type)
                        && ctx.isSameType(premise(step, 0).getType().getType(), type)
                ? Optional.of(typeOf(step.getOperands().get(0)))
                : Optional.empty();
    }

    @VisibleForTesting
    Premise premise(final Step step, final int index) {
        return step.getRule().getPremises().get(index);
    }

    @VisibleForTesting
    CodeBlock operand(final Expr value) {
        return locals.isLocal(value) ? locals.reference(value) : inline(value);
    }

    @VisibleForTesting
    CodeBlock inline(final Expr value) {
        return value.getStep().map(this::render).orElseGet(() -> locals.reference(value));
    }

    @VisibleForTesting
    CodeBlock render(final Step step) {
        if (step.getBody().isEmpty()) {
            return expression(step);
        }
        final var operand = operand(step.getOperands().get(0));
        final var body = step.getBody().get();
        final var variable = locals.declareElement(body.getVariable());
        return ((ScopeCodegen) step.getRule().getCodegen()).weave(operand, variable, lambdaBody(body.getResult()));
    }

    // Statements can only be a complete body, of a method or of a lambda, and here an expression is necessary.
    @VisibleForTesting
    CodeBlock expression(final Step step) {
        final var codegen = step.getRule().getCodegen();
        if (codegen instanceof BodyCodegen) {
            throw new IllegalStateException("'" + step.getRule().getLabel() + "' generates statements, which cannot be"
                    + " a part of a larger expression. Declare a mapper method for this conversion");
        }
        return ((OperationCodegen) codegen).render(incoming(step));
    }

    @VisibleForTesting
    IncomingValuesImpl incoming(final Step step) {
        final var positional = new ArrayList<CodeBlock>();
        final var byName = new LinkedHashMap<String, CodeBlock>();
        for (var index = 0; index < step.getOperands().size(); index++) {
            final var argument = argument(step, index);
            positional.add(argument);
            byName.put(premise(step, index).getName(), argument);
        }
        final var requested = new LinkedHashMap<String, CodeBlock>();
        step.getRule()
                .getMemberRequests()
                .forEach(request -> requested.put(request.getDedupKey(), members.reference(request.getDedupKey())));
        return new IncomingValuesImpl(List.copyOf(positional), byName, requested, locals);
    }

    // An array is a subtype if its component is one, and in Arrays.stream(…) the compiler then finds the component of
    // the source. A cast gives it the type of the premise. A call of a method needs none.
    @VisibleForTesting
    CodeBlock argument(final Step step, final int index) {
        final var value = step.getOperands().get(index);
        final var type = premise(step, index).getType().getType();
        return step.getRule().getCall().isEmpty() && ctx.isArray(type) && !ctx.isSameType(typeOf(value), type)
                ? CodeBlock.of("($T) $L", typeNames.render(type), operand(value))
                : operand(value);
    }

    @VisibleForTesting
    TypeMirror typeOf(final Expr value) {
        return value.getType().getType();
    }
}
