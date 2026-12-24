package io.github.joke.percolate.processor;

import io.github.joke.percolate.spi.Nullability;
import java.util.Map;
import java.util.Set;
import lombok.Builder;
import lombok.Value;

// Deliberately a data class since change tighten-testability-conventions moved every parsing decision to
// ProcessorOptionsReader (design D2) — the behaviour PMD looks for here is exactly what was extracted.
@SuppressWarnings("PMD.DataClass")
@Value
public class ProcessorOptions {

    public static final String DEBUG_GRAPHS = "percolate.debug.graphs";
    public static final String NULLABLE_ANNOTATIONS = "percolate.nullness.annotations.nullable";
    public static final String NONNULL_ANNOTATIONS = "percolate.nullness.annotations.nonnull";
    public static final String NULLNESS_DEFAULT = "percolate.nullness.default";
    public static final String NULLNESS_UNREADABLE = "percolate.nullness.unreadable";
    public static final String LOCALS_FINAL = "percolate.locals.final";
    public static final String LOCALS_VAR = "percolate.locals.var";
    public static final String PARAMETERS_FINAL = "percolate.parameters.final";
    public static final String METHODS_FINAL = "percolate.methods.final";
    public static final String CLASSES_FINAL = "percolate.classes.final";
    public static final String DOC_TAGS = "percolate.docTags";
    public static final String TIME_ZONE = "percolate.time.zone";
    public static final String SWITCH_STYLE = "percolate.switch.style";
    public static final String CONSTRUCTION_PREFERENCE = "percolate.construction.preference";
    public static final String HELPERS_VISIBILITY = "percolate.helpers.visibility";
    public static final String HELPERS_STATIC = "percolate.helpers.static";
    public static final String COMPONENT_MODEL = "percolate.component.model";

    boolean debugGraphs;
    Set<String> customNullableAnnotations;
    Set<String> customNonNullAnnotations;

    // The nullness of a position that has no annotation and no mark.
    Nullability nullnessDefault;

    // Whether the error for hidden annotations of compiled classes is switched off.
    boolean ignoreUnreadable;
    boolean localsFinal;
    boolean localsVar;
    boolean parametersFinal;
    boolean methodsFinal;
    boolean classesFinal;
    boolean docTags;

    // The raw -A option map, carried verbatim so the per-mapper ResolveCtx can answer ResolveCtx.option(key) for
    // any declared key without a per-feature field (change add-builder-assembly). The typed fields above exist
    // only for the engine-internal consumers; a strategy-consumed option — time.zone, switch.style,
    // construction.preference — has no field here and is parsed once, by the strategy that owns its meaning.
    Map<String, String> raw;

    @Builder
    public ProcessorOptions(
            final boolean debugGraphs,
            final Set<String> customNullableAnnotations,
            final Set<String> customNonNullAnnotations,
            final Nullability nullnessDefault,
            final boolean ignoreUnreadable,
            final boolean localsFinal,
            final boolean localsVar,
            final boolean parametersFinal,
            final boolean methodsFinal,
            final boolean classesFinal,
            final boolean docTags,
            final Map<String, String> raw) {
        this.debugGraphs = debugGraphs;
        this.customNullableAnnotations = Set.copyOf(customNullableAnnotations);
        this.customNonNullAnnotations = Set.copyOf(customNonNullAnnotations);
        this.nullnessDefault = nullnessDefault;
        this.ignoreUnreadable = ignoreUnreadable;
        this.localsFinal = localsFinal;
        this.localsVar = localsVar;
        this.parametersFinal = parametersFinal;
        this.methodsFinal = methodsFinal;
        this.classesFinal = classesFinal;
        this.docTags = docTags;
        this.raw = Map.copyOf(raw);
    }
}
