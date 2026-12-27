package io.github.joke.percolate.processor;

import dagger.Module;
import dagger.Provides;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.internal.stages.discover.DiscoverAbstractMethodsStage;
import io.github.joke.percolate.processor.internal.stages.discover.DiscoverCallableMethodsStage;
import io.github.joke.percolate.processor.internal.stages.discover.DiscoverMappingsStage;
import io.github.joke.percolate.processor.internal.stages.discover.DiscoverUsedTypesStage;
import io.github.joke.percolate.processor.internal.stages.discover.RefuseIgnoredDeclarationsStage;
import io.github.joke.percolate.processor.internal.stages.dump.DumpFullGraphStage;
import io.github.joke.percolate.processor.internal.stages.dump.DumpPlanStage;
import io.github.joke.percolate.processor.internal.stages.expand.ExpandStage;
import io.github.joke.percolate.processor.internal.stages.expand.ExtractPlanStage;
import io.github.joke.percolate.processor.internal.stages.generate.GenerateStage;
import io.github.joke.percolate.processor.internal.stages.generate.component.CdiComponentModel;
import io.github.joke.percolate.processor.internal.stages.generate.component.ComponentModel;
import io.github.joke.percolate.processor.internal.stages.generate.component.DefaultComponentModel;
import io.github.joke.percolate.processor.internal.stages.generate.component.JakartaComponentModel;
import io.github.joke.percolate.processor.internal.stages.generate.component.JavaxComponentModel;
import io.github.joke.percolate.processor.internal.stages.generate.component.SpringComponentModel;
import io.github.joke.percolate.processor.internal.stages.resolve.ResolveNamesStage;
import io.github.joke.percolate.processor.internal.stages.validate.RealisationDiagnosticsStage;
import io.github.joke.percolate.processor.internal.stages.validate.ReportRuleWarningsStage;
import io.github.joke.percolate.processor.internal.stages.validate.ValidateAmbiguityStage;
import io.github.joke.percolate.processor.internal.stages.validate.ValidateCheckedExceptionsStage;
import io.github.joke.percolate.processor.internal.stages.validate.ValidateMethodCyclesStage;
import io.github.joke.percolate.processor.internal.stages.validate.ValidateNoDuplicateTargetsStage;
import io.github.joke.percolate.processor.internal.stages.validate.ValidateOptionConsumptionStage;
import io.github.joke.percolate.processor.internal.stages.validate.ValidateSourceParametersStage;
import io.github.joke.percolate.processor.model.UnmappedLevels;
import io.github.joke.percolate.processor.nullability.JspecifyNullabilityResolver;
import io.github.joke.percolate.processor.nullability.NullabilityAnnotations;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.Container;
import io.github.joke.percolate.spi.DirectiveReader;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.NonNullContent;
import io.github.joke.percolate.spi.TextForm;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.processing.Filer;
import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.nullability.NullabilityAnnotations.jspecifyDefaults;
import static java.lang.Runtime.version;
import static java.util.Comparator.comparing;
import static java.util.ServiceLoader.load;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;
import static java.util.stream.StreamSupport.stream;

