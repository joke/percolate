package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.lib.javapoet.NameAllocator
import io.github.joke.percolate.lib.javapoet.TypeName
import io.github.joke.percolate.processor.HelperStyle
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.UsedType
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.spi.code.MemberRequest
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Modifier
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.util.Elements

import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The members that rules request, one for each dedup key.
 */
@Tag('unit')
class MemberPlanSpec extends Specification {

    HelperStyle style = Mock()
    MapperContext context = Mock()
    Elements elements = Mock()
    TypeElement mapperType = Mock()
    @Subject
    MemberPlanFactory factory = new MemberPlanFactory(style, elements)

    def field = MemberRequest.field(ClassName.get('p', 'Formatter'), CodeBlock.of('null'), 'f')
    def helper = MemberRequest.method(
            'build', TypeName.INT, [new MemberRequest.Parameter(TypeName.LONG, 'x')], CodeBlock.of('return 1;\n'), 'm')

    static Expr using(final String label, final MemberRequest... requests) {
        def step = new Expr.Step(rule(label).withMemberRequests(requests.toList()), [], [])
        new Expr(type('A'), 'a', Optional.of(step))
    }

    def 'each dedup key gets one member with a name of its own'() {
        when:
        def plan = factory.forMapper([using('one', field, helper), using('two', field)], context)

        then:
        1 * context.usedTypes >> []
        1 * context.mapperType >> mapperType
        1 * elements.getAllMembers(mapperType) >> []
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
        1 * context.mapperType >> mapperType
        1 * elements.getAllMembers(mapperType) >> []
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
        1 * context.mapperType >> mapperType
        1 * elements.getAllMembers(mapperType) >> []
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
        def plan = new MemberPlan([f: 'formatter', m: 'build'], [f: field, m: helper], style, new NameAllocator())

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
        def plan = new MemberPlan([:], [:], style, new NameAllocator())

        when:
        plan.reference('x')

        then:
        thrown(IllegalStateException)
        0 * _
    }

    def 'a name that a method of the mapper has is not taken for a helper'() {
        ExecutableElement own = Mock()
        Name name = Mock()

        when:
        def plan = factory.forMapper([using('one', helper)], context)

        then:
        1 * context.usedTypes >> []
        1 * context.mapperType >> mapperType
        1 * elements.getAllMembers(mapperType) >> [own]
        1 * own.kind >> ElementKind.METHOD
        1 * own.simpleName >> name
        1 * name.toString() >> 'build'
        0 * _

        expect:
        plan.reference('m').toString() == 'build_'
    }

    def 'equal bodies share one helper, and different bodies have names of their own'() {
        def plan = new MemberPlan([:], [:], style, new NameAllocator())
        def parameters = [new MemberRequest.Parameter(TypeName.LONG, 'source')]

        expect:
        plan.bodyHelper('toT', TypeName.INT, parameters, CodeBlock.of('return 1;\n')) == 'toT'
        plan.bodyHelper('toT', TypeName.INT, parameters, CodeBlock.of('return 1;\n')) == 'toT'
        plan.bodyHelper('toT', TypeName.INT, parameters, CodeBlock.of('return 2;\n')) == 'toT_'
    }

    def 'a helper that calls methods of the class has no static modifier'() {
        def plan = new MemberPlan([:], [:], style, new NameAllocator())
        def parameters = [new MemberRequest.Parameter(TypeName.LONG, 'source')]

        when:
        def name = plan.instanceHelper('toT', TypeName.INT, parameters, CodeBlock.of('return 1;\n'))
        def methods = plan.methods()

        then:
        1 * style.instanceModifiers() >> ([Modifier.PRIVATE] as Modifier[])
        0 * _

        expect:
        name == 'toT'
        methods[0].toString().startsWith('private int toT(long source)')
    }
}
