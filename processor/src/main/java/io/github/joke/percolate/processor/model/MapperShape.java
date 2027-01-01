package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.method.ResolvedMethod;
import java.util.List;
import javax.lang.model.element.TypeElement;
import lombok.Value;

@Value
public class MapperShape {
    TypeElement type;
    List<ResolvedMethod> abstractMethods;
}
