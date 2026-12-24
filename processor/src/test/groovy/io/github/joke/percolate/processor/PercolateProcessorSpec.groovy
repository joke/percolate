package io.github.joke.percolate.processor

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.element.PackageElement
import javax.lang.model.element.ElementKind
import javax.annotation.processing.RoundEnvironment

/**
 * {@link PercolateProcessor} seam, unit-tested directly: the lazy component build in {@code steps()} and the
 * final-round diagnostic flush in {@code postRound(..)} are exercised without an annotation-processing run. The
 * component factory is injected as a closure, and the private {@code component} field is set through reflection so
 * each branch of the lazy-init and the {@code processingOver && component != null} guard is reached at the seam.
 */
@Tag('unit')
class PercolateProcessorSpec extends Specification {

    @Subject
    PercolateProcessor processor = new PercolateProcessor()

    def 'steps builds the component on first call and reuses it thereafter'() {
        ProcessorComponent component = Mock()
        MapperStep step = Mock()
        def built = 0
        def seam = new PercolateProcessor({ built++; component })

        when:
        def first = seam.steps()
        def second = seam.steps()

        then:
        2 * component.mapperStep() >> step
        0 * _

        expect:
        built == 1
        first.toList() == [step]
        second.toList() == [step]
    }

    def 'PercolateProcessor advertises exactly the recognised options'() {
        when:
        def supported = new PercolateProcessor().supportedOptions

        then:
        0 * _

        expect:
        supported == [
                'percolate.debug.graphs',
                'percolate.nullness.annotations.nullable',
                'percolate.nullness.annotations.nonnull',
                'percolate.nullness.default',
                'percolate.nullness.unreadable',
                'percolate.locals.final',
                'percolate.locals.var',
                'percolate.parameters.final',
                'percolate.methods.final',
                'percolate.classes.final',
                'percolate.docTags',
                'percolate.time.zone',
                'percolate.switch.style',
                'percolate.construction.preference',
                'percolate.helpers.visibility',
                'percolate.helpers.static',
                'percolate.component.model'
        ] as Set
    }

    def 'postRound on the final round flushes the deferred diagnostics, then ends the round'() {
        ProcessorComponent component = Mock()
        MapperStep step = Mock()
        RoundEnvironment round = Mock()
        def calls = []
        setField(PercolateProcessor, 'component', component)

        when:
        processor.postRound(round)

        then:
        1 * component.mapperStep() >> step
        1 * round.processingOver() >> true
        1 * step.flushDeferredDiagnostics() >> { calls << 'flush' }
        1 * round.rootElements >> ([] as Set)
        1 * step.endRound([] as Set) >> { calls << 'end' }
        0 * _

        expect:
        calls == ['flush', 'end']
    }

    def 'postRound before the final round passes the root types to the step'() {
        ProcessorComponent component = Mock()
        MapperStep step = Mock()
        RoundEnvironment round = Mock()
        TypeElement type = Mock()
        PackageElement pkg = Mock()
        setField(PercolateProcessor, 'component', component)

        when:
        processor.postRound(round)

        then:
        1 * component.mapperStep() >> step
        1 * round.processingOver() >> false
        1 * round.rootElements >> ([type, pkg] as Set)
        _ * type.kind >> ElementKind.CLASS
        _ * pkg.kind >> ElementKind.PACKAGE
        1 * step.endRound([type] as Set)
        0 * _
    }

    def 'postRound with no built component does nothing'() {
        RoundEnvironment round = Mock()

        when:
        processor.postRound(round)

        then:
        0 * _
    }

    private void setField(final Class<?> owner, final String name, final value) {
        def field = owner.getDeclaredField(name)
        field.accessible = true
        field.set(processor, value)
    }
}
