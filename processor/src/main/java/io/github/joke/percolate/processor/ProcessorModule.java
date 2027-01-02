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
import io.github.joke.percolate.processor.internal.stages.validate.ReportWarningsStage;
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
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.accessor.Accessor;
import io.github.joke.percolate.spi.construction.Construction;
import io.github.joke.percolate.spi.container.Container;
import io.github.joke.percolate.spi.container.Presence;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.directive.DirectiveReader;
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
import static java.lang.Class.forName;
import static java.lang.Runtime.version;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;

// Dagger requires every @Provides method on a @Module to be static, so the whole class is framework-mandated
// statics. Suppressed here rather than five times over, which would itself trip AvoidDuplicateLiterals.
@SuppressWarnings("PMD.StaticMethodsModifyStaticState")
@Module
@RequiredArgsConstructor(onConstructor_ = @Inject)
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public final class ProcessorModule {

    // The processor of Lombok. Lombok exports no type for it.
    private static final String LOMBOK_PROCESSOR = "lombok.launch.AnnotationProcessorHider$AnnotationProcessor";

    // The packages of the Eclipse compiler.
    private static final String ECLIPSE = "org.eclipse.jdt.";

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

    // Whether Lombok adds members in later rounds of this compiler, which LombokRounds waits for.
    @VisibleForTesting
    @Provides
    @Named("lombokProcesses")
    boolean lombokProcesses() {
        return lombokProcesses(
                LOMBOK_PROCESSOR, processingEnvironment.getClass().getName());
    }

    // In Eclipse, Lombok is a part of the compiler: its members exist when a processor runs. The check excludes
    // Eclipse and does not ask for javac, because a build tool can wrap the environment of javac.
    @VisibleForTesting
    boolean lombokProcesses(final String processor, final String environment) {
        return !environment.startsWith(ECLIPSE) && isLoadable(processor);
    }

    // Asks the loader of percolate, because a build tool loads all processors of a path with one loader. The class is
    // not initialized.
    @VisibleForTesting
    boolean isLoadable(final String className) {
        try {
            forName(className, false, ProcessorModule.class.getClassLoader());
            return true;
        } catch (final ClassNotFoundException absent) {
            return false;
        }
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
            final List<Container> containers,
            final ProcessorOptions processorOptions) {
        return new JspecifyNullabilityResolver(
                annotations,
                nonNullContent(containers),
                processorOptions.getNullness().getNullnessDefault());
    }

    // The types whose content is never null (design D4 of change split-extension-roles): each presence type, and each
    // sequence that cannot contain null.
    @VisibleForTesting
    Set<String> nonNullContent(final List<Container> containers) {
        return containers.stream()
                .filter(container -> container instanceof Presence
                        || (container instanceof Sequence && !((Sequence) container).acceptsNullElements()))
                .map(Container::typeName)
                .collect(toUnmodifiableSet());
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
            final ReportWarningsStage reportWarnings,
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
                                reportWarnings,
                                dumpPlan,
                                generateStage))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    @Provides
    static List<Extension> extensions(final Extensions extensions) {
        return extensions.getAll();
    }

    // One list for each role, with the same instances as the list of all extensions.
    @VisibleForTesting
    @Provides
    static List<Conversion> conversions(final Extensions extensions) {
        return extensions.of(Conversion.class);
    }

    // One list for each role, with the same instances as the list of all extensions.
    @VisibleForTesting
    @Provides
    static List<RuleStrategy> ruleStrategies(final Extensions extensions) {
        return extensions.of(RuleStrategy.class);
    }

    @VisibleForTesting
    @Provides
    static List<Construction> constructions(final Extensions extensions) {
        return extensions.of(Construction.class);
    }

    @VisibleForTesting
    @Provides
    static List<Accessor> accessors(final Extensions extensions) {
        return extensions.of(Accessor.class);
    }

    @VisibleForTesting
    @Provides
    static List<DirectiveReader> directiveReaders(final Extensions extensions) {
        return extensions.of(DirectiveReader.class);
    }

    @VisibleForTesting
    @Provides
    static List<Container> containers(final Extensions extensions) {
        return extensions.of(Container.class);
    }

    @VisibleForTesting
    @Provides
    static List<TextForm> textForms(final Extensions extensions) {
        return extensions.of(TextForm.class);
    }
}
