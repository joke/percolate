package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.MemberRequest
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.PackageElement
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/** An object made with a constructor and then its setters. */
@Tag('unit')
class ObjectAssemblySpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = orderElement()
    TypeMirror type = declared('test', 'Order')
    TypeMirror string = declared('java.lang', 'String')

    def 'the parameters are required, and each setter of a different name is optional'() {
        VariableElement parameter = parameter()
        ExecutableElement note = setter('setNote', parameter)
        ExecutableElement id = setter('setId', parameter)
        def required = Property.required('id', TypeUse.nonNull(string))

        when:
        def properties = new ObjectAssembly(TypeUse.nonNull(type), element, [required], [Id: id, note: note], ctx).properties()

        then:
        1 * ctx.typeUse(string, parameter) >> TypeUse.nonNull(string)
        0 * _

        expect:
        properties == [required, Property.optional('note', TypeUse.nonNull(string))]
    }

    def 'without a supplied setter the rule is one call of the constructor'() {
        IncomingValues inputs = Mock()
        def assembly = new ObjectAssembly(
                TypeUse.nonNull(type), element, [Property.required('id', TypeUse.nonNull(string))], [:], ctx)

        when:
        def rule = assembly.rule(['id'])
        def code = rule.codegen.render(inputs)

        then:
        1 * inputs.byName('id') >> CodeBlock.of('x')
        0 * _

        expect:
        rule.kind == Rule.Kind.BUILD
        rule.label == 'new Order(String)'
        rule.weight == Weights.STEP
        rule.premises == [Premise.member('id', TypeUse.nonNull(string))]
        rule.memberRequests.empty
        code.toString() == 'new test.Order(x)'
    }

    def 'with a supplied setter the rule calls a helper that constructs, sets and returns'() {
        IncomingValues inputs = Mock()
        VariableElement parameter = parameter()
        def assembly = new ObjectAssembly(
                TypeUse.nonNull(type), element, [Property.required('id', TypeUse.nonNull(string))], [note: setter('setNote', parameter)], ctx)

        when:
        def rule = assembly.rule(['note', 'id'])
        def request = rule.memberRequests.first() as MemberRequest.Method
        def code = rule.codegen.render(inputs)

        then:
        1 * ctx.typeUse(string, parameter) >> TypeUse.nonNull(string)
        1 * inputs.member('setter:test.Order:id,note') >> CodeBlock.of('assembleOrder')
        1 * inputs.byName('id') >> CodeBlock.of('x')
        1 * inputs.byName('note') >> CodeBlock.of('y')
        0 * _

        expect:
        rule.label == 'new Order().setNote'
        rule.premises*.name == ['id', 'note']
        code.toString() == 'assembleOrder(x, y)'
        request.nameHint == 'assembleOrder'
        request.parameters*.name == ['id', 'note']
        request.body.toString() == '''\
test.Order result = new test.Order(id);
result.setNote(note);
return result;
'''
    }

    def 'a property without a setter is a defect'() {
        when:
        new ObjectAssembly(TypeUse.nonNull(type), element, [], [:], ctx).setterOf('x')

        then:
        thrown(NullPointerException)
        0 * _
    }

    def 'the helper gives each parameter and the result a name that Java accepts and no other one has'() {
        VariableElement parameter = parameter()
        def assembly = new ObjectAssembly(
                TypeUse.nonNull(type),
                element,
                [Property.required('int', TypeUse.nonNull(string)), Property.required('result', TypeUse.nonNull(string))],
                [first: setter('setFirst', parameter), second: setter('setSecond', parameter)],
                ctx)

        when:
        def rule = assembly.rule(['int', 'result', 'first', 'second'])
        def request = rule.memberRequests.first() as MemberRequest.Method

        then:
        2 * ctx.typeUse(string, parameter) >> TypeUse.nonNull(string)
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

    def 'the premise of a setter has the name of the property and the type of the parameter'() {
        VariableElement parameter = parameter()
        def assembly = new ObjectAssembly(TypeUse.nonNull(type), element, [], [note: setter('setNote', parameter)], ctx)

        when:
        def premise = assembly.setterPremise('note')

        then:
        1 * ctx.typeUse(string, parameter) >> TypeUse.nonNull(string)
        0 * _

        expect:
        premise == Premise.member('note', TypeUse.nonNull(string))
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private TypeElement orderElement() {
        def pkg = [accept: { visitor, name -> ClassName.get('test', 'Order') }] as PackageElement
        [getSimpleName: { nameOf('Order') }, getEnclosingElement: { pkg }] as TypeElement
    }

    private VariableElement parameter() {
        [asType: { string }] as VariableElement
    }

    private ExecutableElement setter(final String name, final VariableElement parameter) {
        [getSimpleName: { nameOf(name) }, getParameters: { [parameter] }] as ExecutableElement
    }

    private TypeMirror declared(final String pkg, final String name) {
        def typeName = ClassName.get(pkg, name)
        def declaration = [getSimpleName: { nameOf(name) }, toString: { "${pkg}.${name}".toString() }] as TypeElement
        [asElement: { declaration }, getKind: { TypeKind.DECLARED }, toString: { "${pkg}.${name}".toString() },
         getTypeArguments: { [] }, getEnclosingType: { null }, getAnnotationMirrors: { [] },
         accept: { visitor, parameter -> typeName }] as DeclaredType
    }
}
