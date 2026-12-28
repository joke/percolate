package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.spi.Subject;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.processor.internal.stages.validate.FailureCode.REFUSED;
import static java.lang.String.join;
import static java.util.Collections.reverse;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Makes the one diagnostic of a failure. The first line is complete, and each later line has a label, so that it stays
// readable if an IDE joins the lines.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class FailureRenderer {

    // The number of notes of one error.
    private static final int NOTES = 8;

    private static final int ONE = 1;

    private final LocationNames locations;

    Diagnostic render(final FailureReport report, final Element mapper) {
        final var lines = Stream.of(
                        Stream.of(firstLine(report)),
                        report.getSteps().stream().map(this::step),
                        report.getRoutes().stream().map(this::route),
                        hidden(report).stream(),
                        corrections(report).map(correction -> "| fix: " + correction),
                        names(report, mapper).map(name -> "| at: " + name))
                .flatMap(identity())
                .collect(toUnmodifiableList());
        return error(report.getPosition(), join("\n", lines)).withRelated(notes(report, mapper));
    }

    // The code, the method, what is wrong and where. A headline that names the method is not changed.
    @VisibleForTesting
    String firstLine(final FailureReport report) {
        final var method = report.getHeadline().contains(report.getMethod()) ? "" : report.getMethod() + ": ";
        return report.getCode().tag() + " " + method + report.getHeadline();
    }

    @VisibleForTesting
    String step(final FailureReport.Step step) {
        return "| chain: " + step.getPlace() + ": " + step.getTypes()
                + step.getBuiltBy().map(built -> ", built by " + built).orElse("");
    }

    @VisibleForTesting
    String route(final FailureReport.Route route) {
        return "| route: " + route.getName() + ": " + route.getReason();
    }

    @VisibleForTesting
    Optional<String> hidden(final FailureReport report) {
        final var count = report.getHidden();
        if (count == 0) {
            return Optional.empty();
        }
        return Optional.of("| route: " + count + " other " + (count == ONE ? "route" : "routes") + " stopped");
    }

    // Each correction one time. The correction of a refusal solves its reason, so the proposals of the routes would
    // only repeat it in a weaker form.
    @VisibleForTesting
    Stream<String> corrections(final FailureReport report) {
        final var proposed = report.getRoutes().stream()
                .flatMap(route -> route.getCorrection().stream())
                .filter(correction ->
                        report.getCode() != REFUSED || report.getCorrections().isEmpty());
        return concat(proposed, report.getCorrections().stream()).distinct();
    }

    // Each location one time, from the method to the gap.
    @VisibleForTesting
    Stream<String> names(final FailureReport report, final Element mapper) {
        return concat(report.getDeclarations().stream(), subjects(report).stream())
                .flatMap(subject -> locations.locate(subject, mapper).stream())
                .map(LocationNames.Location::getName)
                .distinct();
    }

    // The locations of the chain and of the routes, from the method to the gap.
    @VisibleForTesting
    List<Subject> subjects(final FailureReport report) {
        return concat(
                        report.getSteps().stream().map(FailureReport.Step::getSubjects),
                        report.getRoutes().stream().map(FailureReport.Route::getSubjects))
                .flatMap(Collection::stream)
                .collect(toUnmodifiableList());
    }

    // One note for each element in a source, the nearest to the gap first.
    @VisibleForTesting
    List<Diagnostic.Related> notes(final FailureReport report, final Element mapper) {
        final var nearest = new ArrayList<>(subjects(report));
        reverse(nearest);
        final var perElement = nearest.stream()
                .flatMap(subject -> locations.locate(subject, mapper).stream())
                .filter(LocationNames.Location::isInSource)
                .collect(toMap(
                        LocationNames.Location::getElement, identity(), (first, second) -> first, LinkedHashMap::new));
        return perElement.values().stream()
                .limit(NOTES)
                .map(location -> new Diagnostic.Related(
                        location.getSubject(), report.getCode().tag() + " " + location.getName()))
                .collect(toUnmodifiableList());
    }
}
