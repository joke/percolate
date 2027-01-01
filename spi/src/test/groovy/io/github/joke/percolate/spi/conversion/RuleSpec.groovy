package io.github.joke.percolate.spi.conversion

import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.code.MemberRequest
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.method.MethodCandidate
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import java.util.function.Consumer

import javax.lang.model.type.TypeMirror

/**
 * The factories of {@link Rule}, and what a strategy can state about a rule after it.
 */
@Tag('unit')
class RuleSpec extends Specification {

    Premise first = Premise.from(TypeUse.nonNull(Mock(TypeMirror)))
    Premise second = Premise.named('zone', TypeUse.nonNull(Mock(TypeMirror)), 'zone')
    Codegen operation = Mock()

    def 'a rule has a label, a weight, a code and its premises, and nothing else'() {
        when:
        def rule = Rule.of(Rule.Kind.CONVERT, 'label', 7, operation, first, second)

        then:
        0 * _

        expect:
        verifyAll(rule) {
            kind == Rule.Kind.CONVERT
            label == 'label'
            weight == 7
            codegen.is(operation)
            premises == [first, second]
            !partial
            call.empty
            consumed.empty
            memberRequests.empty
            result.empty
            warnings.empty
        }
    }

    def 'a list of premises gives the same rule, and the list is copied'() {
        def premises = [first]

        when:
        def rule = Rule.of(Rule.Kind.CONVERT, 'label', 1, operation, premises)
        premises << second

        then:
        0 * _

        expect:
        rule.premises == [first]
        rule == Rule.of(Rule.Kind.CONVERT, 'label', 1, operation, first)
        rule.hashCode() == Rule.of(Rule.Kind.CONVERT, 'label', 1, operation, first).hashCode()
        rule.toString().startsWith('Rule(kind=CONVERT, label=label, weight=1')
    }

    def 'two premises with one name are an error that names the rule and the name'() {
        when:
        Rule.of(Rule.Kind.CONVERT, 'label', 1, operation, first, second, second)

        then:
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message == "the rule 'label' has two premises with the name 'zone'"
    }

    def 'a rule can name its call, its result, its options and its members'() {
        MethodCandidate candidate = Mock()
        def type = TypeUse.nullable(Mock(TypeMirror))
        def input = DirectiveInput.scalar('format', 'iso', Subjects.none())
        MemberRequest request = Mock()

        when:
        def rule = Rule.of(Rule.Kind.CONVERT, 'label', 1, operation, first)
                .calling(candidate)
                .returning(type)
                .withConsumed([input] as Set)
                .withMemberRequests([request])
                .withPartial(true)

        then:
        0 * _

        expect:
        verifyAll(rule) {
            call == Optional.of(candidate)
            result == Optional.of(type)
            consumed == [input] as Set
            memberRequests == [request]
            partial
        }
    }

    def 'a rule gives itself to the consumer of rules'() {
        Consumer<Rule> rules = Mock()
        Consumer<Refusal> refusals = Mock()
        Consumer<Decline> declines = Mock()
        Codegen codegen = Mock()
        def rule = Rule.of(Rule.Kind.CONVERT, 'label', 1, codegen)

        when:
        rule.match(rules, refusals, declines)

        then:
        1 * rules.accept(rule)
        0 * _
    }

    def 'each warning of a rule makes its text from the place, in the order of the warnings'() {
        Place place = Mock()

        when:
        def rule = Rule.of(Rule.Kind.CONVERT, 'label', 1, operation, first)
                .warning { Place at -> "first for ${at.description()}".toString() }
                .warning { Place at -> 'second' }
        def texts = rule.warnings*.apply(place)

        then:
        1 * place.description() >> 'the target'
        0 * _

        expect:
        texts == ['first for the target', 'second']
    }
}
