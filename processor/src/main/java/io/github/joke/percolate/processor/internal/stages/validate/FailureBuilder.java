package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.spi.Decline;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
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
        final var found = reasons.of(chain.top(), chain.end());
        return found.isEmpty() ? missing(ctx, plan, chain) : refused(ctx, plan, chain, found);
    }

    // No strategy says why: the headline names each conversion that is missing.
    @VisibleForTesting
    FailureReport missing(final MapperContext ctx, final MethodPlan plan, final GapChain.Chain chain) {
        final var gaps = gaps(chain);
        final var first = gaps.get(0);
        final var headline =
                gaps.stream().map(gap -> text(ctx, plan, chain, gap)).collect(joining("; "));
        final var using = first.getGoal().getGoal().using().isPresent();
        final var report = common(ctx, plan, chain, gaps, subjects.of(ctx, plan, first.getSpot()))
                .code(using ? USING_MISFIT : NO_CONVERSION)
                .headline(headline);
        gaps.stream()
                .filter(gap -> gap.getGoal().getGoal().using().isEmpty())
                .flatMap(gap -> corrections(chain, gap))
                .forEach(report::correction);
        return report.build();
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
            final Map<String, GapReasons.Reason> found) {
        final var miss = chain.end();
        final var first = found.entrySet().iterator().next();
        final var refusal = first.getValue().getRefusal();
        final var named = words.named(ctx, chain.top(), miss.getSpot());
        final var report = common(ctx, plan, chain, List.of(miss), position(ctx, plan, miss, refusal))
                .code(REFUSED)
                .headline(naming(text(ctx, miss, first.getKey(), refusal), named));
        listed(found).forEach((reason, each) -> report.route(route(reason, each.getRefusal())));
        final var own = corrections(found);
        own.forEach(report::correction);
        return report.replacing(!refusal.isFallback() && !own.isEmpty()).build();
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
            final List<GapChain.Link> gaps,
            final Subject position) {
        final var end = chain.end().getGoal();
        final var method = Subjects.of(plan.getMethod().getMethod(), null, null);
        return FailureReport.builder()
                .method(plan.signature())
                .position(position)
                .declaration(method)
                .declaration(position)
                .steps(steps.of(ctx, chain, gaps))
                .routes(shown(ctx, chain.end()))
                .hidden(routes.hidden(end));
    }

    // The gaps of the chain: its end, or, if one rule alone needs several places there, each of them.
    @VisibleForTesting
    List<GapChain.Link> gaps(final GapChain.Chain chain) {
        final var end = chain.end();
        return Optional.of(routes.shown(end.getGoal()))
                .filter(shown -> shown.size() == ONE)
                .map(shown -> shown.get(0))
                .filter(rule -> needsParts(end.getGoal(), rule))
                .map(rule -> chains.needed(end, rule))
                .orElseGet(() -> List.of(end));
    }

    // Whether the rule needs several places, and no one of them alone.
    @VisibleForTesting
    boolean needsParts(final GoalNode goal, final RuleNode rule) {
        final var needed = routes.unreached(rule);
        return needed.size() > ONE && needed.stream().allMatch(operand -> routes.isPlace(goal, operand));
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
