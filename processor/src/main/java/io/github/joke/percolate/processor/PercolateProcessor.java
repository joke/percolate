package io.github.joke.percolate.processor;

import com.google.auto.common.BasicAnnotationProcessor;
import com.google.auto.service.AutoService;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.Processor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.processor.DaggerProcessorComponent.factory;
import static io.github.joke.percolate.processor.ProcessorOptions.CLASSES_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.COMPONENT_MODEL;
import static io.github.joke.percolate.processor.ProcessorOptions.DEBUG_GRAPHS;
import static io.github.joke.percolate.processor.ProcessorOptions.DOC_TAGS;
import static io.github.joke.percolate.processor.ProcessorOptions.HELPERS_STATIC;
import static io.github.joke.percolate.processor.ProcessorOptions.HELPERS_VISIBILITY;
import static io.github.joke.percolate.processor.ProcessorOptions.LOCALS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.LOCALS_VAR;
import static io.github.joke.percolate.processor.ProcessorOptions.METHODS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.NONNULL_ANNOTATIONS;
import static io.github.joke.percolate.processor.ProcessorOptions.NULLABLE_ANNOTATIONS;
import static io.github.joke.percolate.processor.ProcessorOptions.NULLNESS_DEFAULT;
import static io.github.joke.percolate.processor.ProcessorOptions.NULLNESS_UNREADABLE;
import static io.github.joke.percolate.processor.ProcessorOptions.PARAMETERS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.SWITCH_STYLE;
import static io.github.joke.percolate.processor.ProcessorOptions.TIME_ZONE;
import static io.github.joke.percolate.processor.ProcessorOptions.UNMAPPED_SOURCE;
import static io.github.joke.percolate.processor.ProcessorOptions.UNMAPPED_TARGET;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;
import static javax.lang.model.SourceVersion.latestSupported;
import static javax.lang.model.util.ElementFilter.typesIn;

@AutoService(Processor.class)
public final class PercolateProcessor extends BasicAnnotationProcessor {

    private final Function<ProcessingEnvironment, ProcessorComponent> componentFactory;
    private @Nullable ProcessorComponent component;

    // Whether the start check had no error.
    private boolean usable;

    public PercolateProcessor() {
        this(environment -> factory().create(new ProcessorModule(environment)));
    }

    @VisibleForTesting
    PercolateProcessor(final Function<ProcessingEnvironment, ProcessorComponent> componentFactory) {
        super();
        this.componentFactory = componentFactory;
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return latestSupported();
    }

    @Override
    public Set<String> getSupportedOptions() {
        final var own = Stream.of(
                DEBUG_GRAPHS,
                NULLABLE_ANNOTATIONS,
                NONNULL_ANNOTATIONS,
                NULLNESS_DEFAULT,
                NULLNESS_UNREADABLE,
                LOCALS_FINAL,
                LOCALS_VAR,
                PARAMETERS_FINAL,
                METHODS_FINAL,
                CLASSES_FINAL,
                DOC_TAGS,
                TIME_ZONE,
                SWITCH_STYLE,
                HELPERS_VISIBILITY,
                HELPERS_STATIC,
                COMPONENT_MODEL,
                UNMAPPED_TARGET,
                UNMAPPED_SOURCE);
        // The compiler asks after init, so the component is there and the extensions are checked.
        final var declared = Optional.ofNullable(component).stream()
                .flatMap(built -> built.startCheck().extensionOptions().stream());
        return concat(own, declared).collect(toUnmodifiableSet());
    }

    @Override
    @VisibleForTesting
    protected Iterable<? extends Step> steps() {
        if (component == null) {
            component = componentFactory.apply(processingEnv);
            usable = component.startCheck().check(processingEnv.getOptions());
        }
        // Without a step, no mapper is generated. The errors of the check fail the compilation.
        return usable ? List.of(requireNonNull(component).mapperStep()) : List.of();
    }

    // Ends the round for the mapper step, which checks the classes that the mappers of this round read against the
    // types that come from source. On the final round it also flushes the recorded no plan diagnostics for any mapper
    // still deferred: BasicAnnotationProcessor does not invoke a Step at processingOver, so a genuinely un-realisable
    // mapper (no later round ever completed its types) is diagnosed here. This is the only round-state the processor
    // touches; the pipeline stages stay round-agnostic.
    @Override
    @VisibleForTesting
    protected void postRound(final RoundEnvironment roundEnv) {
        if (component == null || !usable) {
            return;
        }
        final var mapperStep = component.mapperStep();
        if (roundEnv.processingOver()) {
            mapperStep.flushDeferredDiagnostics();
        }
        mapperStep.endRound(typesIn(roundEnv.getRootElements()));
    }
}
