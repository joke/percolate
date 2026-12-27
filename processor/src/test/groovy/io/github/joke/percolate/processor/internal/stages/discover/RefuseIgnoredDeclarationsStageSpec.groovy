package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.spi.DirectiveReader
import io.github.joke.percolate.spi.DirectiveSink
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link RefuseIgnoredDeclarationsStage}, unit-tested mock-only: the methods with a body come from the mocked indexer
 * and filter, and the readers say what a method declares. The reading of real mappers is covered by the
 * compile-based layer.
 */
@Tag('unit')
class RefuseIgnoredDeclarationsStageSpec extends Specification {

    CallableMethodIndexer indexer = Mock()
    CallableMethodFilter filter = Mock()
    DirectiveReader readerA = Mock()
    DirectiveReader readerB = Mock()
    RefuseIgnoredDeclarationsStage stage =
            Spy(constructorArgs: [indexer, filter, [readerA, readerB]])

    ExecutableElement element = Mock()
    ResolvedMethod method = new ResolvedMethod(element, Mock(TypeMirror), [], [])

    def 'run refuses only the methods that declare a mapping'() {
        TypeElement mapperType = Mock()
        CandidateDescriptor descriptor = Mock()
        def silent = new ResolvedMethod(Mock(ExecutableElement), Mock(TypeMirror), [], [])
        def ctx = new MapperContext(mapperType)

        when:
        stage.run(ctx)

        then:
        1 * indexer.index(mapperType, []) >> [descriptor]
        1 * filter.implemented([descriptor]) >> [silent, method]
        1 * stage.declaresMapping(silent) >> false
        1 * stage.declaresMapping(method) >> true
        1 * stage.refuse(ctx, method) >> { }
        1 * stage._
        0 * _
    }

    def 'declaresMapping asks each reader'() {
        when:
        def actual = stage.declaresMapping(method)

        then:
        1 * readerA.read(element) { it instanceof DirectiveSinkImpl }
        1 * readerB.read(element) { it instanceof DirectiveSinkImpl } >> { m, DirectiveSink sink ->
            if (declares) {
                sink.ignoreTarget(['a'], Subjects.none())
            }
        }
        1 * stage._
        0 * _

        expect:
        actual == declares

        where:
        declares << [true, false]
    }

    def 'refuse reports a permanent error of the method, and not of the mapper'() {
        Name name = Mock()
        TypeElement mapperType = Mock()
        def ctx = new MapperContext(mapperType)

        when:
        stage.refuse(ctx, method)

        then:
        1 * element.simpleName >> name
        1 * name.toString() >> 'helper'
        1 * stage._
        0 * _

        expect:
        ctx.isBroken(element)
        !ctx.mapperError
        ctx.diagnostics.size() == 1
        verifyAll(ctx.diagnostics[0]) {
            permanent
            message == 'helper(): the method has a body, so its mapping annotations have no effect. Remove them, or ' +
                    'declare the method without a body'
            Subjects.resolve(position, mapperType).element.is(element)
        }
    }
}
