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

import javax.lang.model.element.ElementVisitor
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/** An object made with a constructor and then its setters. */
@Tag('unit')
class ObjectAssemblySpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Stub {
        getSimpleName() >> nameOf('Order')
        accept(_ as ElementVisitor, null) >> ClassName.get('test', 'Order')
    }
    TypeMirror type = declared('test', 'Order')
    TypeMirror string = declared('java.lang', 'String')

    def 'the parameters are required, and each setter of a different name is optional'() {
        VariableElement parameter = Stub { asType() >> string }
        ExecutableElement note = setter('setNote', parameter)
        ExecutableElement id = setter('setId', parameter)
        def required = Property.required('id', TypeUse.nonNull(string))

        when:
        def properties = new ObjectAssembly(type, element, [required], [Id: id, note: note], ctx).properties()

        then:
        1 * ctx.typeUse(string, parameter) >> TypeUse.nonNull(string)
        0 * _

        expect:
        properties == [required, Property.optional('note', TypeUse.nonNull(string))]
    }

    def 'without a supplied setter the rule is one call of the constructor'() {
        IncomingValues inputs = Mock()
        def assembly = new ObjectAssembly(
                type, element, [Property.required('id', TypeUse.nonNull(string))], [:], ctx)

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
        VariableElement parameter = Stub { asType() >> string }
        def assembly = new ObjectAssembly(
                type, element, [Property.required('id', TypeUse.nonNull(string))], [note: setter('setNote', parameter)], ctx)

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
        new ObjectAssembly(type, element, [], [:], ctx).setterOf('x')

        then:
        thrown(NullPointerException)
    }

    private ExecutableElement setter(final String name, final VariableElement parameter) {
        def simpleName = nameOf(name)
        Stub(ExecutableElement) {
            getSimpleName() >> simpleName
            getParameters() >> [parameter]
        }
    }

    private TypeMirror declared(final String pkg, final String name) {
        def typeName = ClassName.get(pkg, name)
        def simpleName = nameOf(name)
        def declaration = Stub(TypeElement) {
            getSimpleName() >> simpleName
        }
        Stub(DeclaredType) {
            asElement() >> declaration
            getKind() >> TypeKind.DECLARED
            toString() >> "${pkg}.${name}"
            accept(_ as TypeVisitor, _) >> typeName
        }
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
