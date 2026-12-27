package io.github.joke.percolate.processor

import io.github.joke.percolate.processor.model.UnmappedLevels
import io.github.joke.percolate.spi.UnmappedLevel
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.processor.internal.stages.resolve.ResolveNamesStage
import io.github.joke.percolate.processor.internal.stages.Stage
import io.github.joke.percolate.processor.internal.stages.discover.DiscoverAbstractMethodsStage
import io.github.joke.percolate.processor.internal.stages.discover.DiscoverCallableMethodsStage
import io.github.joke.percolate.processor.internal.stages.discover.DiscoverMappingsStage
import io.github.joke.percolate.processor.internal.stages.discover.DiscoverUsedTypesStage
import io.github.joke.percolate.processor.internal.stages.discover.RefuseIgnoredDeclarationsStage
import io.github.joke.percolate.processor.internal.stages.dump.DumpFullGraphStage
import io.github.joke.percolate.processor.internal.stages.dump.DumpPlanStage
import io.github.joke.percolate.processor.internal.stages.expand.ExpandStage
import io.github.joke.percolate.processor.internal.stages.expand.ExtractPlanStage
import io.github.joke.percolate.processor.internal.stages.generate.GenerateStage
import io.github.joke.percolate.processor.internal.stages.generate.component.CdiComponentModel
import io.github.joke.percolate.processor.internal.stages.generate.component.DefaultComponentModel
import io.github.joke.percolate.processor.internal.stages.generate.component.JakartaComponentModel
import io.github.joke.percolate.processor.internal.stages.generate.component.JavaxComponentModel
import io.github.joke.percolate.processor.internal.stages.generate.component.SpringComponentModel
import io.github.joke.percolate.processor.internal.stages.validate.RealisationDiagnosticsStage
import io.github.joke.percolate.processor.internal.stages.validate.ReportRuleWarningsStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateAmbiguityStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateCheckedExceptionsStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateMethodCyclesStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateNoDuplicateTargetsStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateOptionConsumptionStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateSourceParametersStage
import io.github.joke.percolate.spi.DirectiveReader
import io.github.joke.percolate.spi.DirectiveSink
import io.github.joke.percolate.spi.ExpansionStrategy
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Container
import io.github.joke.percolate.spi.TextForm
import io.github.joke.percolate.lib.javapoet.CodeBlock
import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import io.github.joke.percolate.spi.NonNullContent
import io.github.joke.percolate.spi.Nullability
import static io.github.joke.percolate.processor.nullability.NullabilityAnnotations.jspecifyDefaults
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.annotation.processing.Filer
import javax.annotation.processing.Messager
import javax.annotation.processing.ProcessingEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Modifier
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements
import javax.lang.model.util.Types

/**
 * {@link ProcessorModule} seam, unit-tested directly: the Dagger bindings are exercised as plain methods. The
 * environment-facing providers delegate to the {@link ProcessingEnvironment}; the nullability binding merges the
 * configured custom annotations onto the jspecify defaults; and the stage-list providers thread the stages in the
 * documented pipeline order.
 */
@Tag('unit')
class ProcessorModuleSpec extends Specification {

    ProcessingEnvironment env = Mock()
    @Subject
    ProcessorModule module = new ProcessorModule(env)

    def 'elements delegates to the processing environment'() {
        Elements elements = Mock()

        when:
        def result = module.elements()

        then:
        1 * env.elementUtils >> elements
        0 * _

        expect:
        result.is(elements)
    }

    def 'types delegates to the processing environment'() {
        Types types = Mock()

        when:
        def result = module.types()

        then:
        1 * env.typeUtils >> types
        0 * _

        expect:
        result.is(types)
    }

    def 'messager delegates to the processing environment'() {
        Messager messager = Mock()

        when:
        def result = module.messager()

        then:
        1 * env.messager >> messager
        0 * _

        expect:
        result.is(messager)
    }

    def 'filer delegates to the processing environment'() {
        Filer filer = Mock()

        when:
        def result = module.filer()

        then:
        1 * env.filer >> filer
        0 * _

        expect:
        result.is(filer)
    }

    def 'processorOptions are parsed from the environment options'() {
        when:
        def result = module.processorOptions(new ProcessorOptionsReader())

        then:
        1 * env.options >> ['percolate.docTags': 'true']
        0 * _

        expect:
        result.docTags
    }

