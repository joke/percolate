package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.lib.javapoet.TypeName
import io.github.joke.percolate.processor.HelperStyle
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.UsedType
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.spi.MemberRequest
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Modifier

import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The members that rules request, one for each dedup key.
 */
@Tag('unit')
class MemberPlanSpec extends Specification {

    HelperStyle style = Mock()
    MapperContext context = Mock()
    @Subject
    MemberPlanFactory factory = new MemberPlanFactory(style)

    def field = MemberRequest.field(ClassName.get('p', 'Formatter'), CodeBlock.of('null'), 'f')
    def helper = MemberRequest.method(
            'build', TypeName.INT, [new MemberRequest.Parameter(TypeName.LONG, 'x')], CodeBlock.of('return 1;\n'), 'm')

    static Expr using(final String label, final MemberRequest... requests) {
        def step = new Expr.Step(rule(label).withMemberRequests(requests.toList()), [], Optional.empty())
        new Expr(type('A'), 'a', Optional.of(step))
    }

    def 'each dedup key gets one member with a name of its own'() {
        when:
        def plan = factory.forMapper([using('one', field, helper), using('two', field)], context)

        then:
        1 * context.usedTypes >> []
        0 * _

        expect:
        plan.reference('f').toString() == 'formatter'
        plan.reference('m').toString() == 'build'
    }

    def 'a name that a used type has is not taken again'() {
        UsedType used = Mock()

        when:
        def plan = factory.forMapper([using('one', field)], context)

        then:
        1 * context.usedTypes >> [used]
        1 * used.fieldName >> 'formatter'
        0 * _

        expect:
        plan.reference('f').toString() == 'formatter_'
    }

    def 'two definitions under one key are a permanent error'() {
        def other = MemberRequest.field(ClassName.get('p', 'Other'), CodeBlock.of('null'), 'f')

        when:
        factory.forMapper([using('one', field), using('two', other)], context)

        then:
        1 * context.usedTypes >> []
        1 * context.report {
            verifyAll(it) {
                permanent
                message == "conflicting member definitions for 'f': p.Formatter = null; p.Other = null (requested by one, two)"
            }
        }
        0 * _
    }

    def 'a method is defined by its signature'() {
        expect:
        factory.definitionOf(helper) == 'int build(1 params)'
    }

    def 'the name of a member comes from its hint or from its type'() {
        expect:
        factory.memberBase(helper) == 'build'
        factory.memberBase(field) == 'formatter'
        factory.fieldBase(TypeName.INT) == 'member'
    }

    def 'a plan gives fields and methods with the configured modifiers'() {
        def plan = new MemberPlan([f: 'formatter', m: 'build'], [f: field, m: helper], style)

        when:
        def fields = plan.fields()
        def methods = plan.methods()

        then:
        1 * style.fieldModifiers() >> ([Modifier.PRIVATE] as Modifier[])
        1 * style.memberModifiers() >> ([Modifier.PROTECTED] as Modifier[])
        0 * _

        expect:
        fields*.toString() == ['private p.Formatter formatter = null;\n']
        methods[0].toString().contains('protected int build(long x)')
    }

    def 'an unknown key fails'() {
        def plan = new MemberPlan([:], [:], style)

        when:
        plan.reference('x')

        then:
        thrown(IllegalStateException)
        0 * _
    }
}
