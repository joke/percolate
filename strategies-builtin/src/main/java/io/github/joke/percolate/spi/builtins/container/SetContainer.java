package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Container;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;

// The sequence java.util.Set.
@AutoService(Container.class)
@NoArgsConstructor
public final class SetContainer extends CollectionContainer {

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isSet(type);
    }

    @Override
    protected Class<?> collectionType() {
        return Set.class;
    }

    @Override
    protected String collector() {
        return "toSet";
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
