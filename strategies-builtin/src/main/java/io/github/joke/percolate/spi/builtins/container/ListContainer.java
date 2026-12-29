package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Extension;
import java.util.ArrayList;
import java.util.List;
import lombok.NoArgsConstructor;

// The sequence java.util.List.
@AutoService(Extension.class)
@NoArgsConstructor
public final class ListContainer extends CollectionContainer {

    @Override
    protected Class<?> collectionType() {
        return List.class;
    }

    @Override
    protected String singleton() {
        return "singletonList";
    }

    @Override
    protected Class<?> copyType() {
        return ArrayList.class;
    }
}
