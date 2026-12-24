package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link SourceQuestions}: a strategy sees exactly one source for each question. */
@Tag('unit')
class SourceQuestionsSpec extends Specification {

    PinnedSources pinnedSources = Mock()
    TargetProducer targetProducer = Mock()
    ResolveCtx resolveCtx = Mock()
    Value value = Mock()
    Value source = Mock()
    Value other = Mock()

    def 'a target without a declared source gets one question'() {
        def specs = [spec()]

        when:
        def answers = questions().answersFor(value)

        then:
        1 * pinnedSources.of(value) >> []
        1 * targetProducer.produce(value, null) >> specs
        0 * _

        expect:
        answers == [new SourcedSpecs(null, specs)]
    }

    def 'each declared source gets its own question'() {
        SourceQuestions questions = Spy(constructorArgs: [pinnedSources, targetProducer, resolveCtx])
        def specs = [spec()]
        def otherSpecs = [spec()]

        when:
        def answers = questions.answersFor(value)

        then:
        1 * pinnedSources.of(value) >> [source, other]
        1 * questions.specsFor(value, source, [source, other]) >> specs
        1 * questions.specsFor(value, other, [source, other]) >> otherSpecs
        1 * questions._
        0 * _

        expect:
        answers == [new SourcedSpecs(source, specs), new SourcedSpecs(other, otherSpecs)]
    }

    def 'specsFor leaves out a spec that belongs to a different source'() {
        SourceQuestions questions = Spy(constructorArgs: [pinnedSources, targetProducer, resolveCtx])
        def own = spec()
        def foreign = spec()

        when:
        def specs = questions.specsFor(value, source, [source, other])

        then:
        1 * targetProducer.produce(value, source) >> [own, foreign]
        1 * questions.belongsToOther(own, source, [source, other]) >> false
        1 * questions.belongsToOther(foreign, source, [source, other]) >> true
        1 * questions._
        0 * _

        expect:
        specs == [own]
    }

    def 'a spec belongs to a different source only if that source feeds a port and its own does not: #expected'() {
        SourceQuestions questions = Spy(constructorArgs: [pinnedSources, targetProducer, resolveCtx])
        def port = new Port('value', TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def answer = questions.belongsToOther(spec(port), source, [source, other])

        then:
        (feedsSource ? 1 : 2) * questions.feeds(source, port) >> feedsSource
        (feedsSource ? 0 : 1) * questions.feeds(other, port) >> feedsOther
        1 * questions._
        0 * _

        expect:
        answer == expected

        where:
        feedsSource | feedsOther | expected
        true        | true       | false
        false       | true       | true
        false       | false      | false
    }

    def 'a port that is not fed by type belongs to no source'() {
        def use = TypeUse.nonNull(Mock(TypeMirror))

        when:
        def answer = questions().belongsToOther(
                spec(Port.subTarget('a', use), Port.byName('k', use, 'k')), source, [source, other])

        then:
        0 * _

        expect:
        !answer
    }

    def 'a source feeds a port if it fits: #fits'() {
        def use = TypeUse.nonNull(Mock(TypeMirror))
        def port = new Port('value', TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def answer = questions().feeds(source, port)

        then:
        1 * source.use >> use
        1 * resolveCtx.fits(use, port.use) >> fits
        0 * _

        expect:
        answer == fits

        where:
        fits << [true, false]
    }

    private SourceQuestions questions() {
        new SourceQuestions(pinnedSources, targetProducer, resolveCtx)
    }

    private OperationSpec spec(final Port... ports) {
        OperationSpec.of('op', Mock(Codegen), 1, ports as List, TypeUse.nonNull(Mock(TypeMirror)))
    }
}
