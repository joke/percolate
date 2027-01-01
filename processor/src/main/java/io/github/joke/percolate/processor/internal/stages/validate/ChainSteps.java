package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.construction.Property;
import io.github.joke.percolate.spi.conversion.Premise;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.BRANCH;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.EACH;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.MEMBER;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.PRESENT;
import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;

// The places of a chain: one step for each place, with its types, the way it is built and its declarations. The reads
// of a source path stand at the place that they feed.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ChainSteps {

    private static final Map<Premise.Kind, String> PHRASES =
            Map.of(PRESENT, "from the value inside", BRANCH, "by one branch for each subtype");

    private final Shapes shapes;
    private final GapRoutes routes;

    // The steps of the chains to the gaps. What two chains share is one step.
    @VisibleForTesting
    List<FailureReport.Step> of(final MapperContext ctx, final List<GapChain.Chain> chains) {
        final var links = chains.stream()
                .flatMap(chain -> chain.getLinks().stream())
                .distinct()
                .collect(toUnmodifiableList());
        return places(links).stream().map(place -> step(ctx, links, place)).collect(toUnmodifiableList());
    }

    // The links of each place, in their order.
    @VisibleForTesting
    List<List<GapChain.Link>> places(final List<GapChain.Link> links) {
        final var places = new ArrayList<List<GapChain.Link>>();
        range(0, links.size()).forEach(index -> place(places, links, index));
        return places;
    }

    // A link starts a new place unless it stands where the one before it does, with the same target. The content of a
    // presence type and the branch of a selection stand at the same spot, but they are different values.
    @VisibleForTesting
    void place(final List<List<GapChain.Link>> places, final List<GapChain.Link> links, final int index) {
        final var link = links.get(index);
        if (index == 0 || !isSamePlace(links.get(index - 1), link)) {
            places.add(new ArrayList<>());
        }
        places.get(places.size() - 1).add(link);
    }

    @VisibleForTesting
    boolean isSamePlace(final GapChain.Link before, final GapChain.Link link) {
        return isAt(before.getSpot(), link.getSpot()) && target(before).equals(target(link));
    }

    @VisibleForTesting
    String target(final GapChain.Link link) {
        return link.getGoal().getGoal().target().text();
    }

    @VisibleForTesting
    boolean isAt(final Spot spot, final Spot other) {
        return spot.getPath().equals(other.getPath())
                && spot.getParts().equals(other.getParts())
                && spot.getArgument().equals(other.getArgument());
    }

    @VisibleForTesting
    FailureReport.Step step(final MapperContext ctx, final List<GapChain.Link> links, final List<GapChain.Link> place) {
        final var last = place.get(place.size() - 1);
        final var goal = last.getGoal().getGoal();
        final var types = goal.target().text()
                + goal.source().map(source -> " from " + source.text()).orElse("");
        final var built = last.getVia().map(via -> how(last.getGoal(), via));
        return new FailureReport.Step(last.getSpot().what(), types, built, subjects(ctx, links, place));
    }

    // The property that the place is, then the members that are read on the way to it.
    @VisibleForTesting
    List<Subject> subjects(final MapperContext ctx, final List<GapChain.Link> links, final List<GapChain.Link> place) {
        final var spot = place.get(0).getSpot();
        final var property = declaring(links, spot).flatMap(link -> property(ctx, link, spot));
        final var reads = place.stream()
                .flatMap(link -> link.getVia().stream())
                .map(RuleNode::getSubject)
                .filter(not(none()::equals));
        return concat(property.stream(), reads).collect(toUnmodifiableList());
    }

    // The last link above the place. A link inside of an element is not above a list itself.
    @VisibleForTesting
    Optional<GapChain.Link> declaring(final List<GapChain.Link> links, final Spot spot) {
        return links.stream().filter(link -> isAbove(link.getSpot(), spot)).reduce((first, second) -> second);
    }

    @VisibleForTesting
    boolean isAbove(final Spot spot, final Spot below) {
        final var path = spot.getPath();
        final var longer = below.getPath();
        return spot.getParts().equals(below.getParts())
                && path.size() < longer.size()
                && longer.subList(0, path.size()).equals(path);
    }

    // Where the class of the parent declares the property that the place names.
    @VisibleForTesting
    Optional<Subject> property(final MapperContext ctx, final GapChain.Link parent, final Spot spot) {
        final var name = spot.getPath().get(spot.getPath().size() - 1);
        return parent(parent.getGoal(), name).flatMap(goal -> Optional.ofNullable(ctx.getResolveCtx())
                .flatMap(resolveCtx -> shapes.of(goal.getGoal().target().withNullness(NON_NULL), resolveCtx))
                .flatMap(form -> form.getShape().getProperties().stream()
                        .filter(property -> property.getName().equals(name))
                        .map(Property::getSubject)
                        .filter(not(none()::equals))
                        .findFirst()));
    }

    // The goal, if one of its rules has the member.
    @VisibleForTesting
    Optional<GoalNode> parent(final GoalNode goal, final String member) {
        return Stream.of(goal)
                .filter(found -> found.getRules().stream()
                        .flatMap(rule -> rule.getRule().getPremises().stream())
                        .anyMatch(premise -> isMember(premise, member)))
                .findFirst();
    }

    @VisibleForTesting
    boolean isMember(final Premise premise, final String name) {
        return premise.getKind() == MEMBER && premise.getName().equals(name);
    }

    // How the rule builds the value of a step, in words for the premises that have no code of their own, else each
    // route that needs the same next place.
    @VisibleForTesting
    String how(final GoalNode goal, final RuleNode via) {
        return via.getRule().getPremises().stream()
                .flatMap(premise -> words(premise).stream())
                .findFirst()
                .orElseGet(() -> "by "
                        + routes.alike(goal, via).stream()
                                .map(this::builtBy)
                                .distinct()
                                .collect(joining(" or ")));
    }

    @VisibleForTesting
    Optional<String> words(final Premise premise) {
        return premise.getKind() == EACH
                ? Optional.of(eachWords(premise.getName()))
                : Optional.ofNullable(PHRASES.get(premise.getKind()));
    }

    // A sequence has elements, and a map has keys and values.
    @VisibleForTesting
    String eachWords(final String part) {
        return "element".equals(part) ? "element by element" : "entry by entry";
    }

    @VisibleForTesting
    String builtBy(final RuleNode rule) {
        return rule.getRule()
                .getCall()
                .map(call -> Signatures.of(call.getMethod()))
                .orElseGet(rule.getRule()::getLabel);
    }
}
