package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.Subject;
import javax.lang.model.element.TypeElement;
import lombok.Value;

// One usable type of a mapper's uses declaration: the field the generated class keeps it in, whether it is a @Mapper,
// and the position of the
// declaration for a later diagnostic.
@Value
public class UsedType {
    TypeElement type;
    String fieldName;
    boolean mapper;
    Subject position;
}