// Dagger requires every @Provides method on a @Module to be static, so the whole class is framework-mandated
// statics. Suppressed here rather than five times over, which would itself trip AvoidDuplicateLiterals.
@SuppressWarnings("PMD.StaticMethodsModifyStaticState")
@Module
@RequiredArgsConstructor(onConstructor_ = @Inject)
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public final class ProcessorModule {

    private final ProcessingEnvironment processingEnvironment;

    @VisibleForTesting
    @Provides
    Elements elements() {
        return processingEnvironment.getElementUtils();
    }

    @VisibleForTesting
    @Provides
    Types types() {
        return processingEnvironment.getTypeUtils();
    }

    @VisibleForTesting
    @Provides
    Messager messager() {
        return processingEnvironment.getMessager();
    }

    // The version of the compiler that runs this processor.
    @VisibleForTesting
    @Provides
    @Named("compilerVersion")
    int compilerVersion() {
        return version().feature();
    }

    @VisibleForTesting
    @Provides
    Filer filer() {
        return processingEnvironment.getFiler();
    }

    @VisibleForTesting
    @Provides
    ProcessorOptions processorOptions(final ProcessorOptionsReader reader) {
        return reader.from(processingEnvironment.getOptions());
    }

    // The modifier policy the generate stage puts on every strategy-requested class member. Provided on its own
    // rather than as a ProcessorOptions field so that stage injects exactly what it needs (change
    // add-setter-assembly); ProcessorOptionsReader remains the one parser for both helpers.* options.
    @VisibleForTesting
    @Provides
    HelperStyle helperStyle(final ProcessorOptionsReader reader) {
        return reader.helperStyle(processingEnvironment.getOptions());
    }

    // Provided on its own rather than as a ProcessorOptions field, like HelperStyle: only the class generation
    // reads it (change add-component-models).
    @VisibleForTesting
    @Provides
    @Named("componentModel")
    String componentModel(final ProcessorOptionsReader reader) {
        return reader.componentModel(processingEnvironment.getOptions());
    }

    // The levels of the options for unmapped properties. Provided on its own, like HelperStyle: only the discovery of
    // the declarations reads them.
    @VisibleForTesting
    @Provides
    UnmappedLevels unmappedLevels(final ProcessorOptionsReader reader) {
        return reader.unmappedLevels(processingEnvironment.getOptions());
    }

    // The supported component models, in the order an unknown-token error lists them.
    @VisibleForTesting
    @Provides
    static List<ComponentModel> componentModels() {
        return List.of(
                new DefaultComponentModel(),
                new SpringComponentModel(),
                new JakartaComponentModel(),
                new JavaxComponentModel(),
                new CdiComponentModel());
    }

    // The target SourceVersion, read once from the environment — the enum-conversion strategy's codegen resolves
    // switch.style's AUTO against it; the engine itself reads no version.
    @VisibleForTesting
    @Provides
    SourceVersion sourceVersion() {
        return processingEnvironment.getSourceVersion();
    }

    @VisibleForTesting
    @Provides
    @Singleton
    NullabilityAnnotations nullabilityAnnotations(final ProcessorOptions processorOptions) {
        final var defaults = jspecifyDefaults();
        return new NullabilityAnnotations(
                union(defaults.getNullableFqns(), processorOptions.getNullness().getCustomNullableAnnotations()),
                union(defaults.getNonNullFqns(), processorOptions.getNullness().getCustomNonNullAnnotations()),
                defaults.getMarkedFqns(),
                defaults.getUnmarkedFqns());
    }

    @VisibleForTesting
    Set<String> union(final Set<String> defaults, final Set<String> additional) {
        return concat(defaults.stream(), additional.stream()).collect(toUnmodifiableSet());
    }

    @VisibleForTesting
    @Provides
    @Singleton
    NullabilityResolver nullabilityResolver(
            final NullabilityAnnotations annotations,
            final List<NonNullContent> nonNullContents,
            final ProcessorOptions processorOptions) {
        return new JspecifyNullabilityResolver(
                annotations,
                nonNullContents.stream()
                        .flatMap(content -> content.typeNames().stream())
                        .collect(toUnmodifiableSet()),
                processorOptions.getNullness().getNullnessDefault());
    }

    @VisibleForTesting
    @Provides
    @Named("discover")
    static List<Stage> discoverStages(
            final DiscoverAbstractMethodsStage discoverAbstractMethods,
            final DiscoverMappingsStage discoverMappings,
            final RefuseIgnoredDeclarationsStage refuseIgnoredDeclarations,
            final DiscoverUsedTypesStage discoverUsedTypes,
            final DiscoverCallableMethodsStage discoverCallableMethods) {
        return List.of(
                discoverAbstractMethods,
                discoverMappings,
                refuseIgnoredDeclarations,
                discoverUsedTypes,
                discoverCallableMethods);
    }

    @VisibleForTesting
    @Provides
    @SuppressWarnings("PMD.ExcessiveParameterList")
    static List<Stage> stages(
            @Named("discover") final List<Stage> discoverStages,
            final ValidateNoDuplicateTargetsStage validateNoDuplicateTargets,
            final ValidateSourceParametersStage validateSourceParameters,
            final ResolveNamesStage resolveNames,
            final ExpandStage expand,
            final ExtractPlanStage extractPlan,
            final DumpFullGraphStage dumpFullGraph,
            final ValidateOptionConsumptionStage validateOptionConsumption,
            final RealisationDiagnosticsStage realisationDiagnostics,
            final ValidateAmbiguityStage validateAmbiguity,
            final ValidateMethodCyclesStage validateMethodCycles,
            final ValidateCheckedExceptionsStage validateCheckedExceptions,
            final ReportRuleWarningsStage reportRuleWarnings,
            final DumpPlanStage dumpPlan,
            final GenerateStage generateStage) {
        return concat(
                        discoverStages.stream(),
                        Stream.<Stage>of(
                                validateNoDuplicateTargets,
                                validateSourceParameters,
                                // Each name is resolved before the search, which takes only methods without an error.
                                resolveNames,
                                expand,
                                extractPlan,
                                // Renders the view also of a mapper without a plan; MapperStep writes it.
                                dumpFullGraph,
                                // The errors are known before the stages that write a file, so that a mapper of a
                                // later round writes each file one time.
                                validateOptionConsumption,
                                realisationDiagnostics,
                                validateAmbiguity,
                                validateMethodCycles,
                                validateCheckedExceptions,
                                // After the last error: a warning is only about a mapper that is generated.
                                reportRuleWarnings,
                                dumpPlan,
                                generateStage))
                .collect(toUnmodifiableList());
    }

    // The single ExpansionStrategy list, loaded once and tried as one round each pass (no kind-ordering). Ordered
    // by FQN, so that the graph and the generated file are repeatable; the order has no effect on the selected plan.
    @VisibleForTesting
    @Singleton
    @Provides
    static List<ExpansionStrategy> expansionStrategies() {
        return stream(
                        load(ExpansionStrategy.class, ProcessorModule.class.getClassLoader())
                                .spliterator(),
                        false)
                .sorted(comparing(strategy -> strategy.getClass().getName()))
                .collect(toUnmodifiableList());
    }

    // The DirectiveReader list (design D7 of change decouple-engine-from-strategy-semantics), loaded once via
    // ServiceLoader exactly as ExpansionStrategy is; ordered by FQN for deterministic discovery.
    @VisibleForTesting
    @Singleton
    @Provides
    static List<DirectiveReader> directiveReaders() {
        return stream(
                        load(DirectiveReader.class, ProcessorModule.class.getClassLoader())
                                .spliterator(),
                        false)
                .sorted(comparing(reader -> reader.getClass().getName()))
                .collect(toUnmodifiableList());
    }

    // Each sequence and presence type, in the order of their names, so that the first match is always the same one.
    @VisibleForTesting
    @Singleton
    @Provides
    static List<Container> containers() {
        return stream(
                        load(Container.class, ProcessorModule.class.getClassLoader())
                                .spliterator(),
                        false)
                .sorted(comparing(container -> container.getClass().getName()))
                .collect(toUnmodifiableList());
    }

    // Each form for texts, in the order of their names, so that an error names them in the same order.
    @VisibleForTesting
    @Singleton
    @Provides
    static List<TextForm> textForms() {
        return stream(
                        load(TextForm.class, ProcessorModule.class.getClassLoader())
                                .spliterator(),
                        false)
                .sorted(comparing(form -> form.getClass().getName()))
                .collect(toUnmodifiableList());
    }

    // The declarations of types whose content is never null (design D3 of change element-nullness), loaded once. Their
    // names go into one set, so their order has no effect.
    @VisibleForTesting
    @Singleton
    @Provides
    static List<NonNullContent> nonNullContents() {
        return stream(
                        load(NonNullContent.class, ProcessorModule.class.getClassLoader())
                                .spliterator(),
                        false)
                .collect(toUnmodifiableList());
    }
}
