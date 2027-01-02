package io.github.joke.percolate.architecture

import com.netflix.nebula.archrules.core.Runner
import io.github.joke.percolate.outside.OutsiderTouchesEngineInternals
import io.github.joke.percolate.processor.declaration.DeclarationReadsRawAnnotation
import io.github.joke.percolate.processor.lombok.LombokReadsRawAnnotation
import io.github.joke.percolate.processor.violators.EngineReadsRawAnnotation
import io.github.joke.percolate.processor.violators.ProcessorReadsMappingAnnotation
import io.github.joke.percolate.spi.accessor.Accessor
import io.github.joke.percolate.spi.construction.Construction
import io.github.joke.percolate.spi.container.Container
import io.github.joke.percolate.spi.conversion.Conversion
import io.github.joke.percolate.spi.directive.DirectiveReader
import io.github.joke.percolate.spi.Extension
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.conversion.RuleStrategy
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.conversion.TextForm
import io.github.joke.percolate.builtins.violators.ConversionTouchesGraph
import io.github.joke.percolate.builtins.violators.ConstructionTouchesGraph
import io.github.joke.percolate.builtins.violators.AccessorTouchesGraph
import io.github.joke.percolate.builtins.violators.SequenceTouchesGraph
import io.github.joke.percolate.builtins.violators.PresenceTouchesGraph
import io.github.joke.percolate.builtins.violators.TextFormTouchesGraph
import io.github.joke.percolate.builtins.violators.DirectiveReaderTouchesGraph
import io.github.joke.percolate.builtins.violators.RuleStrategyTouchesGraph
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class EngineEncapsulationRulesSpec extends Specification {

    def 'a processor class depending on a mapping annotation is reported'() {
        expect:
        Runner.check(EngineEncapsulationRules.PROCESSOR_READS_NO_MAPPING_ANNOTATION, ProcessorReadsMappingAnnotation)
                .hasViolation()
    }

    /**
     * Also covers design's classpath-resolution finding: the rule tests
     * {@code isAssignableTo("javax.lang.model.element.Element")} on the call target's owner, which only
     * resolves because ArchUnit reads the non-imported javax hierarchy off the classpath. If that resolution
     * were unavailable this fixture would stop being reported.
     */
    def 'an engine class reading a raw annotation off an Element is reported'() {
        expect:
        Runner.check(EngineEncapsulationRules.ENGINE_READS_NO_RAW_ANNOTATION, EngineReadsRawAnnotation).hasViolation()
    }

    def 'the declaration reader may read a raw annotation'() {
        expect:
        !Runner.check(EngineEncapsulationRules.ENGINE_READS_NO_RAW_ANNOTATION, DeclarationReadsRawAnnotation)
                .hasViolation()
    }

    def 'the detection of Lombok may read a raw annotation'() {
        expect:
        !Runner.check(EngineEncapsulationRules.ENGINE_READS_NO_RAW_ANNOTATION, LombokReadsRawAnnotation)
                .hasViolation()
    }

    def 'an extension of the role #role.simpleName touching the engine graph is reported'() {
        expect:
        Runner.check(EngineEncapsulationRules.EXTENSION_MAY_NOT_TOUCH_THE_GRAPH, violator, Extension, Container, role)
                .hasViolation()

        where:
        role            | violator
        Conversion      | ConversionTouchesGraph
        Construction    | ConstructionTouchesGraph
        Accessor        | AccessorTouchesGraph
        Sequence        | SequenceTouchesGraph
        Presence        | PresenceTouchesGraph
        TextForm        | TextFormTouchesGraph
        DirectiveReader | DirectiveReaderTouchesGraph
        RuleStrategy    | RuleStrategyTouchesGraph
    }

    def 'a class outside the engine reaching a processor internal is reported'() {
        expect:
        Runner.check(EngineEncapsulationRules.ENGINE_INTERNALS_ARE_ENCAPSULATED, OutsiderTouchesEngineInternals)
                .hasViolation()
    }
}
