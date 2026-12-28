package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.processor.model.IgnoredPath
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Subject
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.bind
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.fill
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.ignored
import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.input

/** The derivation as a whole, and the directives of a reverse with what it derives. */
@Tag('unit')
class ReverseDerivationSpec extends Specification {

    MethodSources sources = Mock()
    LineReader reader = Mock()
    BindReversal binds = Mock()
    InputReversal inputs = Mock()
    FillReversal fills = Mock()
    IgnoreReversal ignores = Mock()
    ReverseDerivation derivation = new ReverseDerivation(sources, reader, binds, inputs, fills, ignores)

    Subject subject = Mock()
    ExecutableElement element = Stub()
    Name name = Stub()
    def setup() {
        element.simpleName >> name
        name.toString() >> 'to'
    }

    ResolvedMethod to = new ResolvedMethod(element, null, [], [])
    ResolvedMethod back = new ResolvedMethod(null, null, [], [])
    List<Line> lines = [new Line(['a'], ['p', 'a'])]

    def 'each part derives its declarations from the same two methods'() {
        def first = directives(to)
        def own = directives(back)

        when:
        def derived = derivation.derive(first, own, subject)

        then:
        1 * sources.names(first) >> ['p']
        1 * sources.names(own) >> ['dto']
        1 * sources.ambient(first) >> (['t'] as Set)
        1 * reader.lines(first) >> lines
        1 * binds.reverse({ verifyAll(it) { firstSource == 'p'; ownSource == 'dto'; ambient == ['t'] as Set } }, lines,
                { it instanceof Derived })
        1 * fills.reverse({ it.own.is(own) }, lines, { it instanceof Derived })
        1 * ignores.reverse({ it.first.is(first) }, lines, { it instanceof Derived })
        1 * inputs.refuseRepeated({ it.subject.is(subject) }, { it instanceof Derived })
        0 * _

        expect:
        derived.errors == []
    }

    def 'branches cannot be reversed'() {
        def first = directives(to, [branches: [input('b')]])
        def own = directives(back)

        when:
        def derived = derivation.derive(first, own, subject)

        then:
        1 * sources.names(first) >> ['p']
        1 * sources.names(own) >> ['dto']
        1 * sources.ambient(first) >> ([] as Set)
        1 * reader.lines(first) >> []
        1 * binds.reverse({ it.own.is(own) }, [], { it instanceof Derived })
        1 * fills.reverse({ it.own.is(own) }, [], { it instanceof Derived })
        1 * ignores.reverse({ it.own.is(own) }, [], { it instanceof Derived })
        1 * inputs.refuseRepeated({ it.own.is(own) }, { it instanceof Derived })
        0 * _

        expect:
        derived.errors == ["'to()' has a @MapSubtype, which cannot be reversed"]
    }

    def 'the directives of the reverse are its own ones and then the derived ones'() {
        def mine = input('k', 'own')
        def added = input('k', 'derived')
        def other = input('z')
        def own = directives(back, [binds: [bind('a', 'dto.a')], inputs: [a: [mine]], fills: [fill('f', 'dto')],
                                    ignoredSources: [ignored('dto.i')], ignored: [ignored('t')]])
        def derived = new Derived()
        derived.binds << bind('b', 'dto.b')
        derived.inputs.a = [added]
        derived.inputs.b = [other]
        derived.fills << fill('g', 'dto')
        derived.ignored << ignored('dto.j')

        when:
        def merged = derivation.merged(own, derived)

        then:
        0 * _

        expect:
        verifyAll(merged) {
            method.is(back)
            binds == [bind('a', 'dto.a'), bind('b', 'dto.b')]
            inputsByTarget == [a: [mine, added], b: [other]]
            fills == [fill('f', 'dto'), fill('g', 'dto')]
            ignoredSources == [ignored('dto.i'), ignored('dto.j')]
            ignoredTargets == [ignored('t')]
            levels.is(own.levels)
        }
    }
}
