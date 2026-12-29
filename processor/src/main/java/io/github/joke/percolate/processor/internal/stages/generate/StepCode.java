package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.spi.Body;
import io.github.joke.percolate.spi.CodeContext;
import io.github.joke.percolate.spi.MemberRequest;
import io.github.joke.percolate.spi.Premise;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntFunction;
import javax.lang.model.SourceVersion;
import javax.lang.model.type.TypeMirror;
import lombok.AllArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static java.util.stream.Collectors.joining;
import static java.util.stream.IntStream.range;

// What the code of one step asks. A value or a body is rendered when the code asks for it, and then kept.
@AllArgsConstructor
final class StepCode implements CodeContext {

    private static final int ONE = 1;
    private static final String A_VALUE = "value";
    private static final String A_BODY = "body";

    private final MethodBody method;
    private final Locals locals;
    private final Expr mapped;
    private final Expr.Step step;
    private final IntFunction<CodeBlock> arguments;
    private final Map<String, CodeBlock> values;
    private final Map<String, StepBody> bodies;

    // The value of a context that with() made.
    private final @Nullable CodeBlock replaced;

    StepCode(
            final MethodBody method,
            final Locals locals,
            final Expr mapped,
            final Expr.Step step,
            final IntFunction<CodeBlock> arguments) {
        this(method, locals, mapped, step, arguments, new ConcurrentHashMap<>(), new ConcurrentHashMap<>(), null);
    }

    @Override
    public CodeBlock value() {
        return replaced == null ? value(only(step.valuePremises(), A_VALUE)) : replaced;
    }

    @Override
    public CodeBlock value(final String premise) {
        final var index = indexOf(step.valuePremises(), premise, A_VALUE);
        return values.computeIfAbsent(premise, name -> arguments.apply(index));
    }

    @Override
    public Body body() {
        return body(only(step.bodyPremises(), A_BODY));
    }

    @Override
    public Body body(final String premise) {
        return body(premise, Optional.empty());
    }

    @Override
    public Body body(final String premise, final CodeBlock variable) {
        return body(premise, Optional.of(variable));
    }

    @Override
    public CodeBlock member(final String dedupKey) {
        if (step.getRule().getMemberRequests().stream()
                .map(MemberRequest::getDedupKey)
                .noneMatch(dedupKey::equals)) {
            throw new IllegalStateException("No member reference for dedup key: " + dedupKey);
        }
        return method.member(dedupKey);
    }

    @Override
    public String newName(final String hint) {
        return locals.newName(hint);
    }

    @Override
    public String newName(final TypeMirror type) {
        return locals.lambdaName(type);
    }

    @Override
    public CodeBlock local(final TypeMirror type, final String name, final CodeBlock value) {
        return method.local(type, name, value);
    }

    @Override
    public SourceVersion sourceVersion() {
        return method.sourceVersion();
    }

    @Override
    public CodeContext with(final CodeBlock value) {
        return new StepCode(method, locals, mapped, step, arguments, values, bodies, value);
    }

    @VisibleForTesting
    StepBody body(final String premise, final Optional<CodeBlock> variable) {
        final var index = indexOf(step.bodyPremises(), premise, A_BODY);
        return bodies.computeIfAbsent(premise, name -> stepBody(index, variable));
    }

    // The variable of a body gets its name here, so it is taken before the body is rendered.
    @VisibleForTesting
    StepBody stepBody(final int index, final Optional<CodeBlock> read) {
        final var body = step.getBodies().get(index);
        read.ifPresent(reference -> body.getVariable().ifPresent(variable -> locals.bind(variable, reference)));
        final var name = body.getVariable().filter(variable -> read.isEmpty()).map(locals::declareElement);
        return new StepBody(method, locals, mapped, step, step.bodyPremises().get(index), body.getResult(), name);
    }

    @VisibleForTesting
    String only(final List<Premise> premises, final String what) {
        if (premises.size() != ONE) {
            throw new IllegalStateException("the step '" + step.getRule().getLabel() + "' has no single " + what + ". "
                    + existing(premises, what));
        }
        return premises.get(0).getName();
    }

    @VisibleForTesting
    int indexOf(final List<Premise> premises, final String name, final String what) {
        return range(0, premises.size())
                .filter(index -> premises.get(index).getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the step '"
                        + step.getRule().getLabel() + "' has no " + what + " with the name '" + name + "'. "
                        + existing(premises, what)));
    }

    @VisibleForTesting
    String existing(final List<Premise> premises, final String what) {
        final var names = premises.stream().map(Premise::getName).collect(joining(", "));
        return "Its premises with a " + what + ": " + (names.isEmpty() ? "none" : names);
    }
}
