package io.github.joke.percolate.processor

import io.github.joke.percolate.processor.model.UnmappedLevels
import io.github.joke.percolate.spi.directive.UnmappedLevel
import io.github.joke.percolate.spi.type.TypeUse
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
import io.github.joke.percolate.processor.internal.stages.validate.ReportWarningsStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateAmbiguityStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateCheckedExceptionsStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateMethodCyclesStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateNoDuplicateTargetsStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateOptionConsumptionStage
import io.github.joke.percolate.processor.internal.stages.validate.ValidateSourceParametersStage
import io.github.joke.percolate.spi.accessor.Accessor
import io.github.joke.percolate.spi.construction.Construction
import io.github.joke.percolate.spi.conversion.Conversion
import io.github.joke.percolate.spi.directive.DirectiveReader
import io.github.joke.percolate.spi.conversion.RuleStrategy
import io.github.joke.percolate.spi.Extension
import io.github.joke.percolate.spi.container.Container
import io.github.joke.percolate.spi.conversion.TextForm
import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.type.Nullability
import static io.github.joke.percolate.processor.nullability.NullabilityAnnotations.jspecifyDefaults
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.annotation.processing.Filer
import javax.annotation.processing.Messager
import javax.annotation.processing.ProcessingEnvironment
import javax.lang.model.SourceVersion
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

    def 'Lombok processes later: #processes if its processor is #processor and the compiler is #environment'() {
        when:
        def result = module.lombokProcesses(processor, environment)

        then:
        0 * _

        expect:
        result == processes

        where:
        processor          | environment                                        | processes
        'java.lang.String' | 'com.sun.tools.javac.processing.JavacProcessingEnvironment' | true
        'no.such.Lombok'   | 'com.sun.tools.javac.processing.JavacProcessingEnvironment' | false
        'java.lang.String' | 'org.eclipse.jdt.internal.compiler.apt.dispatch.BaseProcessingEnvImpl' | false
        'no.such.Lombok'   | 'org.eclipse.jdt.internal.compiler.apt.dispatch.BaseProcessingEnvImpl' | false
    }

    def 'the processor of Lombok is not loadable without Lombok'() {
        when:
        def result = module.lombokProcesses()

        then:
        0 * _

        expect:
        !result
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
        ReportWarningsStage ruleWarnings = Mock()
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

    def 'all extensions come from the loaded list'() {
        Extensions extensions = Mock()
        Extension extension = Mock()

        when:
        def all = ProcessorModule.extensions(extensions)

        then:
        1 * extensions.all >> [extension]
        0 * _

        expect:
        all == [extension]
    }

    def 'the list of the role #role.simpleName has the extensions of this role'() {
        Extensions extensions = Mock()
        def found = []

        when:
        def list = provide.call(extensions)

        then:
        1 * extensions.of(role) >> found
        0 * _

        expect:
        list.is(found)

        where:
        role              | provide
        RuleStrategy      | { Extensions e -> ProcessorModule.ruleStrategies(e) }
        Conversion        | { Extensions e -> ProcessorModule.conversions(e) }
        Accessor          | { Extensions e -> ProcessorModule.accessors(e) }
        Construction      | { Extensions e -> ProcessorModule.constructions(e) }
        DirectiveReader   | { Extensions e -> ProcessorModule.directiveReaders(e) }
        Container         | { Extensions e -> ProcessorModule.containers(e) }
        TextForm          | { Extensions e -> ProcessorModule.textForms(e) }
    }

    def 'the content of each presence type and of each sequence without null elements is never null'() {
        Presence presence = Mock()
        Sequence closed = Mock()
        Sequence open = Mock()
        Container plain = Mock()

        when:
        def names = module.nonNullContent([presence, closed, open, plain])

        then:
        1 * presence.typeName() >> 'a.Maybe'
        1 * closed.acceptsNullElements() >> false
        1 * closed.typeName() >> 'a.Flux'
        1 * open.acceptsNullElements() >> true
        0 * _

        expect:
        names == ['a.Maybe', 'a.Flux'] as Set
    }

    def 'nullabilityResolver uses the containers whose content is never null'() {
        DeclaredType box = Mock()
        TypeElement boxElement = Mock()
        TypeMirror content = Mock()
        Element scope = Mock()
        Presence boxes = Mock()
        Presence others = Mock()
        def options = defaultOptions([] as Set, [] as Set, Nullability.NULLABLE)

        when:
        def resolved = module.nullabilityResolver(jspecifyDefaults(), [others, boxes], options).resolve(box, scope)

        then:
        1 * others.typeName() >> 'examples.Other'
        1 * boxes.typeName() >> 'examples.Box'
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
}
