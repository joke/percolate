package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.spi.Subject;
import java.util.List;
import java.util.Optional;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

// An error of the search as data. Only FailureRenderer makes text from it.
@Value
@Builder
public class FailureReport {

    FailureCode code;

    // The method that has no plan, as an error names it.
    String method;

    // What is wrong and where the gap is.
    String headline;

    // Where the error stands.
    Subject position;

    // The locations that the text names and that get no note, such as the method and its annotation.
    @Singular
    List<Subject> declarations;

    // From the result of the method to the gap.
    @Singular
    List<Step> steps;

    @Singular
    List<Route> routes;

    // The routes that are only counted.
    int hidden;

    @Singular
    List<String> corrections;

    // The corrections of the report replace those of its routes.
    boolean replacing;

    // One place of the chain.
    @Value
    public static class Step {
        String place;
        String types;
        Optional<String> builtBy;
        List<Subject> subjects;
    }

    // One way that was tried at the gap.
    @Value
    public static class Route {
        String name;
        String reason;
        Optional<String> correction;
        List<Subject> subjects;
    }
}