    def 'nullabilityAnnotations returns the jspecify defaults when no custom annotations are configured'() {
        def options = defaultOptions()

        when:
        def annotations = module.nullabilityAnnotations(options)

        then:
        0 * _

        expect:
        verifyAll(annotations) {
            nullableFqns == ['org.jspecify.annotations.Nullable'] as Set
            nonNullFqns == ['org.jspecify.annotations.NonNull'] as Set
            markedFqns == ['org.jspecify.annotations.NullMarked'] as Set
            unmarkedFqns == ['org.jspecify.annotations.NullUnmarked'] as Set
        }
    }

    def 'nullabilityAnnotations merges the additional annotations onto the defaults, keeping the marks'() {
        def options = defaultOptions(['com.example.Nullable'] as Set, ['com.example.NonNull'] as Set)

        when:
        def annotations = module.nullabilityAnnotations(options)

        then:
        0 * _

        expect:
        verifyAll(annotations) {
            nullableFqns == ['org.jspecify.annotations.Nullable', 'com.example.Nullable'] as Set
            nonNullFqns == ['org.jspecify.annotations.NonNull', 'com.example.NonNull'] as Set
            markedFqns == ['org.jspecify.annotations.NullMarked'] as Set
            unmarkedFqns == ['org.jspecify.annotations.NullUnmarked'] as Set
        }
    }

    def 'nullabilityResolver reads with the #nullness default of the options'() {
        TypeMirror type = Mock()
        Element scope = Mock()
        def options = defaultOptions([] as Set, [] as Set, nullness)

        when:
        def resolved = module.nullabilityResolver(jspecifyDefaults(), [], options).resolve(type, scope)

        then:
        1 * type.kind >> TypeKind.DECLARED
        3 * type.annotationMirrors >> []
        1 * scope.annotationMirrors >> []
        1 * scope.annotationMirrors >> []
        1 * scope.enclosingElement >> null
        0 * _

        expect:
        resolved == new TypeUse(type, nullness, [])

        where:
        nullness << [Nullability.NON_NULL, Nullability.NULLABLE]
    }

    def 'discoverStages lists abstract-methods, mappings, ignored declarations, used types, then callable-methods in order'() {
        DiscoverAbstractMethodsStage abstractMethods = Mock()
        DiscoverMappingsStage mappings = Mock()
        RefuseIgnoredDeclarationsStage ignoredDeclarations = Mock()
        DiscoverUsedTypesStage usedTypes = Mock()
        DiscoverCallableMethodsStage callableMethods = Mock()

        when:
        def stages = ProcessorModule.discoverStages(
                abstractMethods, mappings, ignoredDeclarations, usedTypes, callableMethods)

        then:
        0 * _

        expect:
        stages == [abstractMethods, mappings, ignoredDeclarations, usedTypes, callableMethods]
    }

    def 'stages threads the discover stages, validation, search, the full view, the diagnostics, the plan view and generation'() {
        Stage discoverA = Mock()
        Stage discoverB = Mock()
        ValidateNoDuplicateTargetsStage noDuplicateTargets = Mock()
        ValidateSourceParametersStage sourceParameters = Mock()
        ResolveNamesStage resolveNames = Mock()
        ExpandStage expand = Mock()
        ExtractPlanStage extractPlan = Mock()
        DumpFullGraphStage dumpFullGraph = Mock()
        DumpPlanStage dumpPlan = Mock()
        ValidateOptionConsumptionStage optionConsumption = Mock()
        RealisationDiagnosticsStage realisation = Mock()
        ValidateAmbiguityStage ambiguity = Mock()
        ValidateMethodCyclesStage methodCycles = Mock()
        ValidateCheckedExceptionsStage checkedExceptions = Mock()
        ReportRuleWarningsStage ruleWarnings = Mock()
        GenerateStage generate = Mock()

        when:
        def stages = ProcessorModule.stages(
                [discoverA, discoverB], noDuplicateTargets, sourceParameters, resolveNames, expand, extractPlan,
                dumpFullGraph, optionConsumption, realisation, ambiguity, methodCycles, checkedExceptions,
                ruleWarnings, dumpPlan, generate)

        then:
        0 * _

        expect:
        stages == [
                discoverA, discoverB,
                noDuplicateTargets, sourceParameters,
                resolveNames,
                expand, extractPlan,
                dumpFullGraph,
                optionConsumption, realisation, ambiguity, methodCycles, checkedExceptions,
                ruleWarnings,
                dumpPlan,
                generate
        ]
    }

