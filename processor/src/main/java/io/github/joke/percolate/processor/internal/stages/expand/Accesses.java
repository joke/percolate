package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Access;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.stages.resolve.SourceReads;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.accessor.Read;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.NOOP;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.SOURCE;
import static io.github.joke.percolate.spi.conversion.Premise.source;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.PRESENT;
import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static java.util.Comparator.comparingInt;
import static java.util.stream.Collectors.toUnmodifiableList;

// How the value of a read is made from its parent. A presence type first becomes its value or null, and only then the
// segment is read: in one step, an Optional result would be mapped as a container. A value that can be absent is read
// only if it is present, and the code for that is the code of a rule of the kind PRESENT.
@RequiredArgsConstructor
class Accesses {

    private final Answers answers;
    private final SourceReads sourceReads;
    private final ResolveCtx ctx;
    private final GoalFactory goals;
    private final SearchLimits limits;

    // Each way to read read from parent, or none if no strategy reads from a value that can be absent. More than one
    // way has the same cost, so it is an ambiguity, as with each other rule.
    @VisibleForTesting
    Stream<List<Access>> of(final GoalKey goal, final TypeUse parent, final Read read) {
        final var value = sourceReads.value(parent, ctx);
        final var reads =
                guarded(goal, value, read.getCodegen(), read.getResult()).collect(toUnmodifiableList());
        return sourceReads
                .unwrap(parent, ctx)
                .map(code -> guarded(goal, parent, code, value)
                        .flatMap(first -> reads.stream().map(second -> List.of(first, second))))
                .orElseGet(() -> reads.stream().map(List::of));
    }

    // The read of code from from, which gives a value of the type to.
    @VisibleForTesting
    Stream<Access> guarded(final GoalKey goal, final TypeUse from, final Codegen code, final TypeUse to) {
        final var rule = Rule.of(Rule.Kind.USE, "read", NOOP, code, source(from.withNullness(NON_NULL)));
        return from.isNullable()
                ? guards(goals.absent(goal, from, to)).map(guard -> new Access(rule, Optional.of(guard), to))
                : Stream.of(new Access(rule, Optional.empty(), to));
    }

    // The cheapest rules of the extensions that map a present value of the source of goal.
    @VisibleForTesting
    Stream<Rule> guards(final GoalKey goal) {
        final var found = answers.of(goal, ctx)
                .flatMap(given -> rules(given, goal).stream())
                .collect(toUnmodifiableList());
        final var cheapest = found.stream().min(comparingInt(Rule::getWeight));
        return found.stream()
                .filter(rule -> rule.getWeight() == cheapest.orElseThrow().getWeight());
    }

    // The refusals of an extension are of no use here: the goal is not one that the author declared.
    @VisibleForTesting
    List<Rule> rules(final Answers.Given given, final GoalKey goal) {
        final var rules = Stream.<Rule>builder();
        given.getAnswer().match(rules::add, refusal -> {}, decline -> {});
        return rules.build()
                .filter(rule -> isGuard(goal, rule))
                .filter(rule -> limits.permitsWeight(given.getExtension(), rule.getWeight()))
                .collect(toUnmodifiableList());
    }

    // Whether the rule maps the source of goal with a body that gets the present value.
    @VisibleForTesting
    boolean isGuard(final GoalKey goal, final Rule rule) {
        return hasPresentBody(rule) && takes(goal.source().orElseThrow(), rule.getPremises());
    }

    @VisibleForTesting
    boolean hasPresentBody(final Rule rule) {
        return rule.getKind() == PRESENT
                && rule.getPremises().size() == 2
                && rule.getPremises().get(1).isScoped();
    }

    // Whether the premises take the source from and give its present value to the body.
    @VisibleForTesting
    boolean takes(final TypeUse from, final List<Premise> premises) {
        return premises.get(0).getKind() == SOURCE
                && ctx.isAssignable(from, premises.get(0).getType())
                && premises.get(1).getVariable().equals(Optional.of(from.withNullness(NON_NULL)));
    }
}
