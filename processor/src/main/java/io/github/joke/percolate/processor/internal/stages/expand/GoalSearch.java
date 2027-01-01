package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.Operand;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes;
import io.github.joke.percolate.processor.internal.stages.resolve.SourceReads;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.accessor.Read;
import io.github.joke.percolate.spi.construction.Property;
import io.github.joke.percolate.spi.construction.Shape;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Premise.Kind.FROM;
import static io.github.joke.percolate.spi.conversion.Premise.source;
import static java.util.Comparator.comparingInt;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Finds each goal that a root needs, and all rules for it. It never chooses: the cost decides later. One table and one
// work list serve the complete mapper (design D3 of change conversion-goals), so equal goals are asked one time.
@RequiredArgsConstructor
class GoalSearch {

    private final Answers answers;
    private final Shapes shapes;
    private final SourceReads sourceReads;
    private final ResolveCtx ctx;
    private final GoalFactory goals;
    private final Structure structure;
    private final RuleAdmission admission;
    private final SearchLimits limits;
    private final NamedGoals namedGoals;
    private final Accesses accesses;
    private final NullContradiction contradiction;

    private final ConcurrentMap<GoalKey, GoalNode> table = new ConcurrentHashMap<>();
    private final Deque<GoalNode> open = new ArrayDeque<>();

    // The node of root, with each goal below it expanded.
    @VisibleForTesting
    GoalNode search(final GoalKey root) {
        final var node = nodeOf(root);
        while (!open.isEmpty()) {
            expand(open.remove());
        }
        return node;
    }

