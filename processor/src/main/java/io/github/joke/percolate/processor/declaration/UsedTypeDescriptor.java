package io.github.joke.percolate.processor.declaration;

import io.github.joke.percolate.spi.Subject;
import javax.lang.model.element.TypeElement;
import lombok.Value;
import org.jspecify.annotations.Nullable;

// One entry of a uses declaration read as plain data. element is null when the entry is neither a class nor an
// interface, and name is then the source form of the type.
@Value
public class UsedTypeDescriptor {
    @Nullable
    TypeElement element;

    String name;
    String simpleName;
    boolean generic;
    boolean mapper;
    Subject position;
}
