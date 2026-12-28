package io.github.joke.percolate.processor.internal.stages.validate;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// The stable code of each kind of error of the search. The manual lists each one, so a code never changes its meaning.
@Getter
@RequiredArgsConstructor
public enum FailureCode {
    NO_CONVERSION("no-conversion"),
    REFUSED("refused"),
    NO_SOURCE("no-source"),
    USING_MISFIT("using-misfit"),
    USING_NULL("using-null"),
    AMBIGUOUS("ambiguous"),
    AMBIGUOUS_USING("ambiguous-using");

    private final String text;

    public String tag() {
        return "[percolate:" + text + "]";
    }
}