    // Each goal of all searches, in the order of its creation.
    @VisibleForTesting
    Collection<GoalNode> nodes() {
        return table.values().stream().sorted(comparingInt(GoalNode::getNumber)).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    GoalNode nodeOf(final GoalKey goal) {
        final var known = table.get(goal);
        if (known != null) {
            return known;
        }
        final var node = new GoalNode(table.size(), goal);
        table.put(goal, node);
        open.add(node);
        return node;
    }

    @VisibleForTesting
    void expand(final GoalNode node) {
        if (node.getGoal().getPath().isEmpty()) {
            final var offers = offers(node).collect(toUnmodifiableList());
            structure
                    .select(node.getGoal(), built(node.getGoal(), offers), node.getRefusals()::add)
                    .forEach(offer -> weigh(node, offer));
        } else {
            askReads(node);
        }
    }

    // A target with declared parts is built as its class says, so no strategy offers a different way to build it.
    @VisibleForTesting
    List<Structure.Offer> built(final GoalKey goal, final List<Structure.Offer> offers) {
        if (!goal.getBinding().isBuilt()) {
            return offers;
        }
        final var others = offers.stream().filter(offer -> offer.getRule().getKind() != Rule.Kind.BUILD);
        final var assembly = shapes.of(goal.target(), ctx).stream()
                .filter(form -> form.getShape().getRefusal().isEmpty())
                .map(form -> new Structure.Offer(
                        form.getStrategy(), form.getShape().rule(supplied(goal.getBinding(), form.getShape()))));
        return concat(others, assembly).collect(toUnmodifiableList());
    }

    // The declared members as properties of the shape, each with the type that is selected for it.
    @VisibleForTesting
    List<Property> supplied(final Binding binding, final Shape shape) {
        return binding.declaredMembers().stream()
                .map(name -> property(shape, name))
                .map(property ->
                        property.as(binding.getSelected().getOrDefault(property.getName(), property.getType())))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    Property property(final Shape shape, final String name) {
        return shape.getProperties().stream()
                .filter(property -> property.getName().equals(name))
                .findFirst()
                .orElseThrow();
    }

    // The rules that the extensions offer. Their refusals belong to the goal, whatever rule is used.
    @VisibleForTesting
    Stream<Structure.Offer> offers(final GoalNode node) {
        final var offers = new ArrayList<Structure.Offer>();
        answers.of(node.getGoal(), ctx).forEach(given -> given.getAnswer()
                .match(
                        rule -> offers.add(new Structure.Offer(given.getExtension(), rule)),
                        node.getRefusals()::add,
                        node.getDeclines()::add));
        explain(node, offers);
        return offers.stream()
                .filter(offer -> limits.permitsWeight(
                        offer.getStrategy(), offer.getRule().getWeight()));
    }

    // Percolate explains an absent source itself, if no strategy says why it refuses the goal.
    @VisibleForTesting
    void explain(final GoalNode node, final List<Structure.Offer> offers) {
        if (node.getRefusals().isEmpty()) {
            final var rules = offers.stream().map(Structure.Offer::getRule).collect(toUnmodifiableList());
            contradiction.refusalOf(node.getGoal(), rules).ifPresent(node.getRefusals()::add);
        }
    }

    // One segment of the source path, read from the source of the goal.
    @VisibleForTesting
    void askReads(final GoalNode node) {
        final var goal = node.getGoal();
        goal.source().ifPresent(parent -> sourceReads
                .reads(parent, goal.getPath().get(0), ctx)
                .filter(found -> limits.permitsWeight(
                        found.getStrategy(), found.getRead().getWeight()))
                .forEach(found -> landRead(node, found.getStrategy(), found.getRead())));
    }

    @VisibleForTesting
    void weigh(final GoalNode node, final Structure.Offer offer) {
        admission
                .refusalOf(node.getGoal(), offer.getRule())
                .map(refusal -> offer.isExcluding() ? admission.hinted(offer.getRule(), refusal) : refusal)
                .ifPresentOrElse(node.getRefusals()::add, () -> admit(node, offer));
    }

    @VisibleForTesting
    void admit(final GoalNode node, final Structure.Offer offer) {
        final var goal = node.getGoal();
        final var rule = offer.getRule();
        if (admission.isNamedCall(goal, rule)) {
            landNamed(node, offer.getStrategy(), rule);
        } else if (admission.applies(goal, rule) && limits.permitsDepth(goal, offer.getStrategy(), rule)) {
            final var operands = rule.getPremises().stream()
                    .map(premise -> new Operand(premise, needed(goal, rule, premise)))
                    .collect(toUnmodifiableList());
            land(node, offer.getStrategy(), rule, operands);
        }
    }

    // A call of the named method takes the argument, and gives the target or a value with one more goal to the target.
    @VisibleForTesting
    void landNamed(final GoalNode node, final Class<? extends Extension> strategy, final Rule rule) {
        final var goal = node.getGoal();
        final var arguments =
                rule.getPremises().stream().map(premise -> new Operand(premise, argument(goal, rule, premise)));
        final var rest = rule.getResult()
                .filter(result -> !ctx.isAssignable(result, goal.target()))
                .map(result -> new Operand(Premise.from(result), Optional.of(nodeOf(namedGoals.result(goal, result)))));
        land(node, strategy, rule, concat(arguments, rest.stream()).collect(toUnmodifiableList()));
    }

    // The goal of the argument, or empty if the source or an ambient input is the value.
    @VisibleForTesting
    Optional<GoalNode> argument(final GoalKey goal, final Rule rule, final Premise premise) {
        if (premise.getKind() != FROM) {
            return needed(goal, rule, premise);
        }
        return goals.isPassed(goal, rule, premise)
                ? Optional.empty()
                : Optional.of(nodeOf(namedGoals.argument(goal, premise.getType())));
    }

    @VisibleForTesting
    Optional<GoalNode> needed(final GoalKey goal, final Rule rule, final Premise premise) {
        return goals.premiseGoal(goal, rule, premise).map(this::nodeOf);
    }

    // An accessor is a rule with the parent as it is, and one more operand for the rest of the path.
    @VisibleForTesting
    void landRead(final GoalNode node, final Class<? extends Extension> strategy, final Read read) {
        final var goal = node.getGoal();
        final var rest = nodeOf(goals.after(goal, read));
        final var parent = source(requireNonNull(goal.source().orElse(null)));
        final var rule = Rule.of(Rule.Kind.USE, read.getLabel(), read.getWeight(), read.getCodegen(), parent);
        final var operands = List.of(
                new Operand(parent, Optional.empty()), new Operand(Premise.from(read.getResult()), Optional.of(rest)));
        accesses.of(goal, parent.getType(), read)
                .forEach(steps -> land(new RuleNode(node, strategy, rule, operands, read.getSubject(), steps)));
    }

    @VisibleForTesting
    void land(
            final GoalNode node,
            final Class<? extends Extension> strategy,
            final Rule rule,
            final List<Operand> operands) {
        land(new RuleNode(node, strategy, rule, operands));
    }

    @VisibleForTesting
    void land(final RuleNode landed) {
        landed.getGoal().getRules().add(landed);
        landed.needs().forEach(needed -> needed.getUsers().add(landed));
    }
}
