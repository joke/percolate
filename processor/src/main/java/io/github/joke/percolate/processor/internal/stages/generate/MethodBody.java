package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.NameAllocator;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.processor.internal.graph.Expr.Step;
import io.github.joke.percolate.spi.BodyCodegen;
import io.github.joke.percolate.spi.BranchCodegen;
import io.github.joke.percolate.spi.EntryCodegen;
import io.github.joke.percolate.spi.MemberRequest;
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
import java.util.function.IntFunction;
import javax.lang.model.SourceVersion;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.lib.javapoet.CodeBlock.join;
import static io.github.joke.percolate.spi.Rule.Kind.WRAP;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;

// Renders the values of one method. Each body, of the method or of a lambda, is a list of local variables and one
// result; a chain with one input stays inline, so a fluent pipeline is one expression. A step with branches renders
// statements, which select one of its bodies.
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
        return statements(result).or(() -> selection(result)).orElseGet(() -> declarations(result)
                .addStatement("return $L", inline(result))
                .build());
    }

    // The complete body, if the rule of result selects one of several branches.
    @VisibleForTesting
    Optional<CodeBlock> selection(final Expr result) {
        return result.getStep()
                .filter(step -> step.getRule().getCodegen() instanceof BranchCodegen)
                .map(step ->
                        declarations(result).add(branching().statements(step)).build());
    }

    // What renders a step with branches, with the variables and the helpers of this method.
    @VisibleForTesting
    BranchStatements branching() {
        return new BranchStatements(this, locals, members, style, typeNames, ctx, sourceVersion);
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
        builder.addStatement("$L$L", style.isMakeFinal() ? "final " : "", declaration(name, value));
    }

    // var takes its type from the value, so the value is then an expression that has the declared type by itself.
    @VisibleForTesting
    CodeBlock declaration(final String name, final Expr value) {
        return style.isUseVar()
                ? CodeBlock.of("var $N = $L", name, cast(value, typeOf(value)))
                : CodeBlock.of("$T $N = $L", typeNames.render(typeOf(value)), name, inline(value));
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
    CodeBlock lambdaBody(final Expr result, final Expr operand, final boolean givesBack) {
        final var statements = statements(result);
        if (statements.isPresent()) {
            return block(statements.get());
        }
        final var declarations = declarations(result);
        // A copy that stays the value itself, as in Optional.ofNullable(list).map(copy).orElse(null), needs no cast
        // here. If it stands inside of a lambda itself, the whole value is cast there.
        final var value = givesBack && types().isCopyOf(operand, result) ? operand(result) : result(result);
        return returned(declarations, value);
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
    CodeBlock typed(final Expr value, final TypeMirror declared) {
        return locals.isLocal(value) ? locals.reference(value) : cast(value, declared);
    }

    // The content of a wrapper needs the same: List.of(dog) in a lambda is a List<Dog>, and no List<Animal>.
    @VisibleForTesting
    CodeBlock cast(final Expr value, final TypeMirror declared) {
        final var expression = value.getStep()
                .filter(step -> step.getRule().getKind() == WRAP)
                .map(this::wrapped)
                .orElseGet(() -> inline(value));
        final var types = types();
        return types.isOtherType(types.actualType(value), declared) || types.isCopy(value, declared)
                ? CodeBlock.of("($T) $L", typeNames.render(declared), expression)
                : expression;
    }

    // A wrapper with its content as its declared type.
    @VisibleForTesting
    CodeBlock wrapped(final Step step) {
        return ((OperationCodegen) step.getRule().getCodegen())
                .render(incoming(
                        step,
                        index -> typed(
                                step.getOperands().get(index),
                                premise(step, index).getType().getType())));
    }

    // The questions about the types of the generated expressions.
    @VisibleForTesting
    ExpressionTypes types() {
        return new ExpressionTypes(ctx);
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
        return value.getStep().map(step -> expression(value, step)).orElseGet(() -> locals.reference(value));
    }

    @VisibleForTesting
    CodeBlock expression(final Expr value, final Step step) {
        final var codegen = step.getRule().getCodegen();
        if (codegen instanceof BodyCodegen) {
            return helperCall(value, step);
        }
        if (codegen instanceof BranchCodegen) {
            return branching().call(value, step);
        }
        return codegen instanceof EntryCodegen ? entries().expression(value, step) : render(value, step);
    }

    // What renders a step with a key and a value, with the variables of this method.
    @VisibleForTesting
    EntryExpression entries() {
        return new EntryExpression(this, locals);
    }

    @VisibleForTesting
    CodeBlock render(final Expr value, final Step step) {
        if (step.getBodies().isEmpty()) {
            return ((OperationCodegen) step.getRule().getCodegen()).render(incoming(step));
        }
        final var operand = operand(step.getOperands().get(0));
        final var body = step.getBodies().get(0);
        final var variable = locals.declareElement(body.getVariable().orElseThrow());
        return ((ScopeCodegen) step.getRule().getCodegen())
                .weave(
                        operand,
                        variable,
                        lambdaBody(body.getResult(), step.getOperands().get(0), types().givesBack(value, step)));
    }

    // Statements can only be a complete body. Where an expression is necessary, they become the body of a helper
    // method, and the expression calls it.
    @VisibleForTesting
    CodeBlock helperCall(final Expr value, final Step step) {
        final var names = new NameAllocator();
        final var parameters = range(0, step.getOperands().size())
                .mapToObj(index -> new MemberRequest.Parameter(
                        typeNames.render(premise(step, index).getType().getType()), names.newName("source")))
                .collect(toUnmodifiableList());
        final var body = ((BodyCodegen) step.getRule().getCodegen())
                .render(new BodyRenderContextImpl(
                        incoming(
                                step,
                                index ->
                                        CodeBlock.of("$N", parameters.get(index).getName())),
                        sourceVersion));
        final var name = members.bodyHelper(
                "to" + ctx.simpleName(typeOf(value)), typeNames.render(typeOf(value)), parameters, body);
        final var arguments = range(0, step.getOperands().size())
                .mapToObj(index -> typed(
                        step.getOperands().get(index),
                        premise(step, index).getType().getType()))
                .collect(toUnmodifiableList());
        return CodeBlock.of("$N($L)", name, join(arguments, ",$W"));
    }

    @VisibleForTesting
    IncomingValuesImpl incoming(final Step step) {
        return incoming(step, index -> operand(step.getOperands().get(index)));
    }

    @VisibleForTesting
    IncomingValuesImpl incoming(final Step step, final IntFunction<CodeBlock> arguments) {
        final var positional = new ArrayList<CodeBlock>();
        final var byName = new LinkedHashMap<String, CodeBlock>();
        for (var index = 0; index < step.getOperands().size(); index++) {
            final var argument = arguments.apply(index);
            positional.add(argument);
            byName.put(premise(step, index).getName(), argument);
        }
        final var requested = new LinkedHashMap<String, CodeBlock>();
        step.getRule()
                .getMemberRequests()
                .forEach(request -> requested.put(request.getDedupKey(), members.reference(request.getDedupKey())));
        return new IncomingValuesImpl(List.copyOf(positional), byName, requested, locals);
    }

    @VisibleForTesting
    TypeMirror typeOf(final Expr value) {
        return value.getType().getType();
    }
}
