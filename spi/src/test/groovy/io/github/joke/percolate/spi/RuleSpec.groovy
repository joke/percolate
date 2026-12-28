package io.github.joke.percolate.spi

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
    OperationCodegen operation = Mock()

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

    def 'statements and mappings are rules with their own kind of code'() {
        BodyCodegen body = Mock()
        ScopeCodegen scope = Mock()

        when:
        def statements = Rule.statements(Rule.Kind.CONVERT, 'switch', 1, body, first)
        def mapping = Rule.mapping(Rule.Kind.EACH, 'map', 2, scope, first, second)

        then:
        0 * _

        expect:
        statements.kind == Rule.Kind.CONVERT
        statements.codegen.is(body)
        statements.premises == [first]
        mapping.kind == Rule.Kind.EACH
        mapping.codegen.is(scope)
        mapping.premises == [first, second]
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
        OperationCodegen codegen = Mock()
        def rule = Rule.of(Rule.Kind.CONVERT, 'label', 1, codegen)

        when:
        rule.match(rules, refusals, declines)

        then:
        1 * rules.accept(rule)
        0 * _
    }

    def 'a rule with branches has the kind of branches and its code'() {
        BranchCodegen codegen = Mock()
        def premises = [Premise.source(TypeUse.nonNull(Mock(TypeMirror)))]

        when:
        def rule = Rule.branching('b', 3, codegen, premises)

        then:
        0 * _

        expect:
        rule.kind == Rule.Kind.BRANCH
        rule.label == 'b'
        rule.weight == 3
        rule.codegen.is(codegen)
        rule.premises == premises
    }

    def 'a rule for entries maps each key and each value of the source'() {
        EntryCodegen codegen = Mock()
        def source = Premise.source(TypeUse.nonNull(Mock(TypeMirror)))
        def key = Premise.each('key', TypeUse.nonNull(Mock(TypeMirror)), TypeUse.nonNull(Mock(TypeMirror)))
        def value = Premise.each('value', TypeUse.nonNull(Mock(TypeMirror)), TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def rule = Rule.entries('entries', 3, codegen, source, key, value)

        then:
        0 * _

        expect:
        verifyAll(rule) {
            kind == Rule.Kind.EACH
            label == 'entries'
            weight == 3
            it.codegen.is(codegen)
            premises == [source, key, value]
        }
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
