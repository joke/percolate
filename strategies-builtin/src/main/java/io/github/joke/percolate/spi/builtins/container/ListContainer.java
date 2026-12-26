package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Container;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.ArrayList;
import java.util.List;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;

// The sequence java.util.List.
@AutoService(Container.class)
@NoArgsConstructor
public final class ListContainer extends CollectionContainer {

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isList(type);
    }

    @Override
    protected Class<?> collectionType() {
        return List.class;
    }

    @Override
    protected String collector() {
        return "toList";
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
