package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.processor.nullability.NullnessRelation;
import io.github.joke.percolate.processor.nullability.Supertypes;
import io.github.joke.percolate.spi.CallableMethods;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.SourceProjection;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static java.util.stream.Stream.concat;

// The per-mapper ResolveCtx the expansion driver hands to strategies. It is constructed once per mapper inside
// ExpandStage.run from the injected Types/Elements and the mapper's discovered CallableMethods, so there is no
// ThreadLocal bridging a singleton context (design D6). It exposes only .types(), .elements(),
// .callableMethods(), and the generic .option(key) lookup over the raw -A processor options — the single
// option-reading seam every strategy uses (change add-builder-assembly), replacing the former per-feature
// .configuredTimeZone() accessor; mapperType/currentMethod were dead and are gone.
final class CompileResolveCtx implements ResolveCtx {

    private final Elements elemElements;

    private final Types elemTypes;

    private final @Nullable CallableMethods elemCallableMethods;

    private final Map<String, String> elemOptions;
    private final NullabilityResolver elemNullness;
    private final List<SourceProjection> projections;
    private final Supertypes supertypes;
    private final NullnessRelation nullnessRelation;

    CompileResolveCtx(
            final Elements elemElements,
            final Types elemTypes,
            final @Nullable CallableMethods elemCallableMethods,
            final Map<String, String> elemOptions,
            final NullabilityResolver elemNullness,
            final List<SourceProjection> projections) {
        this.elemElements = elemElements;
        this.elemTypes = elemTypes;
        this.elemCallableMethods = elemCallableMethods;
        this.elemOptions = elemOptions;
        this.elemNullness = elemNullness;
        this.projections = projections;
        this.supertypes = new Supertypes(elemTypes, elemNullness);
        this.nullnessRelation = new NullnessRelation(elemTypes, supertypes);
    }

    @Override
    public Types types() {
        return elemTypes;
    }

    @Override
    public Elements elements() {
        return elemElements;
    }

    @Override
    public @Nullable CallableMethods callableMethods() {
        return elemCallableMethods;
    }

    @Override
    public Optional<String> option(final String key) {
        return Optional.ofNullable(elemOptions.get(key));
    }

    @Override
    public TypeUse typeUse(final TypeMirror type, final Element declaration) {
        return elemNullness.resolve(type, declaration);
    }

    @Override
    public boolean fits(final TypeUse value, final TypeUse demanded) {
        return isSubtype(value.getType(), demanded.getType()) && nullnessRelation.fits(value, demanded);
    }

    // The compiler calls an int a subtype of a long. Here a primitive type fits only itself: a strategy converts it.
    @VisibleForTesting
    boolean isSubtype(final TypeMirror value, final TypeMirror demanded) {
        if (isPrimitive(value) || isPrimitive(demanded)) {
            return isSameType(value, demanded);
        }
        return elemTypes.isSubtype(value, demanded);
    }

    @Override
    public boolean isAssignable(final TypeUse value, final TypeUse demanded) {
        return isAssignable(value.getType(), demanded.getType()) && nullnessRelation.fits(value, demanded);
    }

    @Override
    public Optional<TypeUse> asSuper(final TypeUse use, final TypeElement supertype) {
        return supertypes.asSuper(use, supertype);
    }

    @Override
    public Stream<TypeUse> viewsOf(final TypeUse source) {
        return concat(Stream.of(source), projections.stream().flatMap(projection -> projection.project(source, this)));
    }
}
