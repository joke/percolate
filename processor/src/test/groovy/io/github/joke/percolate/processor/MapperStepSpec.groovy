package io.github.joke.percolate.processor

import com.google.common.collect.ImmutableSetMultimap
import io.github.joke.percolate.processor.internal.stages.dump.GraphDumpWriter
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements

/**
 * {@link MapperStep} seam, unit-tested directly: the single round-aware step runs the {@link Pipeline} per mapper and
 * classifies the outcome (design D14 of change {@code decouple-engine-from-strategy-semantics}) — a mapper defers
 * iff it recorded at least one error and every recorded error is transient; otherwise it is consumed and every
 * collected diagnostic is flushed immediately. On the final round, {@code flushDeferredDiagnostics} re-resolves each
 * still-deferred location by name and flushes its retained message text only — never the original {@code Element}.
 *
 * <p>Unit-tested mock-only (change {@code type-query-seam}): {@link FakeElements#simpleElement} stands in for the
 * compiled mapper {@code TypeElement}; the pipeline, emitter and elements are mocked so each branch is exercised in
 * isolation, no javac.
 */
@Tag('unit')
class MapperStepSpec extends Specification {

    static final String MAPPER_FQN = 'io.github.joke.percolate.Mapper'
    static final String PERSON_MAPPER_FQN = 'test.PersonMapper'

    Pipeline pipeline = Mock()
    DiagnosticEmitter diagnosticEmitter = Mock()
    Elements elements = Mock()
    HiddenAnnotationCheck hiddenAnnotationCheck = Mock()
    GraphDumpWriter graphDumpWriter = Mock()
    SourceTypes sourceTypes = new SourceTypes()
    @Subject
    MapperStep step =
            new MapperStep(pipeline, diagnosticEmitter, elements, hiddenAnnotationCheck, graphDumpWriter, sourceTypes)

    def 'annotations exposes only the @Mapper annotation type'() {
        when:
        def annotations = step.annotations()

        then:
        0 * _

        expect:
        annotations == [MAPPER_FQN] as Set
    }

    def 'process defers a mapper whose only recorded diagnostic is a transient error'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        ctx.report(Diagnostic.error(Subjects.none(), 'no plan for tgt[]'))

        when:
        def deferred = step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> ctx
        0 * _

