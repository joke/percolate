package io.github.joke.percolate.processor.internal.stages.discover

import javax.lang.model.type.TypeMirror
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.processor.model.MapperShape
import io.github.joke.percolate.processor.model.ReverseDeclaration
import io.github.joke.percolate.processor.model.UnmappedLevels
import io.github.joke.percolate.spi.LevelSink
import io.github.joke.percolate.spi.DirectiveReader
import io.github.joke.percolate.spi.DirectiveSink
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.spi.UnmappedLevel.ERROR
import static io.github.joke.percolate.spi.UnmappedLevel.IGNORE
import static io.github.joke.percolate.spi.UnmappedLevel.WARN
import static io.github.joke.percolate.spi.UnmappedSide.SOURCE
import static io.github.joke.percolate.spi.UnmappedSide.TARGET

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement

/**
 * {@link DiscoverMappingsStage} glue, unit-tested mock-only: the stage runs every registered
 * {@link DirectiveReader} against a fresh {@link DirectiveSinkImpl} per method (design D7 of change
 * {@code decouple-engine-from-strategy-semantics}) and installs the resulting {@code MethodDirectives} on the
 * context. The collaborators are mocked; a reader's own
 * {@code javax.lang.model} reading is covered by the compile-based feature-e2e layer — no javac substrate here.
 */
@Tag('unit')
class DiscoverMappingsStageSpec extends Specification {

    DirectiveReader readerA = Mock()
    DirectiveReader readerB = Mock()
    ReverseMapping reverses = Mock()
    DiscoverMappingsStage stage = new DiscoverMappingsStage([readerA, readerB], UnmappedLevels.DEFAULTS, reverses)

    def 'readMethod runs every reader against the same sink'() {
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, Mock(TypeMirror), [], [])
        TypeElement mapperType = Mock()
        def ctx = new MapperContext(mapperType)

        when:
        def result = stage.readMethod(method, UnmappedLevels.DEFAULTS, ctx)

        then:
        1 * readerA.read(element) { it instanceof DirectiveSinkImpl } >> { m, DirectiveSink sink -> sink.bind(['first'], [], Subjects.none()) }
        1 * readerB.read(element) { it instanceof DirectiveSinkImpl } >> { m, DirectiveSink sink -> sink.bindAll([], ['p'], [], Subjects.none()) }
        0 * _

