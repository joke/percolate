package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Element

/**
 * The text and the notes of a failure.
 */
@Tag('unit')
class FailureRendererSpec extends Specification {

    LocationNames locations = Mock()
    Element mapper = Mock()

    @Subject
    FailureRenderer renderer = new FailureRenderer(locations)

    static FailureReport.FailureReportBuilder report() {
        FailureReport.builder()
                .code(FailureCode.NO_CONVERSION)
                .method('map(A)')
                .headline("no conversion for the target 'x'")
                .position(Subjects.none())
    }

    static LocationNames.Location location(final subject, final Element element, final String name, final boolean source) {
        new LocationNames.Location(subject, element, name, source)
    }

    def 'each code is a stable tag'() {
        expect:
        FailureCode.values()*.tag() == [
                '[percolate:no-conversion]', '[percolate:refused]', '[percolate:no-source]',
                '[percolate:using-misfit]', '[percolate:using-null]', '[percolate:ambiguous]',
                '[percolate:ambiguous-using]',
        ]
    }

    def 'the first line names the method only if the headline does not'() {
        expect:
        renderer.firstLine(report().build()) == "[percolate:no-conversion] map(A): no conversion for the target 'x'"
        renderer.firstLine(report().headline('map(A) is wrong').build()) == '[percolate:no-conversion] map(A) is wrong'
    }

    def 'each later line has a label, and each correction stands one time'() {
        def failure = report()
                .step(new FailureReport.Step('the return value', 'B from A', Optional.of('new B(int)'), []))
                .step(new FailureReport.Step('the target \'x\'', 'int', Optional.empty(), []))
                .route(new FailureReport.Route('r', 'why', Optional.of('add it'), []))
                .hidden(2)
                .correction('add it')
                .correction('or this')
                .build()

        when:
        def diagnostic = renderer.render(failure, mapper)

        then:
        0 * _

        expect:
        diagnostic.message.readLines() == [
                "[percolate:no-conversion] map(A): no conversion for the target 'x'",
                '| chain: the return value: B from A, built by new B(int)',
                "| chain: the target 'x': int",
                '| route: r: why',
                '| route: 2 other routes stopped',
                '| fix: add it',
                '| fix: or this',
        ]
        diagnostic.related == []
    }

    def 'one other route is counted in the singular, and none is not said'() {
        expect:
        renderer.hidden(report().hidden(1).build()) == Optional.of('| route: 1 other route stopped')
        renderer.hidden(report().build()).empty
    }

    def 'the correction of a refusal replaces the proposals of its routes: #code, #own'() {
        def builder = report().code(code).route(new FailureReport.Route('r', 'why', Optional.of('proposed'), []))
        own.each { builder.correction(it) }

        expect:
        renderer.corrections(builder.build()).toList() == expected

        where:
        code                      | own     | expected
        FailureCode.REFUSED       | ['own'] | ['own']
        FailureCode.REFUSED       | []      | ['proposed']
        FailureCode.NO_CONVERSION | ['own'] | ['proposed', 'own']
    }

    def 'the text names each location one time, and a note stands at each element in a source, nearest first'() {
        io.github.joke.percolate.spi.Subject method = Mock()
        io.github.joke.percolate.spi.Subject far = Mock()
        io.github.joke.percolate.spi.Subject near = Mock()
        io.github.joke.percolate.spi.Subject library = Mock()
        Element farElement = Mock()
        Element nearElement = Mock()
        Element libraryElement = Mock()
        def failure = report()
                .declaration(method)
                .step(new FailureReport.Step('p', 't', Optional.empty(), [far, near]))
                .route(new FailureReport.Route('r', 'why', Optional.empty(), [library, near]))
                .build()

        when:
        def diagnostic = renderer.render(failure, mapper)

        then:
        _ * locations.locate(method, mapper) >> Optional.empty()
        _ * locations.locate(far, mapper) >> Optional.of(location(far, farElement, 'a.Far', true))
        _ * locations.locate(near, mapper) >> Optional.of(location(near, nearElement, 'a.Near', true))
        _ * locations.locate(library, mapper) >> Optional.of(location(library, libraryElement, 'b.Jar', false))
        0 * _

        expect:
        diagnostic.message.readLines().findAll { it.startsWith('| at: ') } == ['| at: a.Far', '| at: a.Near', '| at: b.Jar']
        diagnostic.related*.subject == [near, far]
        diagnostic.related*.text == ['[percolate:no-conversion] a.Near', '[percolate:no-conversion] a.Far']
    }

    def 'at most eight notes are emitted'() {
        def subjects = (1..10).collect { Mock(io.github.joke.percolate.spi.Subject) }
        def elements = (1..10).collect { Mock(Element) }
        def failure = report().step(new FailureReport.Step('p', 't', Optional.empty(), subjects)).build()

        when:
        def notes = renderer.notes(failure, mapper)

        then:
        10 * locations.locate({ it in subjects }, mapper) >> { found, ignored ->
            def index = subjects.indexOf(found)
            Optional.of(location(found, elements[index], "e${index}".toString(), true))
        }
        0 * _

        expect:
        notes.size() == 8
        notes.first().subject.is(subjects[9])
    }
}