        expect:
        deferred == [] as Set
        step.deferred == [PERSON_MAPPER_FQN] as Set
    }

    def 'process consumes and flushes a mapper carrying a permanent error, without deferring it'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        ctx.report(Diagnostic.error(Subjects.none(), 'duplicate target').asPermanent())

        when:
        def deferred = step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, ctx.diagnostics)
        0 * _

        expect:
        deferred == [] as Set
    }

    def 'process consumes a realised mapper with no diagnostics without deferring or flushing it'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)

        when:
        def deferred = step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, [])
        0 * _

        expect:
        deferred == [] as Set
    }

    def 'process flushes a warning-only mapper immediately, without deferring it'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        ctx.report(Diagnostic.warning(Subjects.none(), 'heads up'))

        when:
        def deferred = step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, ctx.diagnostics)
        0 * _

        expect:
        deferred == [] as Set
    }

    def 'process ignores an element that is not a type element'() {
        def method = FakeElements.method('map', Mock(TypeMirror))

        when:
        def deferred = step.process(ImmutableSetMultimap.of(MAPPER_FQN, method))

        then:
        0 * _

        expect:
        deferred == [] as Set
    }

    def 'flushDeferredDiagnostics runs each deferred mapper again and flushes what it records then'() {
        def mapper = mapperType()
        def fqn = mapper.qualifiedName.toString()
        def ctx = new MapperContext(mapper)
        ctx.report(Diagnostic.error(Subjects.none(), 'no plan A'))
        TypeElement relocated = FakeElements.simpleElement('test.Person')
        def again = new MapperContext(relocated)
        again.report(Diagnostic.error(Subjects.none(), 'no plan B'))

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> ctx
        0 * _

        when:
        step.flushDeferredDiagnostics()
        step.flushDeferredDiagnostics()

        then:
        1 * elements.getTypeElement(fqn) >> relocated
        1 * pipeline.process(relocated) >> again
        1 * graphDumpWriter.write(relocated, [:]) >> []
        1 * diagnosticEmitter.flush(relocated, again.diagnostics)
        0 * _
    }

    def 'flushDeferredDiagnostics skips a deferred mapper whose name no longer resolves'() {
        def mapper = mapperType()
        def fqn = mapper.qualifiedName.toString()
        def ctx = new MapperContext(mapper)
        ctx.report(Diagnostic.error(Subjects.none(), 'no plan'))

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> ctx
        0 * _

        when:
        step.flushDeferredDiagnostics()

        then:
        1 * elements.getTypeElement(fqn) >> null
        0 * _
    }

    def 'a mapper that becomes realised in a later round is dropped from the deferred set'() {
        def mapper = mapperType()
        def unsatisfied = new MapperContext(mapper)
        unsatisfied.report(Diagnostic.error(Subjects.none(), 'no plan'))
        def realised = new MapperContext(mapper)

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> unsatisfied
        0 * _

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> realised
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, [])
        0 * _

        when:
        step.flushDeferredDiagnostics()

        then:
        0 * _
    }

    def 'a mapper that becomes scarred in a later round is dropped from the deferred set'() {
        def mapper = mapperType()
        def unsatisfied = new MapperContext(mapper)
        unsatisfied.report(Diagnostic.error(Subjects.none(), 'no plan'))
        def scarred = new MapperContext(mapper)
        scarred.report(Diagnostic.error(Subjects.none(), 'duplicate target').asPermanent())

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> unsatisfied
        0 * _

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> scarred
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, scarred.diagnostics)
        0 * _

        when:
        step.flushDeferredDiagnostics()

        then:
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
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, [])
        1 * hiddenAnnotationCheck.errors(['com.acme.Person'] as Set, [] as Set) >> [error]
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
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
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, [])
        1 * hiddenAnnotationCheck.errors([] as Set, ['com.acme.Earlier', PERSON_MAPPER_FQN] as Set) >> []
        0 * _
    }

    def 'a deferred mapper is checked only after processing ends'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        ctx.readClass('com.acme.Person')
        ctx.report(Diagnostic.error(Subjects.none(), 'no plan for tgt[]'))

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))
        step.endRound([] as Set)

        then:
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
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, ['test.PersonMapper.map.full.dot': 'digraph G {}']) >> [warning]
        1 * diagnosticEmitter.flush(mapper, [warning])
        0 * _
    }

    def 'the debug files of a deferred mapper are written when processing ends'() {
        def mapper = mapperType()
        def ctx = new MapperContext(mapper)
        ctx.keepDebugFiles(['test.PersonMapper.map.full.dot': 'digraph G {}'])
        ctx.report(Diagnostic.error(Subjects.none(), 'no plan'))

        when:
        step.process(ImmutableSetMultimap.of(MAPPER_FQN, mapper))

        then:
        1 * pipeline.process(mapper) >> ctx
        0 * _

        when:
        step.flushDeferredDiagnostics()

        then:
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        1 * pipeline.process(mapper) >> ctx
        1 * graphDumpWriter.write(mapper, ['test.PersonMapper.map.full.dot': 'digraph G {}']) >> []
        1 * diagnosticEmitter.flush(mapper) { it*.message == ['no plan'] }
        0 * _
    }

    def 'a deferred mapper is tried again at the end of a later round, once its type is complete'() {
        def mapper = mapperType()
        def unsatisfied = new MapperContext(mapper)
        unsatisfied.report(Diagnostic.error(Subjects.none(), 'no plan'))
        def realised = new MapperContext(mapper)
        MapperStep spied = Spy(constructorArgs: [
                pipeline, diagnosticEmitter, elements, hiddenAnnotationCheck, graphDumpWriter, sourceTypes])

        when:
        spied.processMapper(mapper)
        spied.retryDeferred()

        then: 'not in the round that deferred it'
        1 * pipeline.process(mapper) >> unsatisfied
        1 * spied.run(mapper) >> { callRealMethod() }
        2 * spied._
        0 * _

        when:
        spied.retryDeferred()

        then:
        1 * elements.getTypeElement(PERSON_MAPPER_FQN) >> mapper
        1 * spied.isComplete(mapper) >> true
        1 * spied.processMapper(mapper) >> { callRealMethod() }
        1 * spied.run(mapper) >> { callRealMethod() }
        1 * pipeline.process(mapper) >> realised
        1 * spied.emit(mapper, realised) >> { callRealMethod() }
        1 * graphDumpWriter.write(mapper, [:]) >> []
        1 * diagnosticEmitter.flush(mapper, [])
        1 * spied._
        0 * _

        expect:
        spied.deferred.empty
    }

    def 'a deferred mapper whose type is incomplete or gone waits'() {
        def mapper = mapperType()
        def unsatisfied = new MapperContext(mapper)
        unsatisfied.report(Diagnostic.error(Subjects.none(), 'no plan'))
        MapperStep spied = Spy(constructorArgs: [
                pipeline, diagnosticEmitter, elements, hiddenAnnotationCheck, graphDumpWriter, sourceTypes])

        when:
        spied.processMapper(mapper)
        spied.retryDeferred()
        spied.retryDeferred()
        spied.retryDeferred()

        then:
        1 * pipeline.process(mapper) >> unsatisfied
        1 * spied.run(mapper) >> { callRealMethod() }
        2 * elements.getTypeElement(PERSON_MAPPER_FQN) >>> [mapper, null]
        1 * spied.isComplete(mapper) >> false
        4 * spied._
        0 * _

        expect:
        spied.deferred == [PERSON_MAPPER_FQN] as Set
    }

    private static TypeElement mapperType() {
        FakeElements.simpleElement(PERSON_MAPPER_FQN)
    }
}
