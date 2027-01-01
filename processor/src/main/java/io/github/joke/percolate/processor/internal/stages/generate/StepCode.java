package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.spi.code.Body;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.MemberRequest;
import io.github.joke.percolate.spi.conversion.Premise;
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
    private static final String THE_STEP = "the step '";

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
            throw step.defect("No member reference for dedup key: " + dedupKey);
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

    // A body is made for the first question and then kept, so a later question cannot read its variable differently.
    @VisibleForTesting
    StepBody body(final String premise, final Optional<CodeBlock> variable) {
        final var index = indexOf(step.bodyPremises(), premise, A_BODY);
        final var body = bodies.computeIfAbsent(premise, name -> stepBody(index, variable));
        variable.ifPresent(read -> requireSameVariable(premise, body, read));
        return body;
    }

    @VisibleForTesting
    void requireSameVariable(final String premise, final StepBody body, final CodeBlock variable) {
        if (!body.getRead().map(this::text).equals(Optional.of(text(variable)))) {
            throw step.defect(THE_STEP + step.getRule().getLabel() + "' reads the variable of the body '" + premise
                    + "' in two ways. A code states how it is read with its first question for the body");
        }
    }

    // Not variable.toString(): that drops the code after a wrap mark, until JavaPoet flushes it.
    @VisibleForTesting
    String text(final CodeBlock code) {
        return CodeBlock.of("$L\n", code).toString();
    }

    // The variable of a body gets its name here, so it is taken before the body is rendered.
    @VisibleForTesting
    StepBody stepBody(final int index, final Optional<CodeBlock> read) {
        final var body = step.getBodies().get(index);
        read.ifPresent(reference -> bind(step.bodyPremises().get(index), body, reference));
        final var name = body.getVariable().filter(variable -> read.isEmpty()).map(locals::declareElement);
        return new StepBody(method, locals, mapped, step, step.bodyPremises().get(index), body.getResult(), name, read);
    }

    @VisibleForTesting
    void bind(final Premise premise, final Expr.Body body, final CodeBlock reference) {
        final var variable = body.getVariable()
                .orElseThrow(() -> step.defect(THE_STEP + step.getRule().getLabel() + "' has no variable for the body '"
                        + premise.getName() + "', so a code cannot state how it is read"));
        locals.bind(variable, reference);
    }

    @VisibleForTesting
    String only(final List<Premise> premises, final String what) {
        if (premises.size() != ONE) {
            throw step.defect(
                    THE_STEP + step.getRule().getLabel() + "' has no single " + what + ". " + existing(premises, what));
        }
        return premises.get(0).getName();
    }

    @VisibleForTesting
    int indexOf(final List<Premise> premises, final String name, final String what) {
        return range(0, premises.size())
                .filter(index -> premises.get(index).getName().equals(name))
                .findFirst()
                .orElseThrow(() -> step.defect(THE_STEP
                        + step.getRule().getLabel() + "' has no " + what + " with the name '" + name + "'. "
                        + existing(premises, what)));
    }

    @VisibleForTesting
    String existing(final List<Premise> premises, final String what) {
        final var names = premises.stream().map(Premise::getName).collect(joining(", "));
        return "Its premises with a " + what + ": " + (names.isEmpty() ? "none" : names);
    }
}