        expect:
        result.directives.fills == [new Fill([], ['p'], [], Subjects.none())]
        result.directives.method.is(method)
        result.directives.binds == [new Bind(['first'], [], Subjects.none())]
        ctx.diagnostics.empty
    }

    def 'readMethod keeps the reverse declarations apart from the directives'() {
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, Mock(TypeMirror), [], [])
        def ctx = new MapperContext(Mock(TypeElement))

        when:
        def result = stage.readMethod(method, UnmappedLevels.DEFAULTS, ctx)

        then:
        1 * readerA.read(element) { it instanceof DirectiveSinkImpl } >> { m, DirectiveSink sink ->
            sink.reverse(Optional.of('to'), Subjects.none())
        }
        1 * readerB.read(element) { it instanceof DirectiveSinkImpl }
        0 * _

        expect:
        result.reverses == [new ReverseDeclaration(Optional.of('to'), Subjects.none())]
    }

    def 'readMethod reports what a reader rejects, verbatim and permanent'() {
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, Mock(TypeMirror), [], [])
        TypeElement mapperType = Mock()
        def ctx = new MapperContext(mapperType)

        when:
        def result = stage.readMethod(method, UnmappedLevels.DEFAULTS, ctx)

        then:
        1 * readerA.read(element) { it instanceof DirectiveSinkImpl } >> { m, DirectiveSink sink ->
            sink.reject(Subjects.none(), 'malformed on the reader\'s own terms')
        }
        1 * readerB.read(element) { it instanceof DirectiveSinkImpl }
        0 * _

        expect:
        result.directives.binds.empty
        ctx.diagnostics.size() == 1
        with(ctx.diagnostics[0]) {
            permanent
            message == 'malformed on the reader\'s own terms'
        }
    }

    def 'run installs the directives of each abstract method'() {
        TypeElement mapperType = Mock()
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, Mock(TypeMirror), [], [])
        def ctx = new MapperContext(mapperType)
        ctx.shape = new MapperShape(mapperType, [method])

        when:
        stage.run(ctx)

        then:
        1 * readerA.readMapper(mapperType) { it instanceof DirectiveSinkImpl }
        1 * readerB.readMapper(mapperType) { it instanceof DirectiveSinkImpl }
        1 * readerA.read(element) { it instanceof DirectiveSinkImpl } >> { m, DirectiveSink sink -> sink.bind(['first'], [], Subjects.none()) }
        1 * readerB.read(element) { it instanceof DirectiveSinkImpl }
        1 * reverses.apply({ it.directives.method.is(method) }, { it*.directives*.method == [method] }, ctx) >> {
            ReadMethod read, List<ReadMethod> all, MapperContext context -> read.directives
        }
        0 * _

        expect:
        ctx.methodDirectives*.method == [method]
        ctx.methodDirectives*.binds == [[new Bind(['first'], [], Subjects.none())]]
    }

    def 'the levels of a method come from the most exact place: #name'() {
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, Mock(TypeMirror), [], [])
        TypeElement mapperType = Mock()
        def ctx = new MapperContext(mapperType)
        ctx.shape = new MapperShape(mapperType, [method])
        def stage = new DiscoverMappingsStage([readerA], new UnmappedLevels(*option), reverses)

        when:
        stage.run(ctx)

        then:
        1 * readerA.readMapper(mapperType) { it instanceof DirectiveSinkImpl } >> { type, LevelSink sink ->
            atMapper.each { sink.unmapped(it.key, it.value) }
        }
        1 * readerA.read(element) { it instanceof DirectiveSinkImpl } >> { read, DirectiveSink sink ->
            atMethod.each { sink.unmapped(it.key, it.value) }
        }
        1 * reverses.apply({ it.reverses == [] }, { it.size() == 1 }, ctx) >> {
            ReadMethod read, List<ReadMethod> all, MapperContext context -> read.directives
        }
        0 * _

        expect:
        ctx.methodDirectives*.levels == [new UnmappedLevels(*expected)]

        where:
        name | option | atMapper | atMethod | expected
        'no declaration' | [ERROR, IGNORE] | [:] | [:] | [ERROR, IGNORE]
        'the option' | [WARN, ERROR] | [:] | [:] | [WARN, ERROR]
        'the method wins' | [ERROR, IGNORE] | [(SOURCE): ERROR] | [(SOURCE): IGNORE] | [ERROR, IGNORE]
        'the sides are independent' | [ERROR, IGNORE] | [(SOURCE): ERROR] | [(TARGET): WARN] | [WARN, ERROR]
        'the mapper wins over the option' | [ERROR, ERROR] | [(SOURCE): IGNORE] | [:] | [ERROR, IGNORE]
    }

    def 'a level that the reader of the mapper type rejects is an error of the mapper'() {
        TypeElement mapperType = Mock()
        def ctx = new MapperContext(mapperType)

        when:
        def levels = stage.readMapper(ctx)

        then:
        1 * readerA.readMapper(mapperType) { it instanceof DirectiveSinkImpl } >> { type, LevelSink sink ->
            sink.reject(Subjects.none(), 'no level')
        }
        1 * readerB.readMapper(mapperType) { it instanceof DirectiveSinkImpl }
        0 * _

        expect:
        levels == UnmappedLevels.DEFAULTS
        ctx.diagnostics*.message == ['no level']
        ctx.diagnostics*.permanent == [true]
        ctx.hasErrors()
    }

    def 'run is a no-op when discovery produced no shape'() {
        TypeElement mapperType = Mock()
        def ctx = new MapperContext(mapperType)

        when:
        stage.run(ctx)

        then:
        0 * _

        expect:
        ctx.methodDirectives == null
    }
}
