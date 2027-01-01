package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.spi.method.ResolvedMethod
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
    BranchReversal branches = Mock()
    ReverseDerivation derivation = new ReverseDerivation(sources, reader, binds, inputs, fills, ignores, branches)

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
        1 * branches.reverse({ it.first.is(first) }) { it instanceof Derived }
        1 * binds.reverse({ verifyAll(it) { firstSource == 'p'; ownSource == 'dto'; ambient == ['t'] as Set } }, lines) { it instanceof Derived }
        1 * fills.reverse({ it.own.is(own) }, lines) { it instanceof Derived }
        1 * ignores.reverse({ it.first.is(first) }, lines) { it instanceof Derived }
        1 * inputs.refuseRepeated({ it.subject.is(subject) }) { it instanceof Derived }
        0 * _

        expect:
        derived.errors == []
    }

    def 'the directives of the reverse are its own ones and then the derived ones'() {
        def mine = input('k', 'own')
        def added = input('k', 'derived')
        def other = input('z')
        def kept = input('b', 'own')
        def reversedBranch = input('b', 'derived')
        def own = directives(back, [binds: [bind('a', 'dto.a')], inputs: [a: [mine]], fills: [fill('f', 'dto')],
                                    ignoredSources: [ignored('dto.i')], ignored: [ignored('t')], branches: [kept]])
        def derived = new Derived()
        derived.binds << bind('b', 'dto.b')
        derived.inputs << new DerivedInput('a', added)
        derived.inputs << new DerivedInput('b', other)
        derived.fills << fill('g', 'dto')
        derived.ignored << ignored('dto.j')
        derived.branches << reversedBranch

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
            merged.branches == [kept, reversedBranch]
            levels.is(own.levels)
        }
    }
}