    def 'directiveReaders loads readers via ServiceLoader, sorted by FQN'() {
        SpyStatic(ServiceLoader)
        ServiceLoader<DirectiveReader> loader = Mock()

        when:
        def readers = ProcessorModule.directiveReaders()

        then:
        1 * ServiceLoader.load(DirectiveReader, ProcessorModule.classLoader) >> loader
        1 * loader.spliterator() >> [new SecondReader(), new FirstReader()].spliterator()
        0 * _

        expect:
        readers*.class == [FirstReader, SecondReader]
    }

    def 'expansionStrategies loads strategies via ServiceLoader, ordered by FQN'() {
        SpyStatic(ServiceLoader)
        ServiceLoader<ExpansionStrategy> loader = Mock()

        when:
        def strategies = ProcessorModule.expansionStrategies()

        then:
        1 * ServiceLoader.load(ExpansionStrategy, ProcessorModule.classLoader) >> loader
        1 * loader.spliterator() >> [new Beta(), new Alpha()].spliterator()
        0 * _

        expect:
        strategies*.class == [Alpha, Beta]
    }

    def 'containers loads the containers via ServiceLoader, sorted by FQN'() {
        SpyStatic(ServiceLoader)
        ServiceLoader<Container> loader = Mock()

        when:
        def containers = ProcessorModule.containers()

        then:
        1 * ServiceLoader.load(Container, ProcessorModule.classLoader) >> loader
        1 * loader.spliterator() >> [new SecondContainer(), new FirstContainer()].spliterator()
        0 * _

        expect:
        containers*.class == [FirstContainer, SecondContainer]
    }

    def 'textForms loads the forms via ServiceLoader, sorted by FQN'() {
        SpyStatic(ServiceLoader)
        ServiceLoader<TextForm> loader = Mock()
        TextForm first = new FirstForm()
        TextForm second = new SecondForm()

        when:
        def forms = ProcessorModule.textForms()

        then:
        1 * ServiceLoader.load(TextForm, ProcessorModule.classLoader) >> loader
        1 * loader.spliterator() >> [second, first].spliterator()
        0 * _

        expect:
        forms == [first, second]
    }

    def 'nonNullContents loads the declarations via ServiceLoader'() {
        SpyStatic(ServiceLoader)
        ServiceLoader<NonNullContent> loader = Mock()
        NonNullContent content = Mock()

        when:
        def contents = ProcessorModule.nonNullContents()

        then:
        1 * ServiceLoader.load(NonNullContent, ProcessorModule.classLoader) >> loader
        1 * loader.spliterator() >> [content].spliterator()
        0 * _

        expect:
        contents == [content]
    }

    def 'nullabilityResolver uses the declared types whose content is never null'() {
        DeclaredType box = Mock()
        TypeElement boxElement = Mock()
        TypeMirror content = Mock()
        Element scope = Mock()
        NonNullContent boxes = Mock()
        NonNullContent others = Mock()
        def options = defaultOptions([] as Set, [] as Set, Nullability.NULLABLE)

        when:
        def resolved = module.nullabilityResolver(jspecifyDefaults(), [others, boxes], options).resolve(box, scope)

        then:
        1 * others.typeNames() >> (['examples.Other'] as Set)
        1 * boxes.typeNames() >> (['examples.Box'] as Set)
        1 * box.kind >> TypeKind.DECLARED
        3 * box.annotationMirrors >> []
        1 * box.asElement() >> boxElement
        1 * boxElement.toString() >> 'examples.Box'
        1 * box.typeArguments >> [content]
        1 * content.kind >> TypeKind.DECLARED
        3 * content.annotationMirrors >> []
        2 * scope.annotationMirrors >> []
        1 * scope.enclosingElement >> null
        0 * _

        expect:
        resolved.nullness == Nullability.NULLABLE
        resolved.argument(0).nullness == Nullability.NON_NULL
    }

