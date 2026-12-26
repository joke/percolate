package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.Subject;
import java.util.List;
import lombok.Value;

// One DirectiveSink.bindAll call recorded by a reader: the open properties of a target get the equally named ones of a
// source. It is no Bind, because it names no property of the target.
@Value
public class Fill {
    List<String> targetPath;
    List<String> sourcePath;
    Subject subject;
}
