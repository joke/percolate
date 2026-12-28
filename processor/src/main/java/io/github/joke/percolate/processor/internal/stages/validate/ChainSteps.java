package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.Subject;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.Kind.MEMBER;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;

// The places of a chain: one step for each place, with its types, the way it is built and its declarations. The reads
// of a source path stand at the place that they feed.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ChainSteps {

    private final Shapes shapes;

    // The steps of the chain, and one for each gap that is not the end of the chain.
    @VisibleForTesting
    List<FailureReport.Step> of(final MapperContext ctx, final GapChain.Chain chain, final List<GapChain.Link> gaps) {
        final var links = concat(chain.getLinks().stream(), gaps.stream().filter(gap -> !isSame(gap, chain.end())))
                .collect(toUnmodifiableList());
        return places(links).stream().map(place -> step(ctx, chain, place)).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isSame(final GapChain.Link link, final GapChain.Link other) {
        return link.getGoal().equals(other.getGoal());
    }

    // The links of each place, in their order.
    @VisibleForTesting
    List<List<GapChain.Link>> places(final List<GapChain.Link> links) {
        final var places = new ArrayList<List<GapChain.Link>>();
        range(0, links.size()).forEach(index -> place(places, links, index));
        return places;
    }

    // A link starts a new place unless it stands where the one before it does.
    @VisibleForTesting
    void place(final List<List<GapChain.Link>> places, final List<GapChain.Link> links, final int index) {
        final var link = links.get(index);
        if (index == 0 || !isAt(links.get(index - 1).getSpot(), link.getSpot())) {
            places.add(new ArrayList<>());
        }
        places.get(places.size() - 1).add(link);
    }

    @VisibleForTesting
    boolean isAt(final Spot spot, final Spot other) {
        return spot.getPath().equals(other.getPath()) && spot.getParts().equals(other.getParts());
    }

    @VisibleForTesting
    FailureReport.Step step(final MapperContext ctx, final GapChain.Chain chain, final List<GapChain.Link> place) {
        final var last = place.get(place.size() - 1);
        final var goal = last.getGoal().getGoal();
        final var types = goal.target().text()
                + goal.source().map(source -> " from " + source.text()).orElse("");
        final var built = last.getVia().map(this::builtBy);
        return new FailureReport.Step(last.getSpot().what(), types, built, subjects(ctx, chain, place));
    }

    // The property that the place is, then the members that are read on the way to it.
    @VisibleForTesting
    List<Subject> subjects(final MapperContext ctx, final GapChain.Chain chain, final List<GapChain.Link> place) {
        final var spot = place.get(0).getSpot();
        final var property = declaring(chain, spot).flatMap(link -> property(ctx, link, spot));
        final var reads = place.stream()
                .flatMap(link -> link.getVia().stream())
                .map(RuleNode::getSubject)
                .filter(not(none()::equals));
        return concat(property.stream(), reads).collect(toUnmodifiableList());
    }

    // The last link of the chain above the place.
    @VisibleForTesting
    Optional<GapChain.Link> declaring(final GapChain.Chain chain, final Spot spot) {
        return chain.getLinks().stream()
                .filter(link -> !isAt(link.getSpot(), spot)
                        && link.getSpot().getPath().size() < spot.getPath().size())
                .reduce((first, second) -> second);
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

    @VisibleForTesting
    String builtBy(final RuleNode rule) {
        return rule.getRule()
                .getCall()
                .map(call -> Signatures.of(call.getMethod()))
                .orElseGet(rule.getRule()::getLabel);
    }
}
