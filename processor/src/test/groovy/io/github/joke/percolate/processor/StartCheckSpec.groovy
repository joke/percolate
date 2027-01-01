package io.github.joke.percolate.processor

import io.github.joke.percolate.processor.internal.stages.ExtensionGuard
import io.github.joke.percolate.spi.CompilerOption
import io.github.joke.percolate.spi.directive.DirectiveReader
import io.github.joke.percolate.spi.Extension
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.container.Sequence
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.Messager
import javax.tools.Diagnostic
import java.util.stream.Stream
import java.util.function.Consumer
import java.util.function.Supplier

/**
 * The check before the first mapper: the extensions, and the values of the options.
 */
@Tag('unit')
class StartCheckSpec extends Specification {

    Extensions extensions = Mock()
    ExtensionGuard guard = Mock()
    Messager messager = Mock()

    StartCheck check = Spy(constructorArgs: [extensions, guard, messager])

    def scale = CompilerOption.oneOf('money.scale', '2', '4')

    def 'each problem is one error, and the options of the extensions are known'() {
        Extension first = Mock()
        Extension second = Mock()
        def failure = new IllegalStateException('broken')

        when:
        def usable = check.check(['money.scale': '3', 'unknown': 'x'])

        then:
        1 * extensions.failures >> ['a.Broken': failure]
        1 * guard.failure('a.Broken', failure) >> 'broken'
        1 * extensions.all >> [first, second]
        2 * check.checked({ it instanceof Extension }, ['money.scale': '3', 'unknown': 'x']) { it instanceof List } >> { args -> [scale].stream() }
        1 * check.own() >> [].stream()
        1 * check.values({ it instanceof Stream }, ['money.scale': '3', 'unknown': 'x']) >> ['wrong', 'wrong'].stream()
        1 * messager.printMessage(Diagnostic.Kind.ERROR, 'broken')
        1 * messager.printMessage(Diagnostic.Kind.ERROR, 'wrong')
        1 * check._
        0 * _

        expect:
        !usable
        check.extensionOptions() == ['money.scale'] as Set
    }

    def 'without a problem percolate can start'() {
        when:
        def usable = check.check([:])

        then:
        1 * extensions.failures >> [:]
        1 * extensions.all >> []
        1 * check.own() >> [].stream()
        1 * check.values({ it instanceof Stream }, [:]) >> [].stream()
        1 * check._
        0 * _

        expect:
        usable
    }

    def 'an extension is asked for its role, its kinds and its options'() {
        Extension extension = Mock()
        def problems = []

        when:
        def options = check.checked(extension, ['a': 'b'], problems).toList()

        then:
        1 * check.role(extension) >> Optional.of('no role')
        1 * check.kinds(extension) >> Optional.of('two kinds')
        1 * check.container(extension, problems) >> { }
        1 * check.options(extension, problems) >> [scale]
        1 * check.accepted(extension, [scale], ['a': 'b'], problems) >> { }
        1 * check._
        0 * _

        expect:
        options == [scale]
        problems == ['no role', 'two kinds']
    }

    def 'an extension without a role is named, with the roles'() {
        def extension = new Extension() {}

        expect:
        check.role(extension) == Optional.of("the extension ${extension.class.name} has no role. Implement one of " +
                'Conversion, RuleStrategy, Accessor, Construction, Sequence, Presence, TextForm, DirectiveReader' as String)
        check.role(Stub(DirectiveReader)) == Optional.empty()
    }

    def 'a container with both kinds is named'() {
        Extension both = Mock(additionalInterfaces: [Sequence, Presence])

        expect:
        check.kinds(both).get().endsWith(' is a Sequence and a Presence. A container has one kind')
        check.kinds(Stub(Sequence)) == Optional.empty()
        check.kinds(Stub(Presence)) == Optional.empty()
    }

    def 'what a container states is read behind the guard'() {
        Sequence sequence = Mock()

        when:
        check.container(sequence, [])

        then:
        1 * guard.attempt({ it instanceof Supplier }) { it instanceof Consumer } >> { Supplier work, Consumer failed -> Optional.of(work.get()) }
        1 * check.statements(sequence) >> 'a.Bag'
        1 * check._
        0 * _
    }

