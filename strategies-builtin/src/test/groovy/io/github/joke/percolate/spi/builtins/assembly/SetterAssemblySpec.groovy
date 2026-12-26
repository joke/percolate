package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.MemberRequest
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Modifier
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor
import java.util.stream.Stream

/**
 * {@link SetterAssembly} unit-tested mock-only over the {@link ResolveCtx} type-query seam: member reflection is
 * stubbed on a mocked {@code ResolveCtx} over opaque {@link ExecutableElement}/{@link VariableElement} member
 * tokens. No javac, no {@code ResolveCtxBuilder}, no shape fixtures.
 */
@Tag('unit')
class SetterAssemblySpec extends Specification {

    ResolveCtx ctx = Mock()
    SetterAssembly setterAssembly = new SetterAssembly()
    TypeMirror targetType = Mock()
    TypeElement typeElement = Mock()

    def 'emits no operation when the target type is not DECLARED'() {
        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.empty()
        0 * _

        expect:
        specs.empty
    }

    def 'a leaf demand (no declared children) is never assembled, even for a bean that would otherwise assemble'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setName = Mock()
        TypeMirror nameType = Mock()
        VariableElement nameParam = Mock()

        when:
        def leaf = setterAssembly.rules(Goals.forTarget(targetType), ctx).toList()
        def assembled = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then: 'the very same bean assembles when a child is declared, so only the empty declaration stops it'
        2 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        2 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setName) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        1 * ctx.isMethod(ctor) >> false
        1 * ctx.isMethod(setName) >> true
        1 * ctx.isPrivate(setName) >> false
        3 * setName.simpleName >> nameOf('setName')
        3 * setName.parameters >> [nameParam]
        2 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        1 * nameType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Person')
        1 * targetType.toString() >> 'com.example.Person'
        2 * typeElement.simpleName >> nameOf('Person')
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        leaf.empty
        !assembled.empty
    }

    def 'emits one n-ary operation with one sub-target premise per declared child, typed from its setter'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setName = Mock()
        ExecutableElement setAge = Mock()
        VariableElement nameParam = Mock()
        VariableElement ageParam = Mock()
        TypeMirror nameType = Mock()
        TypeMirror ageType = Mock()

        when:
        def declared = ['name', 'age'] as Set
        def specs = setterAssembly.rules(Goals.assembling(targetType, declared, Nullability.NULLABLE), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        3 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setName, setAge) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        2 * ctx.isMethod(ctor) >> false
        2 * ctx.isMethod(setName) >> true
        2 * ctx.isPrivate(setName) >> false
        4 * setName.simpleName >> nameOf('setName')
        3 * setName.parameters >> [nameParam]
        1 * ctx.isMethod(setAge) >> true
        1 * ctx.isPrivate(setAge) >> false
        3 * setAge.simpleName >> nameOf('setAge')
        3 * setAge.parameters >> [ageParam]
        2 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        2 * ageParam.asType() >> ageType
        1 * ctx.typeUse(ageType, ageParam) >> TypeUse.nonNull(ageType)
        1 * nameType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        1 * ageType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'Integer')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Person')
        1 * targetType.toString() >> 'com.example.Person'
        2 * typeElement.simpleName >> nameOf('Person')
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        specs.size() == 1
        with(specs[0]) {
            codegen instanceof OperationCodegen
            premises.size() == 2
            (premises*.name as Set) == declared
            premises.every { it.kind == Premise.Kind.MEMBER }
            premises[0].type.type.is(nameType)
            premises[1].type.type.is(ageType)
            premises.every { it.type.nullness == Nullability.NON_NULL }
            kind == Rule.Kind.BUILD
            label == 'new Person().setName, setAge'
        }
    }

    def 'a declared subset of the setters still assembles, carrying only the declared premises'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setName = Mock()
        VariableElement nameParam = Mock()
        TypeMirror nameType = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        2 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setName) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        1 * ctx.isMethod(ctor) >> false
        1 * ctx.isMethod(setName) >> true
        1 * ctx.isPrivate(setName) >> false
        3 * setName.simpleName >> nameOf('setName')
        3 * setName.parameters >> [nameParam]
        2 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        1 * nameType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Person')
        1 * targetType.toString() >> 'com.example.Person'
        2 * typeElement.simpleName >> nameOf('Person')
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises*.name == ['name']
    }

    def 'a declared child with no matching setter yields no offer'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setName = Mock()
        VariableElement nameParam = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name', 'missing'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        3 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setName) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        2 * ctx.isMethod(ctor) >> false
        2 * ctx.isMethod(setName) >> true
        2 * ctx.isPrivate(setName) >> false
        2 * setName.simpleName >> nameOf('setName')
        1 * setName.parameters >> [nameParam]
        0 * _

        expect:
        specs.empty
    }

    def 'a target with no no-argument constructor yields no offer'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setName = Mock()
        VariableElement param = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        1 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setName) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> [param]
        1 * ctx.isPrivate(ctor) >> false
        1 * ctx.isConstructor(setName) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'a zero-argument method is not a constructor, so it cannot stand in for one'() {
        ExecutableElement getter = Mock()
        ExecutableElement setName = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then: 'the bean declares no constructor at all, only a no-argument getter'
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        1 * ctx.membersOf(typeElement) >> { Stream.of(getter, setName) }
        1 * ctx.isConstructor(getter) >> false
        1 * ctx.isConstructor(setName) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'a target whose only no-argument constructor is private yields no offer'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setName = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then: 'everything else about the bean matches, so only the private constructor stops it'
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        1 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setName) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctx.isPrivate(ctor) >> true
        1 * ctx.isConstructor(setName) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'an abstract class or an interface target yields no offer'() {
        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> kind
        (kind == ElementKind.CLASS ? 1 : 0) * typeElement.modifiers >> modifiers
        0 * _

        expect:
        specs.empty

        where:
        kind                  | modifiers
        ElementKind.CLASS     | [Modifier.ABSTRACT] as Set
        ElementKind.INTERFACE | [] as Set
        ElementKind.ENUM      | [] as Set
    }

    def 'an inherited setter matches, because member reflection reports inherited members'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setName = Mock()
        ExecutableElement setSalary = Mock()
        VariableElement nameParam = Mock()
        VariableElement salaryParam = Mock()
        TypeMirror nameType = Mock()
        TypeMirror salaryType = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name', 'salary'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        3 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setName, setSalary) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        2 * ctx.isMethod(ctor) >> false
        2 * ctx.isMethod(setName) >> true
        2 * ctx.isPrivate(setName) >> false
        4 * setName.simpleName >> nameOf('setName')
        3 * setName.parameters >> [nameParam]
        1 * ctx.isMethod(setSalary) >> true
        1 * ctx.isPrivate(setSalary) >> false
        3 * setSalary.simpleName >> nameOf('setSalary')
        3 * setSalary.parameters >> [salaryParam]
        2 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        2 * salaryParam.asType() >> salaryType
        1 * ctx.typeUse(salaryType, salaryParam) >> TypeUse.nonNull(salaryType)
        1 * nameType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        1 * salaryType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'Long')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Employee')
        1 * targetType.toString() >> 'com.example.Employee'
        2 * typeElement.simpleName >> nameOf('Employee')
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises*.name == ['name', 'salary']
    }

    def 'a this-returning setter matches, because the return type is not part of the match'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setOwner = Mock()
        VariableElement ownerParam = Mock()
        TypeMirror ownerType = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['owner'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        2 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setOwner) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        1 * ctx.isMethod(ctor) >> false
        1 * ctx.isMethod(setOwner) >> true
        1 * ctx.isPrivate(setOwner) >> false
        3 * setOwner.simpleName >> nameOf('setOwner')
        3 * setOwner.parameters >> [ownerParam]
        2 * ownerParam.asType() >> ownerType
        1 * ctx.typeUse(ownerType, ownerParam) >> TypeUse.nonNull(ownerType)
        1 * ownerType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Account')
        1 * targetType.toString() >> 'com.example.Account'
        2 * typeElement.simpleName >> nameOf('Account')
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises*.name == ['owner']
    }

    def 'a mutator named after the child rather than setX is not recognised'() {
        ExecutableElement ctor = Mock()
        ExecutableElement name = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        2 * ctx.membersOf(typeElement) >> { Stream.of(ctor, name) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        1 * ctx.isMethod(ctor) >> false
        1 * ctx.isMethod(name) >> true
        1 * ctx.isPrivate(name) >> false
        1 * name.simpleName >> nameOf('name')
        0 * _

        expect:
        specs.empty
    }

    def 'a private setter is not recognised'() {
        ExecutableElement ctor = Mock()
        ExecutableElement hidden = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        2 * ctx.membersOf(typeElement) >> { Stream.of(ctor, hidden) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        1 * ctx.isMethod(ctor) >> false
        1 * ctx.isMethod(hidden) >> true
        1 * ctx.isPrivate(hidden) >> true
        0 * _

        expect:
        specs.empty
    }

    def 'a same-named method taking no argument is not a setter'() {
        ExecutableElement ctor = Mock()
        ExecutableElement zeroArg = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        2 * ctx.membersOf(typeElement) >> { Stream.of(ctor, zeroArg) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        1 * ctx.isMethod(ctor) >> false
        1 * ctx.isMethod(zeroArg) >> true
        1 * ctx.isPrivate(zeroArg) >> false
        1 * zeroArg.simpleName >> nameOf('setName')
        1 * zeroArg.parameters >> []
        0 * _

        expect:
        specs.empty
    }

    def 'setterName capitalises the child, and degrades to the bare prefix for an empty child'() {
        when:
        def name = setterAssembly.setterName(child)

        then:
        0 * _

        expect:
        name == expected

        where:
        child  | expected
        'name' | 'setName'
        'a'    | 'setA'
        'URL'  | 'setURL'
        ''     | 'set'
    }

    def 'the emitted spec declares exactly one method member request carrying the setter sequence'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setName = Mock()
        VariableElement nameParam = Mock()
        TypeMirror nameType = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        2 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setName) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        1 * ctx.isMethod(ctor) >> false
        1 * ctx.isMethod(setName) >> true
        1 * ctx.isPrivate(setName) >> false
        3 * setName.simpleName >> nameOf('setName')
        3 * setName.parameters >> [nameParam]
        2 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        1 * nameType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Person')
        1 * targetType.toString() >> 'com.example.Person'
        2 * typeElement.simpleName >> nameOf('Person')
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        specs[0].memberRequests.size() == 1
        with(specs[0].memberRequests[0] as MemberRequest.Method) {
            nameHint == 'assemblePerson'
            returnType.toString() == 'com.example.Person'
            dedupKey == 'setter:com.example.Person:name'
            parameters*.name == ['name']
            parameters*.type*.toString() == ['java.lang.String']
            body.toString() == 'com.example.Person result = new com.example.Person();\n' +
                    'result.setName(name);\n' +
                    'return result;\n'
        }
    }

    def 'the member request dedup key carries the assembly form, the target and the ordered children'() {
        when:
        def named = setterAssembly.dedupKey(targetType, ['name', 'age'])
        def reordered = setterAssembly.dedupKey(targetType, ['age', 'name'])
        def single = setterAssembly.dedupKey(targetType, ['name'])

        then:
        3 * targetType.toString() >> 'com.example.Person'
        0 * _

        expect:
        named == 'setter:com.example.Person:name,age'
        reordered == 'setter:com.example.Person:age,name'
        single == 'setter:com.example.Person:name'
    }

    def 'the helper local is renamed when a declared child would collide with it'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setResult = Mock()
        VariableElement resultParam = Mock()
        TypeMirror resultType = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['result'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        2 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setResult) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        1 * ctx.isMethod(ctor) >> false
        1 * ctx.isMethod(setResult) >> true
        1 * ctx.isPrivate(setResult) >> false
        3 * setResult.simpleName >> nameOf('setResult')
        3 * setResult.parameters >> [resultParam]
        2 * resultParam.asType() >> resultType
        1 * ctx.typeUse(resultType, resultParam) >> TypeUse.nonNull(resultType)
        1 * resultType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Person')
        1 * targetType.toString() >> 'com.example.Box'
        2 * typeElement.simpleName >> nameOf('Person')
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect: 'the parameter keeps the child name and the local takes the disambiguated one'
        specs.size() == 1
        with(specs[0].memberRequests[0] as MemberRequest.Method) {
            parameters*.name == ['result']
            body.toString().startsWith('com.example.Person result_ = new com.example.Person();')
            body.toString().contains('result_.setResult(result);')
        }
    }

    def 'the codegen renders one call to the requested member, feeding each premise by name in declared order'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setName = Mock()
        ExecutableElement setAge = Mock()
        VariableElement nameParam = Mock()
        VariableElement ageParam = Mock()
        TypeMirror nameType = Mock()
        TypeMirror ageType = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name', 'age'] as Set), ctx).toList()
        def rendered = specs[0].codegen.render(inputs(
                [name: CodeBlock.of('$N', 'n'), age: CodeBlock.of('$N', 'a')],
                ['setter:com.example.Person:name,age': CodeBlock.of('$N', 'assemblePerson')])).toString()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        3 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setName, setAge) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        2 * ctx.isMethod(ctor) >> false
        2 * ctx.isMethod(setName) >> true
        2 * ctx.isPrivate(setName) >> false
        4 * setName.simpleName >> nameOf('setName')
        3 * setName.parameters >> [nameParam]
        1 * ctx.isMethod(setAge) >> true
        1 * ctx.isPrivate(setAge) >> false
        3 * setAge.simpleName >> nameOf('setAge')
        3 * setAge.parameters >> [ageParam]
        2 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        2 * ageParam.asType() >> ageType
        1 * ctx.typeUse(ageType, ageParam) >> TypeUse.nonNull(ageType)
        1 * nameType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        1 * ageType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'Integer')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Person')
        1 * targetType.toString() >> 'com.example.Person'
        2 * typeElement.simpleName >> nameOf('Person')
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        rendered == 'assemblePerson(n, a)'
    }

    def 'the strategy prices itself from its own rank in the construction preference'() {
        ExecutableElement ctor = Mock()
        ExecutableElement setName = Mock()
        VariableElement nameParam = Mock()
        TypeMirror nameType = Mock()

        when:
        def specs = setterAssembly.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(typeElement)
        1 * typeElement.kind >> ElementKind.CLASS
        1 * typeElement.modifiers >> ([] as Set)
        2 * ctx.membersOf(typeElement) >> { Stream.of(ctor, setName) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctor.parameters >> []
        1 * ctx.isPrivate(ctor) >> false
        1 * ctx.isMethod(ctor) >> false
        1 * ctx.isMethod(setName) >> true
        1 * ctx.isPrivate(setName) >> false
        3 * setName.simpleName >> nameOf('setName')
        3 * setName.parameters >> [nameParam]
        2 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        1 * nameType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.lang', 'String')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Person')
        1 * targetType.toString() >> 'com.example.Person'
        2 * typeElement.simpleName >> nameOf('Person')
        1 * ctx.option('percolate.construction.preference') >> raw
        0 * _

        expect:
        specs.size() == 1
        specs[0].weight == weight

        where:
        raw                           | weight
        Optional.empty()              | Weights.EXPENSIVE + Weights.STEP
        Optional.of('setter')         | Weights.STEP
        Optional.of('builder')        | Weights.EXPENSIVE + Weights.STEP
        Optional.of('builder,setter') | Weights.EXPENSIVE
    }

    private static IncomingValues inputs(final Map<String, CodeBlock> values, final Map<String, CodeBlock> members) {
        [byName: { String slot -> values[slot] }, member: { String key -> members[key] }] as IncomingValues
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
