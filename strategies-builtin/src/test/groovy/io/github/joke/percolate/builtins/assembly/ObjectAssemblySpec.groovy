package io.github.joke.percolate.builtins.assembly

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.MemberRequest
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.construction.Property
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** An object made with a constructor and then its setters. */
@Tag('unit')
class ObjectAssemblySpec extends Specification {

    TypeElement element = TestMembers.classElement('test', 'Order')
    TypeMirror type = TestMembers.declaredType('test', 'Order')
    TypeMirror string = TestMembers.declaredType('java.lang', 'String')
    TypeUse target = TypeUse.nonNull(type)
    TypeUse text = TypeUse.nonNull(string)

    def 'the parameters are required, and each setter of a different name is optional'() {
        def required = Property.required('id', text)

        expect:
        assembly([required], [Id: [setter('setId')], note: [setter('setNote')]]).properties() ==
                [required, Property.optional('note', text)]
    }

    def 'without a supplied setter the rule is one call of the constructor'() {
        CodeContext inputs = Mock()
        def required = Property.required('id', text)

        when:
        def rule = assembly([required], [:]).rule([required])
        def code = rule.codegen.render(inputs)

        then:
        1 * inputs.value('id') >> CodeBlock.of('x')
        0 * _

        expect:
        rule.kind == Rule.Kind.BUILD
        rule.label == 'new Order(String)'
        rule.weight == Weights.STEP
        rule.premises == [Premise.member('id', text)]
        rule.memberRequests.empty
        code.toString() == 'new test.Order(x)'
    }

    def 'the constructor of a generic class gets its type arguments from the context'() {
        CodeContext inputs = Mock()
        def generic = new ObjectAssembly(
                target, TestMembers.classElement('test', 'Order', [Mock(javax.lang.model.element.TypeParameterElement)]),
                [], [:])

        when:
        def code = generic.construction(['v']).render(inputs)

        then:
        1 * inputs.value('v') >> CodeBlock.of('x')
        0 * _

        expect:
        code.toString() == 'new test.Order<>(x)'
    }

    def 'with a supplied setter the rule calls a helper that constructs, sets and returns'() {
        CodeContext inputs = Mock()
        def assembly = assembly([Property.required('id', text)], [note: [setter('setNote')]])

        when:
        def rule = assembly.rule([Property.optional('note', text), Property.required('id', text)])
        def request = rule.memberRequests.first() as MemberRequest.Method
        def code = rule.codegen.render(inputs)

        then:
        1 * inputs.member { it.startsWith('setter:test.Order:') } >> CodeBlock.of('assembleOrder')
        1 * inputs.value('id') >> CodeBlock.of('x')
        1 * inputs.value('note') >> CodeBlock.of('y')
        0 * _

        expect:
        rule.label == 'new Order().setNote'
        rule.premises*.name == ['id', 'note']
        code.toString() == 'assembleOrder(x, y)'
        request.dedupKey == "setter:test.Order:${assembly.key(rule.premises[0])},${assembly.key(rule.premises[1])}"
        request.nameHint == 'assembleOrder'
        request.parameters*.name == ['id', 'note']
        request.body.toString() == '''\
test.Order result = new test.Order(id);
result.setNote(note);
return result;
'''
    }

    def 'two setters of one name are told apart by the type of the property'() {
        def number = TypeUse.nonNull(TestMembers.declaredType('java.lang', 'Integer'))
        def assembly = assembly([], [age: [setter('setAge'), setter('setYears', number)]])

        expect:
        assembly.setterName(Property.optional('age', number)) == 'setYears'
        assembly.setterName(Property.optional('age', text)) == 'setAge'
        assembly.key(Premise.member('age', text)) != assembly.key(Premise.member('age', number))
        assembly.key(Premise.member('age', text)) == "age ${text}"
    }

    def 'a property without a setter is a defect'() {
        when:
        assembly([], [:]).setterName(Property.optional('x', text))

        then:
        thrown(NoSuchElementException)
        0 * _
    }

    def 'the helper gives each parameter and the result a name that Java accepts and no other one has'() {
        def required = [Property.required('int', text), Property.required('result', text)]
        def assembly = assembly(required, [first: [setter('setFirst')], second: [setter('setSecond')]])

        when:
        def rule = assembly.rule(required + [Property.optional('first', text), Property.optional('second', text)])
        def request = rule.memberRequests.first() as MemberRequest.Method

        then:
        0 * _

        expect:
        rule.weight == Weights.STEP
        request.parameters*.name == ['int_', 'result', 'first', 'second']
        request.parameters*.type == [ClassName.get('java.lang', 'String')] * 4
        request.body.toString() == '''\
test.Order result_ = new test.Order(int_, result);
result_.setFirst(first);
result_.setSecond(second);
return result_;
'''
    }

    private ObjectAssembly assembly(final List<Property> parameters, final Map setters) {
        new ObjectAssembly(target, element, parameters, setters)
    }

    private setter(final String name, final TypeUse accepted = text) {
        TestMembers.method(name, target, [TestMembers.parameter('value', accepted)])
    }
}
