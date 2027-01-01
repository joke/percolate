package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.NameAllocator;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.processor.internal.graph.Expr.Step;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.MemberRequest;
import java.util.LinkedHashMap;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.lib.javapoet.CodeBlock.join;
import static java.util.stream.Collectors.toSet;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;

// The call of a helper method that holds the statements of one value of a method.
@RequiredArgsConstructor
class HelperCalls {

    private final MethodBody method;
    private final Locals locals;
    private final MemberPlan members;
    private final TypeNameRenderer typeNames;
    private final ResolveCtx ctx;

    // Statements without bodies read only their operands, so equal ones share one helper. It has names of its own.
    @VisibleForTesting
    CodeBlock helperCall(final Expr value, final Step step) {
        final var names = new NameAllocator();
        final var parameters = range(0, step.getOperands().size())
                .mapToObj(index -> new MemberRequest.Parameter(
                        typeNames.render(method.declaredType(step, index).getType()), names.newName("source")))
                .collect(toUnmodifiableList());
        final var used =
                parameters.stream().map(MemberRequest.Parameter::getName).collect(toUnmodifiableList());
        final var body = step.getRule()
                .getCodegen()
                .render(method.helper(value, used).code(value, step, index -> CodeBlock.of("$N", used.get(index))));
        final var name = members.bodyHelper(
                "to" + ctx.simpleName(method.typeOf(value)),
                typeNames.render(method.typeOf(value).getType()),
                parameters,
                body);
        final var arguments = range(0, step.getOperands().size())
                .mapToObj(index -> method.typed(step.getOperands().get(index), method.declaredType(step, index)))
                .collect(toUnmodifiableList());
        return CodeBlock.of("$N($L)", name, join(arguments, ",$W"));
    }

    // Statements with bodies can call other methods. Their helper takes the operands and each variable and parameter
    // that a body reads, under the names that they have here.
    @VisibleForTesting
    CodeBlock instanceCall(final Expr value, final Step step) {
        final var read = new LinkedHashMap<String, Expr>();
        concat(step.getOperands().stream(), outside(value).stream())
                .forEach(free -> read.putIfAbsent(locals.reference(free).toString(), free));
        final var parameters = read.entrySet().stream()
                .map(entry -> new MemberRequest.Parameter(
                        typeNames.render(method.typeOf(entry.getValue()).getType()), entry.getKey()))
                .collect(toUnmodifiableList());
        final var name = members.instanceHelper(
                "to" + ctx.simpleName(method.typeOf(value)),
                typeNames.render(method.typeOf(value).getType()),
                parameters,
                method.rendered(value, step));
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
