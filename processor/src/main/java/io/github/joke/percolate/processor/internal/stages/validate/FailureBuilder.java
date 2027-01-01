package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.conversion.Decline;
import io.github.joke.percolate.spi.conversion.Refusal;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.stages.validate.FailureCode.NO_CONVERSION;
import static io.github.joke.percolate.processor.internal.stages.validate.FailureCode.REFUSED;
import static io.github.joke.percolate.processor.internal.stages.validate.FailureCode.USING_MISFIT;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.util.function.Function.identity;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Makes the report of one chain: the headline, the steps, the routes at the gap and the corrections.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class FailureBuilder {

    private static final int ONE = 1;

    private final GapChain chains;
    private final GapRoutes routes;
    private final GapReasons reasons;
    private final GapText words;
    private final ChainSteps steps;
    private final SpotSubjects subjects;
    private final UnusableShape unusableShape;

    @VisibleForTesting
    FailureReport build(final MapperContext ctx, final MethodPlan plan, final GapChain.Chain chain) {
        final var gaps = gaps(chain);
        final var found = reasons.of(chain.top(), chain.end());
        return isExplained(found, gaps)
                ? refused(ctx, plan, chain, gaps, found)
                : missing(ctx, plan, chain, gaps, found);
    }

    // A fallback says only that a conversion is missing. If the gap is in several places, their names say more.
    @VisibleForTesting
    boolean isExplained(final Map<String, GapReasons.Reason> found, final List<GapChain.Chain> gaps) {
        return !found.isEmpty()
                && (gaps.size() == ONE
                        || found.values().stream()
                                .anyMatch(each -> !each.getRefusal().isFallback()));
    }

    // No strategy says why: the headline names each conversion that is missing, after the fallback if there is one.
    @VisibleForTesting
    FailureReport missing(
            final MapperContext ctx,
            final MethodPlan plan,
            final GapChain.Chain chain,
            final List<GapChain.Chain> below,
            final Map<String, GapReasons.Reason> fallbacks) {
        final var gaps = below.stream().map(GapChain.Chain::end).distinct().collect(toUnmodifiableList());
        final var first = gaps.get(0);
        final var headline = introduced(fallbacks)
                + gaps.stream().map(gap -> text(ctx, plan, chain, gap)).collect(joining("; "));
        final var using = first.getGoal().getGoal().using().isPresent();
        final var report = common(ctx, plan, chain, below, subjects.of(ctx, plan, first.getSpot()))
                .code(using ? USING_MISFIT : NO_CONVERSION)
                .headline(headline);
        gaps.stream()
                .filter(gap -> gap.getGoal().getGoal().using().isEmpty())
                .flatMap(gap -> corrections(chain, gap))
                .forEach(report::correction);
        return report.build();
    }

    // The nearest reason stays in the headline, in front of the gaps that say where it comes from.
    @VisibleForTesting
    String introduced(final Map<String, GapReasons.Reason> fallbacks) {
        return fallbacks.keySet().stream()
                .findFirst()
                .map(reason -> reason + ": ")
                .orElse("");
    }

    @VisibleForTesting
    String text(final MapperContext ctx, final MethodPlan plan, final GapChain.Chain chain, final GapChain.Link gap) {
        return gap.getGoal()
                .getGoal()
                .using()
                .map(name -> words.misfit(ctx, plan, gap, name))
                .orElseGet(() -> words.noConversion(plan, gap)
                        + words.unusable(ctx, gap.getGoal())
                        + words.named(ctx, chain.top(), gap.getSpot()));
    }

    // What solves a gap: what the strategies propose, or else a method. The end of the chain shows the proposals as
    // routes.
    @VisibleForTesting
    Stream<String> corrections(final GapChain.Chain chain, final GapChain.Link gap) {
        final var proposed = gap.getGoal().getDeclines().stream()
                .flatMap(decline -> decline.getCorrection().stream())
                .collect(toUnmodifiableList());
        if (proposed.isEmpty()) {
            return Stream.of(words.addMethod(gap));
        }
        return gap.getGoal().equals(chain.end().getGoal()) ? Stream.empty() : proposed.stream();
    }

    // The reasons of the refusals. The first one is the headline.
    @VisibleForTesting
    FailureReport refused(
            final MapperContext ctx,
            final MethodPlan plan,
            final GapChain.Chain chain,
            final List<GapChain.Chain> below,
            final Map<String, GapReasons.Reason> found) {
        final var miss = chain.end();
        final var first = found.entrySet().iterator().next();
        final var refusal = first.getValue().getRefusal();
        final var named = words.named(ctx, chain.top(), miss.getSpot());
        final var text = placed(
                text(ctx, miss, first.getKey(), refusal), first.getValue().getSpot());
        final var report = common(ctx, plan, chain, below, position(ctx, plan, miss, refusal))
                .code(refusal.isFallback() ? NO_CONVERSION : REFUSED)
                .headline(naming(text, named) + argued(refusal, miss.getSpot()));
        listed(found).forEach((reason, each) -> report.route(route(reason, each.getRefusal())));
        final var own = concat(corrections(found).stream(), words.withoutSource(ctx, plan, miss.getGoal()).stream())
                .collect(toUnmodifiableList());
        own.forEach(report::correction);
        return report.replacing(!refusal.isFallback() && !own.isEmpty()).build();
    }

    // A fallback names no target.
    @VisibleForTesting
    String argued(final Refusal refusal, final Spot spot) {
        return refusal.isFallback() ? "" : words.targetOfArgument(spot);
    }

    // What each refusal proposes, at its own place.
    @VisibleForTesting
    List<String> corrections(final Map<String, GapReasons.Reason> found) {
        return found.values().stream()
                .flatMap(each -> each.getRefusal().getCorrection().apply(each.getSpot()).stream())
                .collect(toUnmodifiableList());
    }

    // A fallback says only that a conversion is missing, so a method that cannot be called is a part of it.
    @VisibleForTesting
    String text(final MapperContext ctx, final GapChain.Link miss, final String reason, final Refusal refusal) {
        return refusal.isFallback() ? reason + words.unusable(ctx, miss.getGoal()) : reason;
    }

    @VisibleForTesting
    Subject position(final MapperContext ctx, final MethodPlan plan, final GapChain.Link miss, final Refusal refusal) {
        return none().equals(refusal.getSubject()) ? subjects.of(ctx, plan, miss.getSpot()) : refusal.getSubject();
    }

    // One reason is the headline alone. More reasons are all routes.
    @VisibleForTesting
    Map<String, GapReasons.Reason> listed(final Map<String, GapReasons.Reason> found) {
        return found.size() > ONE ? found : Map.of();
    }

    @VisibleForTesting
    FailureReport.Route route(final String reason, final Refusal refusal) {
        final var subject = Stream.of(refusal.getSubject()).filter(not(none()::equals));
        return new FailureReport.Route("refused", reason, Optional.empty(), subject.collect(toUnmodifiableList()));
    }

    // The first line names the place of the gap. The method names the place of its return value.
    @VisibleForTesting
    String placed(final String text, final Spot spot) {
        return isReturnValue(spot) || text.contains(spot.what()) ? text : text + " (at " + spot.what() + ")";
    }

    @VisibleForTesting
    boolean isReturnValue(final Spot spot) {
        return spot.getPath().isEmpty() && !spot.isElement();
    }

    // A reason that says what using does is complete.
    @VisibleForTesting
    String naming(final String text, final String named) {
        return text.contains("using = ") ? text : text + named;
    }

    // What each report of a chain has, whatever its headline is.
    @VisibleForTesting
    FailureReport.FailureReportBuilder common(
            final MapperContext ctx,
            final MethodPlan plan,
            final GapChain.Chain chain,
            final List<GapChain.Chain> gaps,
            final Subject position) {
        final var end = chain.end().getGoal();
        final var method = Subjects.of(plan.getMethod().getMethod(), null, null);
        return FailureReport.builder()
                .method(plan.signature())
                .position(position)
                .declaration(method)
                .declaration(position)
                .steps(steps.of(ctx, gaps))
                .routes(shown(ctx, chain.end()))
                .hidden(routes.hidden(end));
    }

    // The chains to the gaps: the chain itself, or, if one rule alone needs several places at its end, a chain to each.
    @VisibleForTesting
    List<GapChain.Chain> gaps(final GapChain.Chain chain) {
        final var end = chain.end();
        return Optional.of(routes.shown(end.getGoal()))
                .filter(shown -> shown.size() == ONE)
                .map(shown -> shown.get(0))
                .filter(rule -> needsParts(chain, rule))
                .map(rule -> chains.parts(chain, rule)
                        .flatMap(part -> gaps(part).stream())
                        .collect(toUnmodifiableList()))
                .orElseGet(() -> List.of(chain));
    }

    // Whether the rule needs several places, no one of them alone, and no one of them is on the way to it.
    @VisibleForTesting
    boolean needsParts(final GapChain.Chain chain, final RuleNode rule) {
        final var goal = chain.end().getGoal();
        final var needed = routes.unreached(rule);
        return needed.size() > ONE
                && needed.stream().allMatch(operand -> routes.isPlace(goal, operand))
                && chain.getLinks().stream().noneMatch(link -> rule.needs().anyMatch(link.getGoal()::equals));
    }

    // The rules that the author can act on, then the declines with a correction.
    @VisibleForTesting
    List<FailureReport.Route> shown(final MapperContext ctx, final GapChain.Link end) {
        final var rules = routes.shown(end.getGoal()).stream().map(rule -> route(end, rule));
        final var declines = end.getGoal().getDeclines().stream()
                .filter(decline -> decline.getCorrection().isPresent())
                .map(this::route);
        final var unusable = unusableShape.of(ctx, end.getGoal()).stream().map(this::route);
        return Stream.of(rules, declines, unusable).flatMap(identity()).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    FailureReport.Route route(final GapChain.Link end, final RuleNode rule) {
        final var call = rule.getRule().getCall();
        final var subject = call.map(found -> Subjects.of(found.getMethod().getMethod(), null, null));
        final var needs = chains.needed(end, rule).stream()
                .map(chains::read)
                .map(needed ->
                        words.types(needed).trim() + " for " + needed.getSpot().what())
                .collect(joining(" and "));
        return new FailureReport.Route(
                steps.builtBy(rule),
                "it needs a conversion " + needs + ", and nothing gives it",
                Optional.empty(),
                subject.stream().collect(toUnmodifiableList()));
    }

    @VisibleForTesting
    FailureReport.Route route(final Decline decline) {
        return new FailureReport.Route(decline.getRoute(), decline.getReason(), decline.getCorrection(), List.of());
    }
}
