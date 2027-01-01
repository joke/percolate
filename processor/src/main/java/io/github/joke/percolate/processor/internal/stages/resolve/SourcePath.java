package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Set;
import javax.lang.model.element.Element;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// A source path as it resolves against the type of its parameter: each segment with its name and what it reads, and
// each type that the value at its end can have. A path that does not exist has no type.
@Value
public class SourcePath {

    List<Segment> segments;
    List<TypeUse> types;

    @VisibleForTesting
    List<String> names() {
        return segments.stream().map(Segment::getName).collect(toUnmodifiableList());
    }

    // One segment with the declarations of the members that its reads state. A parameter has none.
    @Value
    public static class Segment {
        String name;
        Set<Element> members;
    }
}
