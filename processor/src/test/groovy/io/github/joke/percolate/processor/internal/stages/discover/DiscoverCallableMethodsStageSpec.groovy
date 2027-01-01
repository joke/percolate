package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.stages.CompleteTypes
import io.github.joke.percolate.processor.model.UsedType
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.method.CallableMethods
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement

/**
 * {@link DiscoverCallableMethodsStage} glue, unit-tested mock-only: the stage indexes the mapper type's members
 * through the {@link CallableMethodIndexer} and installs the {@link CallableMethodFilter}'s {@code CallableMethods}
 * view on the context. The collaborators are mocked; the {@code CandidateDescriptor} and {@code CallableMethods} are
 * opaque, never-stubbed tokens. The indexer's javac member enumeration and the filter's producing/assignability logic
 * are covered by their own specs and the compile-based feature-e2e layer — no javac substrate here.
 */
@Tag('unit')
class DiscoverCallableMethodsStageSpec extends Specification {

    CallableMethodIndexer indexer = Mock()
    CallableMethodFilter filter = Mock()
    CompleteTypes completeTypes = Mock()
    CalledDeclarations declarations = Mock()
    DiscoverCallableMethodsStage stage = new DiscoverCallableMethodsStage(indexer, filter, completeTypes, declarations)

    def 'run indexes the mapper type and installs the filtered callable methods'() {
        TypeElement mapperType = Mock()
        CandidateDescriptor descriptor = Mock()
        CallableMethods callableMethods = Mock()
        def ctx = new MapperContext(mapperType)

        when:
        stage.run(ctx)

        then:
        1 * completeTypes.hasAllSupertypes(mapperType) >> true
        1 * indexer.index(mapperType, []) >> [descriptor]
        1 * declarations.check(ctx, [descriptor])
        1 * filter.filter(ctx, [descriptor]) >> callableMethods
        1 * filter.unusable([descriptor]) >> []
        1 * filter.names([descriptor]) >> []
        0 * _

        expect:
        ctx.callableMethods.is(callableMethods)
    }

    def 'a mapper or a used type with a supertype that does not exist is reported, so that a later round asks again'() {
        TypeElement mapperType = Mock()
        TypeElement usedType = Mock()
        def used = new UsedType(usedType, 'helper', false, Subjects.none())
        def diagnostic = Diagnostic.error(Subjects.none(), 'incomplete')
        def ctx = new MapperContext(mapperType)
        ctx.usedTypes = [used]

        when:
        stage.run(ctx)

        then:
        1 * completeTypes.hasAllSupertypes(mapperType) >> true
        1 * completeTypes.hasAllSupertypes(usedType) >> false
        1 * completeTypes.incomplete(usedType) >> diagnostic
        1 * indexer.index(mapperType, [used]) >> []
        1 * declarations.check(ctx, [])
        1 * filter.filter(ctx, []) >> Mock(CallableMethods)
        1 * filter.unusable([]) >> []
        1 * filter.names([]) >> []
        0 * _

        expect:
        ctx.diagnostics == [diagnostic]
    }
}
