package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.stages.generate.component.ComponentModel
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.annotation.processing.FilerException
import javax.lang.model.element.TypeElement

/**
 * {@link GenerateStage} seam, unit-tested directly with mocked collaborators: a clean, fully-realised mapper is built
 * and assembled; a mapper already carrying an error (scarred or unrealised) is skipped (incomplete graph, nothing to
 * emit); and a codegen failure is recorded as a permanent error rather than propagated.
 */
@Tag('unit')
class GenerateStageSpec extends Specification {

    ComponentModelResolver componentModelResolver = Mock()
    BuildMethodBodies buildMethodBodies = Mock()
    AssembleMapperType assembleMapperType = Mock()
    UsedTypeCreationCheck usedTypeCreationCheck = Mock()
    @Subject
    GenerateStage stage = new GenerateStage(componentModelResolver, buildMethodBodies, assembleMapperType, usedTypeCreationCheck)

    TypeElement mapperType = Mock()
    def ctx = new MapperContext(mapperType)

    def 'a clean, fully-realised mapper is built and then assembled'() {
        def methodBodies = new MethodBodies([], [], [])
        ComponentModel model = Mock()

        when:
        stage.run(ctx)

        then:
        1 * componentModelResolver.resolve(ctx) >> Optional.of(model)
        1 * model.createsUsedTypes() >> false
        1 * buildMethodBodies.build(ctx) >> methodBodies
        1 * assembleMapperType.assemble(ctx, methodBodies, model)
        0 * _

        expect:
        ctx.diagnostics.empty
    }

    def 'a mapper already carrying an error is skipped entirely'() {
        ctx.report(Diagnostic.error(Subjects.none(), 'duplicate target').asPermanent())

        when:
        stage.run(ctx)

        then:
        0 * _
    }

    def 'a mapper whose realisation is unsatisfied is skipped (incomplete graph)'() {
        ctx.report(Diagnostic.error(Subjects.none(), 'no plan for tgt[]'))

        when:
        stage.run(ctx)

        then:
        0 * _
    }

    def 'nothing is built or written when there is no usable component model'() {
        when:
        stage.run(ctx)

        then:
        1 * componentModelResolver.resolve(ctx) >> Optional.empty()
        0 * _
    }

    def 'a model that creates the used types builds only when each can be created'() {
        ComponentModel model = Mock()
        def methodBodies = new MethodBodies([], [], [])

        when:
        stage.run(ctx)

        then:
        1 * componentModelResolver.resolve(ctx) >> Optional.of(model)
        1 * model.createsUsedTypes() >> true
        1 * usedTypeCreationCheck.check(ctx) >> creatable
        builds * buildMethodBodies.build(ctx) >> methodBodies
        builds * assembleMapperType.assemble(ctx, methodBodies, model)
        0 * _

        where:
        creatable | builds
        true      | 1
        false     | 0
    }

    def 'a codegen failure is recorded as a permanent error, not propagated'() {
        ComponentModel model = Mock()

        when:
        stage.run(ctx)

        then:
        1 * componentModelResolver.resolve(ctx) >> Optional.of(model)
        1 * model.createsUsedTypes() >> false
        1 * buildMethodBodies.build(ctx) >> { throw new IllegalStateException('boom') }
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        with(ctx.diagnostics[0]) {
            permanent
            message.contains('code generation failed')
            message.contains('boom')
        }
    }

    def 'a class name that is taken already is an error that says how the name is made'() {
        ComponentModel model = Mock()
        def methodBodies = new MethodBodies([], [], [])

        when:
        stage.run(ctx)

        then:
        1 * componentModelResolver.resolve(ctx) >> Optional.of(model)
        1 * model.createsUsedTypes() >> false
        1 * buildMethodBodies.build(ctx) >> methodBodies
        1 * assembleMapperType.assemble(ctx, methodBodies, model) >> {
            throw new FilerException('Attempt to recreate a file for type m.O_InImpl')
        }
        0 * _

        expect:
        ctx.diagnostics.size() == 1
        with(ctx.diagnostics[0]) {
            permanent
            message.startsWith('cannot create the class of this mapper: Attempt to recreate a file for type m.O_InImpl')
            message.contains('Outer_InnerImpl')
        }
    }
}
