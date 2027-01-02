package io.github.joke.percolate.processor

import com.google.common.collect.ImmutableSetMultimap
import io.github.joke.percolate.processor.internal.stages.dump.GraphDumpWriter
import io.github.joke.percolate.processor.lombok.LombokRounds
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ModuleElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements

/**
 * {@link MapperStep} seam, unit-tested directly: the single round-aware step runs the {@link Pipeline} per mapper and
 * classifies the outcome (design D14 of change {@code decouple-engine-from-strategy-semantics}) — a mapper stays
 * pending iff it recorded at least one error and every recorded error is transient; otherwise it is consumed and every
 * collected diagnostic is flushed immediately. {@code process} only records names; the pipeline runs at the end of a
 * round. On the final round, {@code flushDeferredDiagnostics} runs each still-pending mapper one last time.
 *
 * <p>Unit-tested mock-only (change {@code type-query-seam}): {@link FakeElements#simpleElement} stands in for the
 * compiled mapper {@code TypeElement}; the pipeline, emitter and elements are mocked so each branch is exercised in
 * isolation, no javac.
 */
@Tag('unit')
class MapperStepSpec extends Specification {

    static final String MAPPER_FQN = 'io.github.joke.percolate.Mapper'
    static final String PERSON_MAPPER_FQN = 'test.PersonMapper'
    static final MapperName PERSON_MAPPER = new MapperName('', PERSON_MAPPER_FQN)

    Pipeline pipeline = Mock()
    DiagnosticEmitter diagnosticEmitter = Mock()
    Elements elements = Mock()
    HiddenAnnotationCheck hiddenAnnotationCheck = Mock()
    GraphDumpWriter graphDumpWriter = Mock()
    SourceTypes sourceTypes = new SourceTypes()
    LombokRounds lombokRounds = new LombokRounds(false)
    @Subject
    MapperStep step = new MapperStep(
            pipeline, diagnosticEmitter, elements, hiddenAnnotationCheck, graphDumpWriter, sourceTypes, lombokRounds)

    def 'annotations exposes only the @Mapper annotation type'() {
        when:
        def annotations = step.annotations()

        then:
        0 * _

        expect:
        annotations == [MAPPER_FQN] as Set
    }

    def 'process only records the name of a mapper, and gives nothing back'() {
        def mapper = mapperType()

        when:
        def deferred = step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * elements.getModuleOf(mapper)
        0 * _

        expect:
        deferred == [] as Set
        step.pending == [PERSON_MAPPER] as Set
    }

    def 'process ignores an element that is not a type element'() {
        def method = FakeElements.method('map', Mock(TypeMirror))

        when:
        def deferred = step.process(ImmutableSetMultimap.of(MAPPER_FQN, method))

        then:
        0 * _

        expect:
        deferred == [] as Set
        step.pending.empty
    }

    def 'a mapper is generated at the end of its first round'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        step.endRound([] as Set)
        step.flushDeferredDiagnostics()