    def 'helperStyle reads the helper visibility and static options from the environment'() {
        when:
        def style = module.helperStyle(new ProcessorOptionsReader())

        then:
        1 * env.options >> ['percolate.helpers.visibility': 'public', 'percolate.helpers.static': 'false']
        0 * _

        expect:
        style.memberModifiers() as Set == [Modifier.PUBLIC] as Set
    }

    def 'componentModel reads the selected token from the environment options'() {
        when:
        def token = module.componentModel(new ProcessorOptionsReader())

        then:
        1 * env.options >> ['percolate.component.model': 'Spring']
        0 * _

        expect:
        token == 'spring'
    }

    def 'unmappedLevels reads the levels from the environment options'() {
        when:
        def levels = module.unmappedLevels(new ProcessorOptionsReader())

        then:
        1 * env.options >> ['percolate.unmapped.source': 'warn']
        0 * _

        expect:
        levels == new UnmappedLevels(UnmappedLevel.ERROR, UnmappedLevel.WARN)
    }

    def 'componentModels lists default, spring, jakarta, javax and cdi in order'() {
        when:
        def models = ProcessorModule.componentModels()

        then:
        0 * _

        expect:
        models*.class == [DefaultComponentModel, SpringComponentModel, JakartaComponentModel,
                          JavaxComponentModel, CdiComponentModel]
    }

    def 'sourceVersion delegates to the processing environment'() {
        when:
        def version = module.sourceVersion()

        then:
        1 * env.sourceVersion >> SourceVersion.RELEASE_21
        0 * _

        expect:
        version == SourceVersion.RELEASE_21
    }

    // Concrete providers for the ServiceLoader features: real classes, so getClass().getName() orders them for real.
    static class Alpha implements ExpansionStrategy {}

    static class Beta implements ExpansionStrategy {}

    static class FirstReader implements DirectiveReader {
        @Override
        void read(final ExecutableElement method, final DirectiveSink sink) {}
    }

    static class SecondReader implements DirectiveReader {
        @Override
        void read(final ExecutableElement method, final DirectiveSink sink) {}
    }

    static class FirstContainer implements Container {
        @Override
        boolean matches(final TypeMirror type, final ResolveCtx ctx) {
            false
        }

        @Override
        Optional<TypeElement> erasure(final ResolveCtx ctx) {
            Optional.empty()
        }
    }

    static class SecondContainer implements Container {
        @Override
        boolean matches(final TypeMirror type, final ResolveCtx ctx) {
            false
        }

        @Override
        Optional<TypeElement> erasure(final ResolveCtx ctx) {
            Optional.empty()
        }
    }

    def 'the component builds the whole pipeline from the environment'() {
        ProcessingEnvironment environment = Mock()
        Elements elements = Mock()
        Types types = Mock()
        Messager messager = Mock()
        Filer filer = Mock()

        when:
        def step = DaggerProcessorComponent.factory().create(new ProcessorModule(environment)).mapperStep()

        then:
        _ * environment.options >> [:]
        _ * environment.sourceVersion >> SourceVersion.RELEASE_11
        _ * environment.elementUtils >> elements
        _ * environment.typeUtils >> types
        _ * environment.messager >> messager
        _ * environment.filer >> filer
        0 * _

        expect:
        step.annotations() == ['io.github.joke.percolate.Mapper'] as Set
    }

    private static ProcessorOptions defaultOptions(
            customNullableAnnotations = [] as Set,
            customNonNullAnnotations = [] as Set,
            nullnessDefault = Nullability.NON_NULL) {
        ProcessorOptions.builder()
                .debugGraphs(false)
                .nullness(new NullnessOptions(customNullableAnnotations, customNonNullAnnotations, nullnessDefault, false))
                .localsFinal(false)
                .localsVar(false)
                .parametersFinal(false)
                .methodsFinal(false)
                .classesFinal(false)
                .docTags(false)
                .raw([:])
                .build()
    }

    static class FirstForm implements TextForm {
        @Override
        boolean matches(TypeMirror type, ResolveCtx ctx) {
            false
        }

        @Override
        Optional<CodeBlock> literal(String text, TypeMirror type, ResolveCtx ctx) {
            Optional.empty()
        }
    }

    static class SecondForm extends FirstForm {
    }
}
