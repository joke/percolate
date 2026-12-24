package io.github.joke.percolate.processor.nullability;

import io.github.joke.percolate.TypeAnnotationProbe;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import javax.lang.model.util.Elements;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static javax.lang.model.util.ElementFilter.methodsIn;

// Whether this compiler hides the type annotations of compiled classes (design D4 of change
// align-nullness-with-jspecify). Neither the version of the JDK nor a compiler argument can tell that: JDK 17 and 21
// hide them without -XDaddTypeAnnotationsToSymbol=true, and some updates of JDK 17 ignore the argument. Thus it asks
// the compiler about a compiled type annotation of the annotations module, one time for each compilation.
@Singleton
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class HiddenTypeAnnotations {

    private final Elements elements;

    @Getter(lazy = true)
    private final boolean hidden = probe();

    // False without the probe: percolate reports only what it can prove.
    @VisibleForTesting
    boolean probe() {
        final var probe = elements.getTypeElement(TypeAnnotationProbe.class.getCanonicalName());
        return probe != null
                && methodsIn(probe.getEnclosedElements()).stream()
                        .anyMatch(method -> method.getReturnType()
                                .getAnnotationMirrors()
                                .isEmpty());
    }
}
