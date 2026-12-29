package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Extension;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.NoArgsConstructor;

// The sequence java.util.Set.
@AutoService(Extension.class)
@NoArgsConstructor
public final class SetContainer extends CollectionContainer {

    @Override
    protected Class<?> collectionType() {
        return Set.class;
    }

    @Override
    protected String singleton() {
        return "singleton";
    }

    @Override
    protected Class<?> copyType() {
        return LinkedHashSet.class;
    }
}
