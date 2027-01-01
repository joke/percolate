package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.processor.internal.graph.Expr.Step;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;
import javax.lang.model.SourceVersion;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.code.Codegen.Form.STATEMENTS;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.WRAP;

// Renders the values of one method. Each body, of the method or of a lambda, is a list of local variables and one
// result; a chain with one input stays inline, so a fluent pipeline is one expression. The code of a step asks for what
// it needs, so this renders a value or a body only then. Statements are a body by themselves, or a helper method.
@RequiredArgsConstructor
final class MethodBody {

    private final Locals locals;
    private final MemberPlan members;
    private final LocalStyle style;
    private final TypeNameRenderer typeNames;
    private final ResolveCtx ctx;
    private final SourceVersion version;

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
                .filter(this::isStatements)
                .map(step -> declarations(result).add(rendered(result, step)).build());
    }

    @VisibleForTesting
    boolean isStatements(final Step step) {
        return step.getRule().getCodegen().form() == STATEMENTS;
    }

    // What the code of the rule of step renders.
    @VisibleForTesting
    CodeBlock rendered(final Expr value, final Step step) {
        return step.getRule().getCodegen().render(code(value, step));
    }

    @VisibleForTesting
    StepCode code(final Expr value, final Step step) {
        return code(value, step, index -> operand(step.getOperands().get(index)));
    }

    // What the code of a step asks, with arguments as the values of its operands.
    @VisibleForTesting
    StepCode code(final Expr value, final Step step, final IntFunction<CodeBlock> arguments) {
        return new StepCode(this, locals, value, step, arguments);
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
        builder.addStatement("$L$L", style.isMakeFinal() ? "final " : "", declaration(name, value));
    }

    // var takes its type from the value, so the value is then an expression that has the declared type by itself.
    @VisibleForTesting
    CodeBlock declaration(final String name, final Expr value) {
        return style.isUseVar()
                ? CodeBlock.of("var $N = $L", name, cast(value, typeOf(value)))
                : CodeBlock.of("$T $N = $L", typeNames.render(typeOf(value).getType()), name, inline(value));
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

    // The content of the lambda of a step, which gives the value of result.
    @VisibleForTesting
    CodeBlock lambdaBody(final Expr value, final Step step, final Expr result) {
        final var statements = statements(result);
        if (statements.isPresent()) {
            return block(statements.get());
        }
        final var declarations = declarations(result);
        // A copy that stays the value itself, as in Optional.ofNullable(list).map(copy).orElse(null), needs no cast
        // here. If it stands inside of a lambda itself, the whole value is cast there.
        final var content = isCopyGivenBack(value, step, result) ? operand(result) : result(result);
        return returned(declarations, content);
    }

    // Whether the step gives the type of its source back, and result is a copy of that type without one of its own.
    @VisibleForTesting
    boolean isCopyGivenBack(final Expr value, final Step step, final Expr result) {
        return !step.getOperands().isEmpty()
                && types().givesBack(value, step)
                && types().isInferredCopy(step.getOperands().get(0), result);
    }

    // The value of a lambda, after the variables that it needs.
    @VisibleForTesting
    CodeBlock returned(final CodeBlock.Builder declarations, final CodeBlock value) {
        return declarations.isEmpty()
                ? value
                : block(declarations.addStatement("return $L", value).build());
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
        return typed(result, typeOf(result));
    }

    // value as an expression that has the declared type also where the compiler expects no type: its local variable,
    // or the expression with a cast.
    @VisibleForTesting
    CodeBlock typed(final Expr value, final TypeUse declared) {
        return locals.isLocal(value) ? locals.reference(value) : cast(value, declared);
    }

    // The content of a wrapper needs the same: List.of(dog) in a lambda is a List<Dog>, and no List<Animal>.
    @VisibleForTesting
    CodeBlock cast(final Expr value, final TypeUse declared) {
        final var expression = value.getStep()
                .filter(step -> step.getRule().getKind() == WRAP && !isStatements(step))
                .map(step -> wrapped(value, step))
                .orElseGet(() -> inline(value));
        final var types = types();
        return types.isOtherType(types.actualType(value), declared) || types.isInferred(value, declared)
                ? CodeBlock.of("($T) $L", typeNames.render(declared.getType()), expression)
                : expression;
    }

    // A wrapper with its content as its declared type.
    @VisibleForTesting
    CodeBlock wrapped(final Expr value, final Step step) {
        return step.getRule()
                .getCodegen()
                .render(code(value, step, index -> typed(step.getOperands().get(index), declaredType(step, index))));
    }

    // The declared type of the operand at index.
    @VisibleForTesting
    TypeUse declaredType(final Step step, final int index) {
        return step.valuePremises().get(index).getType();
    }

    // The questions about the types of the generated expressions.
    @VisibleForTesting
    ExpressionTypes types() {
        return new ExpressionTypes(ctx);
    }

    @VisibleForTesting
    CodeBlock operand(final Expr value) {
        return locals.isLocal(value) ? locals.reference(value) : inline(value);
    }

    @VisibleForTesting
    CodeBlock inline(final Expr value) {
        return value.getStep().map(step -> expression(value, step)).orElseGet(() -> locals.reference(value));
    }

    // Statements can only be a complete body. Where an expression is necessary, they become the body of a helper
    // method, and the expression calls it.
    @VisibleForTesting
    CodeBlock expression(final Expr value, final Step step) {
        if (!isStatements(step)) {
            return rendered(value, step);
        }
        return step.getBodies().isEmpty() ? calls().helperCall(value, step) : calls().instanceCall(value, step);
    }

    // The calls of the helper methods that hold statements.
    @VisibleForTesting
    HelperCalls calls() {
        return new HelperCalls(this, locals, members, typeNames, ctx);
    }

    // What renders the body of a helper method, in which only the parameters are visible.
    @VisibleForTesting
    MethodBody helper(final Expr value, final List<String> parameters) {
        return new MethodBody(new Locals(value, parameters), members, style, typeNames, ctx, version);
    }

    // The statement that declares a local variable that the code of a step asks for.
    @VisibleForTesting
    CodeBlock local(final TypeMirror type, final String name, final CodeBlock value) {
        final var modifier = style.isMakeFinal() ? "final " : "";
        return style.isUseVar()
                ? CodeBlock.builder()
                        .addStatement("$Lvar $N = $L", modifier, name, value)
                        .build()
                : CodeBlock.builder()
                        .addStatement("$L$T $N = $L", modifier, typeNames.render(type), name, value)
                        .build();
    }

    @VisibleForTesting
    CodeBlock member(final String dedupKey) {
        return members.reference(dedupKey);
    }

    @VisibleForTesting
    SourceVersion sourceVersion() {
        return version;
    }

    @VisibleForTesting
    boolean isSameType(final TypeUse first, final TypeUse second) {
        return ctx.isSameType(first, second);
    }

    @VisibleForTesting
    TypeUse typeOf(final Expr value) {
        return value.getType();
    }
}
