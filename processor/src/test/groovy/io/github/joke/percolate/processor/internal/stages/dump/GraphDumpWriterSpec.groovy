package io.github.joke.percolate.processor.internal.stages.dump

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.ProcessorOptions
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.annotation.processing.Filer
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.tools.FileObject
import java.util.function.Predicate

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.name
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static javax.tools.StandardLocation.SOURCE_OUTPUT

/**
 * The debug files of a mapper.
 */
@Tag('unit')
class GraphDumpWriterSpec extends Specification {

    Filer filer = Mock()
    ProcessorOptions options = Mock()
    DotRenderer renderer = Mock()
    MapperContext context = Mock()
    TypeElement mapper = Mock()
    @Subject
    GraphDumpWriter writer = new GraphDumpWriter(filer, options, renderer)

    def 'each method of a mapper gets one file for the view'() {
        def first = plan(method('map', null), node())
        def second = plan(method('map', null), node(number: 1))
        Predicate selected = { true }

        when:
        def files = writer.render(context, 'full', selected)

        then:
        1 * options.debugGraphs >> true
        1 * context.hasErrors() >> false
        3 * context.plans >> [first, second]
        1 * context.mapperType >> mapper
        1 * mapper.qualifiedName >> name('p.Mapper')
        1 * renderer.render(first, selected) >> 'one'
        1 * renderer.render(second, selected) >> 'two'
        0 * _

        expect:
        files == ['p.Mapper.map-0.full.dot': 'one', 'p.Mapper.map-1.full.dot': 'two']
    }

    def 'nothing is rendered #reason'() {
        when:
        def files = writer.render(context, 'full', { true })

        then:
        1 * options.debugGraphs >> debug
        checks * context.hasErrors() >> true
        0 * _

        expect:
        files == [:]

        where:
        reason                    | debug | checks
        'without the option'      | false | 0
        'for a mapper with errors' | true  | 1
    }

    def 'equal method names are numbered'() {
        expect:
        writer.names([plan(method('a', null), node()), plan(method('b', null), node()), plan(method('a', null), node())])
                == ['a-0', 'b', 'a-1']
    }

    def 'a written file has the text, and a failure is a warning'() {
        FileObject file = Mock()
        def text = new ByteArrayOutputStream()

        when:
        def written = writer.write(mapper, ['x.dot': 'digraph'])
        def failed = writer.write(mapper, ['y.dot': 'digraph'])

        then:
        1 * filer.createResource(SOURCE_OUTPUT, '', 'x.dot', mapper) >> file
        1 * file.openOutputStream() >> text
        1 * filer.createResource(SOURCE_OUTPUT, '', 'y.dot', mapper) >> { throw new IOException('full') }
        0 * _

        expect:
        written == []
        text.toString('UTF-8') == 'digraph'
        failed == [Diagnostic.warning(Subjects.none(), 'Failed to write debug graph y.dot: full')]
    }
}