    def 'a failure of what a container states names it'() {
        Sequence sequence = Mock()
        def failure = new IllegalStateException('broken')
        def problems = []

        when:
        check.container(sequence, problems)

        then:
        1 * guard.attempt({ it instanceof Supplier }) { it instanceof Consumer } >> { Supplier work, Consumer failed ->
            failed.accept(failure)
            Optional.empty()
        }
        1 * guard.failure({ it.contains('Sequence') }, failure) >> 'broken'
        1 * check._
        0 * _

        expect:
        problems == ['broken']
    }

    def 'an extension that is no container states nothing'() {
        Extension extension = Mock()

        when:
        check.container(extension, [])

        then:
        1 * check._
        0 * _
    }

    def 'a sequence states its type name and if it takes null elements'() {
        Sequence sequence = Mock()

        when:
        def result = check.statements(sequence)

        then:
        1 * sequence.acceptsNullElements() >> true
        1 * sequence.typeName() >> 'a.Bag'
        1 * check._
        0 * _

        expect:
        result == 'a.Bagtrue'
    }

    def 'the options of an extension are read behind the guard'() {
        Extension extension = Mock()

        when:
        def options = check.options(extension, [])

        then:
        1 * guard.attempt({ it instanceof Supplier }) { it instanceof Consumer } >> { Supplier work, Consumer failed -> Optional.of(work.get()) }
        1 * extension.options() >> [scale].stream()
        1 * check._
        0 * _

        expect:
        options == [scale]
    }

    def 'a failure of the options names the extension'() {
        Extension extension = Mock()
        def failure = new IllegalStateException('broken')
        def problems = []

        when:
        def options = check.options(extension, problems)

        then:
        1 * guard.attempt({ it instanceof Supplier }) { it instanceof Consumer } >> { Supplier work, Consumer failed ->
            failed.accept(failure)
            Optional.empty()
        }
        1 * guard.failure({ it.contains('Extension') }, failure) >> 'broken'
        1 * check._
        0 * _

        expect:
        options.empty
        problems == ['broken']
    }

    def 'the values of the options of an extension are judged behind the guard'() {
        Extension extension = Mock()
        def problems = []

        when:
        check.accepted(extension, [scale], ['money.scale': '3'], problems)

        then:
        1 * guard.attempt({ it instanceof Supplier }) { it instanceof Consumer } >> { Supplier work, Consumer failed -> Optional.of(work.get()) }
        1 * check.values({ it instanceof Stream }, ['money.scale': '3']) >> ['wrong'].stream()
        1 * check._
        0 * _

        expect:
        problems == ['wrong']
    }

    def 'a failure of the test of a value names the extension'() {
        Extension extension = Mock()
        def failure = new IllegalStateException('broken')
        def problems = []

        when:
        check.accepted(extension, [scale], [:], problems)

        then:
        1 * guard.attempt({ it instanceof Supplier }) { it instanceof Consumer } >> { Supplier work, Consumer failed ->
            failed.accept(failure)
            Optional.empty()
        }
        1 * guard.failure({ it.contains('Extension') }, failure) >> 'broken'
        1 * check._
        0 * _

        expect:
        problems == ['broken']
    }

    def 'a value that an option does not take is a problem'() {
        expect:
        check.values([scale, CompilerOption.anyValue('other')].stream(), ['money.scale': '3', 'other': 'x']).toList() ==
                ["the option money.scale has the value '3'. It takes 2 or 4"]
    }

    def 'an option without a value is a problem'() {
        expect:
        check.problem(CompilerOption.flag('percolate.docTags'), null) ==
                'the option percolate.docTags has no value. It takes true or false'
    }

    def 'the processor checks each of its options with a fixed list of values'() {
        expect:
        check.own().map { it.name }.toList() as Set == [
                'percolate.debug.graphs',
                'percolate.locals.final',
                'percolate.locals.var',
                'percolate.parameters.final',
                'percolate.methods.final',
                'percolate.classes.final',
                'percolate.docTags',
                'percolate.helpers.static',
                'percolate.nullness.default',
                'percolate.nullness.unreadable',
                'percolate.helpers.visibility',
                'percolate.unmapped.target',
                'percolate.unmapped.source',
        ] as Set
    }
}
