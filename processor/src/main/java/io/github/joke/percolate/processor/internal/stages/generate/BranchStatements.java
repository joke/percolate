package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.processor.internal.graph.Expr.Step;
import io.github.joke.percolate.spi.Branch;
import io.github.joke.percolate.spi.BranchBody;
import io.github.joke.percolate.spi.BranchCodegen;
import io.github.joke.percolate.spi.MemberRequest;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import javax.lang.model.SourceVersion;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.lib.javapoet.CodeBlock.join;
import static java.util.stream.Collectors.toSet;
import static java.util.stream.Collectors.toUnmodifiableList;

// Renders a step with branches: each body with its own local variables, and the statements that the codegen of the rule
// makes of them.
@RequiredArgsConstructor
class BranchStatements {

    private final MethodBody body;
    private final Locals locals;
    private final MemberPlan members;
    private final LocalStyle style;
    private final TypeNameRenderer typeNames;
    private final ResolveCtx ctx;
    private final SourceVersion sourceVersion;

    // The statements of a step with branches, which read its one operand.
    @VisibleForTesting
    CodeBlock statements(final Step step) {
        final var source = body.operand(step.getOperands().get(0));
        final var scoped =
                step.getRule().getPremises().stream().filter(Premise::isScoped).collect(toUnmodifiableList());
        final var branches = new ArrayList<Branch>();
        final var otherwise = new ArrayList<BranchBody>();
        for (var index = 0; index < scoped.size(); index++) {
            final var found = step.getBodies().get(index);
            if (found.getVariable().isPresent()) {
                branches.add(branch(found.getVariable().orElseThrow(), found.getResult(), source));
            } else {
                otherwise.add(branchBody(found.getResult()));
            }
        }
        final var context = new BranchRenderContextImpl(
                source, sourceVersion, List.copyOf(branches), otherwise.stream().findFirst());
        return ((BranchCodegen) step.getRule().getCodegen()).render(context);
    }

    @VisibleForTesting
    Branch branch(final Expr variable, final Expr result, final CodeBlock source) {
        final var name = locals.declareElement(variable);
        return new Branch(
                body.typeOf(variable), name, castDeclaration(name, body.typeOf(variable), source), branchBody(result));
    }

    @VisibleForTesting
    CodeBlock castDeclaration(final String name, final TypeMirror type, final CodeBlock source) {
        final var modifier = style.isMakeFinal() ? "final " : "";
        final var rendered = typeNames.render(type);
        return style.isUseVar()
                ? CodeBlock.builder()
                        .addStatement("$Lvar $N = ($T) $L", modifier, name, rendered, source)
                        .build()
                : CodeBlock.builder()
                        .addStatement("$L$T $N = ($T) $L", modifier, rendered, name, rendered, source)
                        .build();
    }

    @VisibleForTesting
    BranchBody branchBody(final Expr result) {
        final var declarations = body.declarations(result).build();
        return new BranchBody(declarations, body.inline(result));
    }

    // Branches are statements, too. Their helper takes the source and each variable and parameter that a body reads,
    // under the names that they have here.
    @VisibleForTesting
    CodeBlock call(final Expr value, final Step step) {
        final var source = step.getOperands().get(0);
        final var read = new LinkedHashMap<String, Expr>();
        read.put(locals.reference(source).toString(), source);
        outside(value).forEach(free -> read.putIfAbsent(locals.reference(free).toString(), free));
        final var parameters = read.entrySet().stream()
                .map(entry ->
                        new MemberRequest.Parameter(typeNames.render(body.typeOf(entry.getValue())), entry.getKey()))
                .collect(toUnmodifiableList());
        final var name = members.instanceHelper(
                "to" + ctx.simpleName(body.typeOf(value)),
                typeNames.render(body.typeOf(value)),
                parameters,
                statements(step));
        final var arguments = read.values().stream().map(locals::reference).collect(toUnmodifiableList());
        return CodeBlock.of("$N($L)", name, join(arguments, ",$W"));
    }

    // The values that the bodies of value read and do not declare: parameters and variables of an outer lambda.
    @VisibleForTesting
    List<Expr> outside(final Expr value) {
        final var variables = value.steps()
                .flatMap(step -> step.getBodies().stream())
                .flatMap(body -> body.getVariable().stream())
                .collect(toSet());
        return value.getStep().orElseThrow().getBodies().stream()
                .flatMap(body -> body.getResult().values())
                .filter(read -> read.getStep().isEmpty() && !variables.contains(read))
                .collect(toUnmodifiableList());
    }
}