        then:
        1 * elements.getModuleOf(mapper)
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, [])
        1 * hiddenAnnotationCheck.errors([] as Set, [] as Set) >> []
        0 * _

        expect:
        step.pending.empty
    }

    def 'a mapper with #description is consumed and flushed at the end of the round'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        ctx.report(diagnostic)

        when:
        step.processMapper(PERSON_MAPPER, mapper)

        then:
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, ctx.diagnostics)
        0 * _

        expect:
        step.pending.empty

        where:
        description          | diagnostic
        'a permanent error'  | Diagnostic.error(Subjects.none(), 'duplicate target').asPermanent()
        'only a warning'     | Diagnostic.warning(Subjects.none(), 'heads up')
    }

    def 'a mapper with a transient error is tried again one time in each later round'() {
        def mapper = mapperType()
        def unsatisfied = new MapperContext(mapper)
        unsatisfied.report(Diagnostic.error(Subjects.none(), 'no plan'))

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        step.endRound([] as Set)
        step.endRound([] as Set)
        step.endRound([] as Set)

        then:
        1 * elements.getModuleOf(mapper)
        3 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        3 * pipeline.process(mapper) >> unsatisfied
        0 * _

        expect:
        step.pending == [PERSON_MAPPER] as Set
    }

    def 'no mapper runs at the end of a round while Lombok is not done'() {
        def mapper = mapperType()
        LombokRounds waiting = Mock()
        def waitingStep = new MapperStep(
                pipeline, diagnosticEmitter, elements, hiddenAnnotationCheck, graphDumpWriter, sourceTypes, waiting)

        when:
        waitingStep.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        waitingStep.endRound([mapper] as Set)

        then:
        1 * elements.getModuleOf(mapper)
        1 * waiting.isDone([mapper] as Set) >> false
        0 * _

        expect:
        waitingStep.pending == [PERSON_MAPPER] as Set
    }

    def 'flushDeferredDiagnostics runs each pending mapper one last time and flushes what it records then'() {
        def mapper = mapperType()
        def again = new MapperContext(mapper)
        again.report(Diagnostic.error(Subjects.none(), 'no plan'))

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        step.flushDeferredDiagnostics()
        step.flushDeferredDiagnostics()

        then:
        1 * elements.getModuleOf(mapper)
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        1 * pipeline.process(mapper) >> again
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, again.diagnostics)
        0 * _
    }

    def 'flushDeferredDiagnostics skips a pending mapper whose name no longer resolves'() {
        def mapper = mapperType()

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        step.flushDeferredDiagnostics()

        then:
        1 * elements.getModuleOf(mapper)
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> null
        0 * _
    }

    def 'the end of a round checks the classes that a consumed mapper read, and reports them at the mapper'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        ctx.readClass('com.acme.Person')
        def error = Diagnostic.error(Subjects.none(), 'hidden')

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        step.endRound([] as Set)

        then:
        1 * elements.getModuleOf(mapper)
        2 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, [])
        1 * hiddenAnnotationCheck.errors(['com.acme.Person'] as Set, [] as Set) >> [error]
        1 * diagnosticEmitter.flush(mapper, [error])
        0 * _
    }

    def 'each mapper is checked one time'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        step.endRound([] as Set)
        step.endRound([] as Set)

        then:
        1 * elements.getModuleOf(mapper)
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, [])
        1 * hiddenAnnotationCheck.errors([] as Set, [] as Set) >> []
        0 * _
    }

    def 'the root types of this and of previous rounds come from source'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        def earlier = FakeElements.simpleElement('com.acme.Earlier')

        when:
        step.endRound([earlier] as Set)
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        step.endRound([mapper] as Set)

        then:
        1 * elements.getModuleOf(mapper)
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, [])
        1 * hiddenAnnotationCheck.errors([] as Set, ['com.acme.Earlier', PERSON_MAPPER_FQN] as Set) >> []
        0 * _
    }

    def 'a pending mapper is checked only after processing ends'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        ctx.readClass('com.acme.Person')
        ctx.report(Diagnostic.error(Subjects.none(), 'no plan for tgt[]'))

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        step.endRound([] as Set)

        then:
        1 * elements.getModuleOf(mapper)
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        1 * pipeline.process(mapper) >> ctx
        0 * _

        when:
        step.flushDeferredDiagnostics()
        step.endRound([] as Set)

        then:
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper) { it*.message == ['no plan for tgt[]'] }
        1 * hiddenAnnotationCheck.errors(['com.acme.Person'] as Set, [] as Set) >> []
        0 * _
    }

    def 'the debug files of a consumed mapper are written with its diagnostics'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        ctx.keepDebugFiles(['test.PersonMapper.map.full.dot': 'digraph G {}'])
        def warning = Diagnostic.warning(Subjects.none(), 'not written')

        when:
        step.processMapper(PERSON_MAPPER, mapper)

        then:
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, ['test.PersonMapper.map.full.dot': 'digraph G {}']) >> [warning]
        1 * diagnosticEmitter.flush(mapper, [warning])
        0 * _
    }

    def 'the debug files of a pending mapper are written when processing ends'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        ctx.keepDebugFiles(['test.PersonMapper.map.full.dot': 'digraph G {}'])
        ctx.report(Diagnostic.error(Subjects.none(), 'no plan'))

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        step.flushDeferredDiagnostics()

        then:
        1 * elements.getModuleOf(mapper)
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, ['test.PersonMapper.map.full.dot': 'digraph G {}']) >> []
        1 * diagnosticEmitter.flush(mapper) { it*.message == ['no plan'] }
        0 * _
    }

    def 'a pending mapper whose type is #state waits'() {
        def mapper = mapperType()
        MapperStep spied = Spy(constructorArgs: [
                pipeline, diagnosticEmitter, elements, hiddenAnnotationCheck, graphDumpWriter, sourceTypes,
                lombokRounds])
        spied.pending.add(PERSON_MAPPER)

        when:
        spied.runPending()

        then:
        1 * spied.runIfComplete(PERSON_MAPPER) >> { callRealMethod() }
        1 * spied.resolve(PERSON_MAPPER) >> (gone ? null : mapper)
        checks * spied.isComplete(mapper) >> false
        1 * spied._
        0 * _

        expect:
        spied.pending == [PERSON_MAPPER] as Set

        where:
        state        | gone  | checks
        'gone'       | true  | 0
        'incomplete' | false | 1
    }

    def 'a mapper of a named module is named and resolved with its module'() {
        def mapper = mapperType()
        ModuleElement module = Mock()
        def name = new MapperName('acme.mapping', PERSON_MAPPER_FQN)

        when:
        def named = step.nameOf(mapper)
        def resolved = step.resolve(name)

        then:
        1 * elements.getModuleOf(mapper) >> module
        1 * module.qualifiedName >> FakeElements.name('acme.mapping')
        1 * elements.getModuleElement('acme.mapping') >> module
        1 * elements.getTypeElement(module, PERSON_MAPPER_FQN) >> mapper
        0 * _

        expect:
        named == name
        resolved.is(mapper)
    }

    def 'a mapper of the unnamed module has an empty module name'() {
        def mapper = mapperType()
        ModuleElement unnamed = Mock()

        when:
        def named = step.nameOf(mapper)

        then:
        1 * elements.getModuleOf(mapper) >> unnamed
        1 * unnamed.qualifiedName >> FakeElements.name('')
        0 * _

        expect:
        named == PERSON_MAPPER
    }

    private static TypeElement mapperType() {
        FakeElements.simpleElement(PERSON_MAPPER_FQN)
    }
}
