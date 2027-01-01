package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.spi.directive.Reversal
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subject
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.bind
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.ignored
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.input
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.path

/** The exchange of the target and the source of each line. */
@Tag('unit')
class BindReversalSpec extends Specification {

    TargetPaths paths = new TargetPaths()
    BindReversal binds = new BindReversal(paths, new InputReversal(paths))

    Subject subject = Mock()
    ExecutableElement element = Stub()
    Name name = Stub()
    ResolvedMethod method = new ResolvedMethod(element, null, [], [])
    Derived derived = new Derived()

    static Line line(String target, String source) {
        new Line(path(target), path(source))
    }

    def setup() {
        element.simpleName >> name
        name.toString() >> 'to'
    }

    Reversed reversed(Map first = [:], Map own = [:]) {
        new Reversed(directives(method, first), directives(method, own), 'p', 'dto', [] as Set, subject)
    }

    Bind derivedBind(String target, String source) {
        new Bind(path(target), path(source), subject)
    }

    def 'target and source of a line are exchanged, and a line without the parameter gives none'() {
        when:
        binds.reverse(reversed(), [line('city', 'p.address.city'), line('kind', ''), line('t', 'ambient')], derived)

        then:
        0 * _

        expect:
        derived.binds == [derivedBind('address.city', 'dto.city')]
        derived.errors == []
    }

    def 'an own declaration replaces the lines that it covers: #what'() {
        when:
        binds.reverse(reversed([:], own), [line('city', 'p.address.city')], derived)

        then:
        0 * _

        expect:
        derived.binds == []

        where:
        what               | own
        'equal'            | [binds: [bind('address.city', 'dto.x')]]
        'a container'      | [binds: [bind('address', 'dto.x')]]
        'a part'           | [binds: [bind('address.city.zip', 'dto.x')]]
        'an ignored target' | [ignored: [ignored('address')]]
    }

    def 'an argument of an own declaration covers nothing more than its target'() {
        expect:
        !binds.isOwn(directives(method, [binds: [bind("x.${io.github.joke.percolate.spi.conversion.Goal.ARGUMENT}", 'dto.y')]]), ['y'])
    }

    def 'the options of a line go with it'() {
        def format = input('format')
        def given = format.withReversal(Optional.of(Reversal.replacedBy(format)))

        when:
        binds.reverse(reversed([inputs: [day: [given]]]), [line('day', 'p.born')], derived)

        then:
        0 * _

        expect:
        derived.inputs == [new DerivedInput('born', format.withSubject(subject))]
    }

    def 'the options of the return value that no line has go to the return value'() {
        def entry = input('k')
        def given = entry.withReversal(Optional.of(Reversal.replacedBy(entry)))

        when:
        binds.reverse(reversed([inputs: ['': [given]]]), [], derived)

        then:
        0 * _

        expect:
        derived.inputs == [new DerivedInput('', entry.withSubject(subject))]
    }

    def 'a line with a named method is an error'() {
        when:
        binds.reverse(reversed([named: ['title']]), [line('title', 'p.name')], derived)

        then:
        0 * _

        expect:
        derived.binds == []
        derived.errors == ["the line for 'title' from 'p.name' of 'to()' has using, and a method cannot be reversed. " +
                                   "Add an own @Map for 'name' to this method"]
    }

    def 'lines whose derived targets are equal or contain each other are one error for the outermost one'() {
        def lines = [line('title', 'p.name'), line('label', 'p.name.first'), line('other', 'p.other')]

        when:
        binds.reverse(reversed(), lines, derived)

        then:
        0 * _

        expect:
        derived.binds == [derivedBind('other', 'dto.other')]
        derived.errors == ["the lines for 'title' and 'label' of 'to()' both set 'name' or a part of it in this " +
                                   "direction. Add an own @Map for 'name' to this method"]
    }
}
