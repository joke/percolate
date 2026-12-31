package io.github.joke.percolate.spi.builtins.subtype

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Body
import io.github.joke.percolate.spi.Answer
import io.github.joke.percolate.spi.CodeContext
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Container
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import javax.lang.model.type.TypeVisitor
import io.github.joke.percolate.lib.javapoet.ClassName
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.Modifier
import javax.lang.model.element.TypeElement
import javax.lang.model.element.TypeParameterElement
import javax.lang.model.type.TypeMirror

/**
 * The checks, the order and the coverage of the branches, over the {@link ResolveCtx} seam only.
 */
@Tag('unit')
class SubtypeDispatchSpec extends Specification {

    ResolveCtx ctx = Mock()
    Goal goal = Mock()
    Subject subject = Mock()
    SubtypeDispatch dispatch = new SubtypeDispatch()

    TypeMirror petType = Stub()
    TypeMirror dogType = Stub()
    TypeMirror catType = Stub()
    TypeMirror dtoType = Stub()
    TypeUse pet = TypeUse.nonNull(petType)
    TypeUse dto = TypeUse.nonNull(dtoType)

    DirectiveInput branch(final String source = 'p.Dog', final String target = 'p.Dto', final String key = '@MapSubtype') {
        DirectiveInput.structured(key, [source: source, target: target], subject)
    }

    TypeElement element(final TypeMirror type) {
        TypeElement element = Stub()
        element.asType() >> type
        element
    }

    String reasonOf(final Answer answer) {
        (answer as Refusal).reason.apply(null).get()
    }

    def 'a goal without a branch of this annotation gets no answer'() {
        when:
        def answers = dispatch.rules(goal, ctx).toList()

        then:
        1 * goal.branches() >> [branch('a', 'b', 'other')]
        0 * _

        expect:
        answers.empty
    }

    def 'a goal without a source gets no answer'() {
        when:
        def answers = dispatch.rules(goal, ctx).toList()

        then:
        1 * goal.branches() >> [branch()]
        1 * goal.source() >> Optional.empty()
        0 * _

        expect:
        answers.empty
    }

    def 'a source that can be absent gets no answer'() {
        when:
        def answers = dispatch.rules(goal, ctx).toList()

        then:
        1 * goal.branches() >> [branch()]
        1 * goal.source() >> Optional.of(TypeUse.nullable(petType))
        0 * _

        expect:
        answers.empty
    }

    def 'a source that is present gets the answers for its branches'() {
        def declared = branch()
        SubtypeDispatch spy = Spy()
        Refusal answer = Refusal.of(subject, 'x')

        when:
        def answers = spy.rules(goal, ctx).toList()

        then:
        1 * goal.branches() >> [declared]
        1 * goal.source() >> Optional.of(pet)
        1 * ctx.containerOf(pet) >> Optional.empty()
        1 * goal.target() >> dto
        1 * spy.answers(pet, dto, [declared], ctx) >> java.util.stream.Stream.of(answer)
        1 * spy._
        0 * _

        expect:
        answers == [answer]
    }

    def 'the strategy declares the switch style'() {
        expect:
        dispatch.options()*.name == ['percolate.switch.style']
    }

    def 'a container source is refused at the first branch'() {
        ContainerView view = new ContainerView(Stub(Container), pet)

        when:
        def answers = dispatch.answers(pet, dto, [branch()], ctx).toList()

        then:
        1 * ctx.containerOf(pet) >> Optional.of(view)
        0 * _

        expect:
        answers.size() == 1
        answers[0].subject.is(subject)
        reasonOf(answers[0]).contains("and ${pet.text()} is a container")
        reasonOf(answers[0]).contains('is a container')
        (answers[0] as Refusal).correction.apply(null) == Optional.of('Declare the branches on a method for one element, and percolate uses it for each element')
    }

    def 'wrong branches are refused, and no rule is made'() {
        SubtypeDispatch spy = Spy()

        when:
        def answers = spy.answers(pet, dto, [branch()], ctx).toList()

        then:
        1 * ctx.containerOf(pet) >> Optional.empty()
        1 * spy.check(branch(), pet, dto, [] as Set, ctx, [], []) >> {
            List<Object> arguments -> arguments[6] << Refusal.of(subject, 'wrong')
        }
        1 * spy._
        0 * _

        expect:
        answers == [Refusal.of(subject, 'wrong')] || answers.collect { reasonOf(it) } == ['wrong']
    }

    def 'right branches give the rule, in their order'() {
        SubtypeDispatch spy = Spy()
        def declared = new SubtypeDispatch.Declared(branch(), dogType, dto)
        def rule = Rule.of(Rule.Kind.CONVERT, 'r', 1, Stub(Codegen))

        when:
        def answers = spy.answers(pet, dto, [branch()], ctx).toList()

        then:
        1 * ctx.containerOf(pet) >> Optional.empty()
        1 * spy.check(branch(), pet, dto, [] as Set, ctx, [], []) >> {
            List<Object> arguments -> arguments[5] << declared
        }
        1 * spy.ordered([declared], ctx) >> [declared]
        1 * spy.rule(pet, dto, [declared], ctx) >> rule
        1 * spy._
        0 * _

        expect:
        answers == [rule]
    }

    def 'a branch with classes that do not fit is refused and not found'() {
        SubtypeDispatch spy = Spy()
        def declared = branch()
        def dog = element(dogType)
        def narrowed = element(dtoType)
        def refusals = []

        when:
        spy.check(declared, pet, dto, [] as Set, ctx, [], refusals)

        then:
        1 * ctx.typeElementNamed('p.Dog') >> dog
        1 * ctx.typeElementNamed('p.Dto') >> narrowed
        1 * spy.unusable('p.Dog', dog, ctx) >> Optional.empty()
        1 * spy.unusable('p.Dto', narrowed, ctx) >> Optional.empty()
        1 * spy.accept(declared, dogType, dtoType, pet, dto, ctx, [], []) >> { callRealMethod() }
        1 * spy.wrong(dogType, dtoType, pet, dto, ctx) >> ['unfit']
        1 * spy.declared(dtoType, dto, ctx) >> dto
        1 * spy.declare(['unfit'], new SubtypeDispatch.Declared(declared, dogType, dto), []) >> { callRealMethod() }
        1 * spy._
        0 * _

        expect:
        refusals.collect { reasonOf(it) } == ['unfit']
    }

    def 'a branch that is right is found with its types'() {
        SubtypeDispatch spy = Spy()
        def declared = branch()
        def dog = element(dogType)
        def narrowed = element(dtoType)
        def found = []
        def refusals = []

        when:
        spy.check(declared, pet, dto, [] as Set, ctx, found, refusals)

        then:
        1 * ctx.typeElementNamed('p.Dog') >> dog
        1 * ctx.typeElementNamed('p.Dto') >> narrowed
        1 * spy.unusable('p.Dog', dog, ctx) >> Optional.empty()
        1 * spy.unusable('p.Dto', narrowed, ctx) >> Optional.empty()
        1 * spy.accept(declared, dogType, dtoType, pet, dto, ctx, [], found) >> { callRealMethod() }
        1 * spy.wrong(dogType, dtoType, pet, dto, ctx) >> []
        1 * spy.declared(dtoType, dto, ctx) >> dto
        1 * spy.declare([], new SubtypeDispatch.Declared(declared, dogType, dto), found) >> { callRealMethod() }
        1 * spy._
        0 * _

        expect:
        found == [new SubtypeDispatch.Declared(declared, dogType, dto)]
        refusals.empty
    }

    def 'an unusable class and a second declaration of a source are refused'() {
        SubtypeDispatch spy = Spy()
        def refusals = []

        when:
        spy.check(branch(), pet, dto, ['p.Dog'] as Set, ctx, [], refusals)

        then:
        1 * ctx.typeElementNamed('p.Dog') >> null
        1 * ctx.typeElementNamed('p.Dto') >> null
        1 * spy.unusable('p.Dog', null, ctx) >> Optional.of('no class')
        1 * spy.unusable('p.Dto', null, ctx) >> Optional.empty()
        1 * spy._
        0 * _

        expect:
        refusals.collect { reasonOf(it) } ==
                ['no class', '@MapSubtype declares the source p.Dog two times. Remove one of them']
        refusals.every { it.subject.is(subject) }
    }

    def 'a class that exists and is unusable is not checked against the types of the method'() {
        SubtypeDispatch spy = Spy()
        def dog = element(dogType)
        def refusals = []

        when:
        spy.check(branch(), pet, dto, [] as Set, ctx, [], refusals)

        then:
        1 * ctx.typeElementNamed('p.Dog') >> dog
        1 * ctx.typeElementNamed('p.Dto') >> dog
        1 * spy.unusable('p.Dog', dog, ctx) >> Optional.of('generic')
        1 * spy.unusable('p.Dto', dog, ctx) >> Optional.empty()
        1 * spy._
        0 * _

        expect:
        refusals.collect { reasonOf(it) } == ['generic']
    }

    def 'a branch with a problem is not found'() {
        def found = []
        def declared = new SubtypeDispatch.Declared(branch(), dogType, dto)

        when:
        dispatch.declare(['problem'], declared, found)

        then:
        0 * _

        expect:
        found.empty
    }

    def 'the problems of both classes are collected'() {
        SubtypeDispatch spy = Spy()

        when:
        def problems = spy.wrong(dogType, dtoType, pet, dto, ctx)

        then:
        1 * spy.wrongSource(dogType, pet, ctx) >> Optional.of('source')
        1 * spy.wrongTarget(dtoType, dto, ctx) >> Optional.of('target')
        1 * spy._
        0 * _

        expect:
        problems == ['source', 'target']
    }

    def 'a name that stands for no class is unusable'() {
        when:
        def problem = dispatch.unusable('p.X', null, ctx)

        then:
        0 * _

        expect:
        problem.get() == '@MapSubtype names p.X, which is no class or interface'
    }

    def 'a generic class is unusable'() {
        TypeElement generic = Mock()

        when:
        def problem = dispatch.unusable('p.X', generic, ctx)

        then:
        1 * generic.typeParameters >> [Stub(TypeParameterElement)]
        0 * _

        expect:
        problem.get() == '@MapSubtype names p.X, and a generic class cannot be a branch'
    }

    def 'a class that the generated class cannot name is unusable: #nameable'() {
        TypeElement plain = Mock()

        when:
        def problem = dispatch.unusable('p.X', plain, ctx)

        then:
        1 * plain.typeParameters >> []
        1 * plain.asType() >> dogType
        1 * ctx.isNameable(dogType) >> nameable
        0 * _

        expect:
        problem == expected

        where:
        nameable | expected
        true     | Optional.empty()
        false    | Optional.of('@MapSubtype names p.X, which the generated class cannot use')
    }

    def 'the source of a branch is a real subtype of the source: same #same, assignable #assignable'() {
        when:
        def problem = dispatch.wrongSource(dogType, pet, ctx)

        then:
        1 * ctx.simpleName(dogType) >> 'Dog'
        1 * ctx.isSameType(dogType, petType) >> same
        asked * ctx.isAssignableType(dogType, petType) >> assignable
        0 * _

        expect:
        problem.present == wrong
        !wrong || problem.get().contains(text)
        same || !wrong || problem.get().endsWith("which is no subtype of ${pet.text()}")

        where:
        same  | asked | assignable | wrong | text
        true  | 0     | false      | true  | 'the source Dog, which is the source itself'
        false | 1     | false      | true  | 'the source Dog, which is no subtype of'
        false | 1     | true       | false | ''
    }

    def 'the target of a branch is the target or a subtype of it: #assignable'() {
        when:
        def problem = dispatch.wrongTarget(dogType, dto, ctx)

        then:
        1 * ctx.isAssignableType(dogType, dtoType) >> assignable
        names * ctx.simpleName(dogType) >> 'Dog'
        0 * _

        expect:
        problem.present != assignable
        assignable || problem.get().contains("neither ${dto.text()} nor a subtype")

        where:
        assignable | names
        true       | 0
        false      | 1
    }

    def 'a branch to the target itself keeps the use of the target: #same'() {
        when:
        def use = dispatch.declared(dogType, dto, ctx)

        then:
        1 * ctx.isSameType(dogType, dtoType) >> same
        0 * _

        expect:
        use.is(dto) == same
        use.type.is(same ? dtoType : dogType)

        where:
        same << [true, false]
    }

    def 'a subtype stands before its supertype, else the order is as declared'() {
        def first = new SubtypeDispatch.Declared(branch(), dogType, dto)
        def second = new SubtypeDispatch.Declared(branch(), catType, dto)
        SubtypeDispatch spy = Spy()

        when:
        def ordered = spy.ordered([first, second], ctx)

        then:
        1 * spy.position(first, [], ctx) >> 0
        1 * spy.position(second, [first], ctx) >> 0
        1 * spy._
        0 * _

        expect:
        ordered == [second, first]
    }

    def 'the position of a branch is before the first supertype of its source: #assignable'() {
        def dog = new SubtypeDispatch.Declared(branch(), dogType, dto)
        def cat = new SubtypeDispatch.Declared(branch(), catType, dto)

        when:
        def position = dispatch.position(cat, [dog], ctx)

        then:
        1 * ctx.isAssignableType(catType, dogType) >> assignable
        0 * _

        expect:
        position == expected

        where:
        assignable | expected
        true       | 0
        false      | 1
    }

    def 'the rule reads the source, has a premise for each branch and, for #missing.size() uncovered types, one for the other values'() {
        def declared = branch()
        def branches = [new SubtypeDispatch.Declared(declared, dogType, dto)]
        SubtypeDispatch spy = Spy()

        when:
        def rule = spy.rule(pet, dto, branches, ctx)

        then:
        1 * spy.missing(petType, [dogType], ctx) >> missing
        reasons * spy.reason(pet, missing, ctx) >> 'why'
        1 * spy._
        0 * _

        expect:
        rule.kind == Rule.Kind.BRANCH
        rule.weight == Weights.STEP
        rule.label.startsWith('subtype')
        rule.label.endsWith(io.github.joke.percolate.spi.builtins.Labels.simple(dtoType))
        rule.premises*.kind == kinds
        rule.premises[0].type == pet
        rule.premises[1].type == dto
        rule.premises[1].variable.get() == TypeUse.nonNull(dogType)
        rule.consumed == [declared] as Set
        rule.codegen.form() == Codegen.Form.STATEMENTS

        where:
        missing       | reasons | kinds
        []            | 0       | [Premise.Kind.SOURCE, Premise.Kind.BRANCH]
        [Mock(TypeMirror)] | 1  | [Premise.Kind.SOURCE, Premise.Kind.BRANCH, Premise.Kind.OTHERWISE]
    }

    def 'the code of the rule is the rendering of the branches'() {
        SubtypeDispatch spy = Spy()
        CodeContext context = Mock()

        when:
        def code = spy.rule(pet, dto, [], ctx).codegen.render(context)

        then:
        1 * spy.missing(petType, [], ctx) >> []
        1 * spy._
        1 * context.sourceVersion() >> javax.lang.model.SourceVersion.RELEASE_11
        1 * ctx.option('percolate.switch.style') >> Optional.empty()
        1 * context.value() >> CodeBlock.of('pet')
        0 * _

        expect:
        code.toString().startsWith('throw new')
    }

    def 'a type with a branch for it or for a supertype is covered'() {
        when:
        def missing = dispatch.missing(dogType, [petType], ctx)

        then:
        1 * ctx.erasure(dogType) >> dogType
        1 * ctx.erasure(petType) >> petType
        1 * ctx.isAssignableType(dogType, petType) >> true
        0 * _

        expect:
        missing == []
    }

    def 'a sealed type without an object of its own is covered by its subtypes'() {
        SubtypeDispatch spy = Spy()

        when:
        def missing = spy.missing(petType, [dogType], ctx)

        then:
        1 * ctx.erasure(petType) >> petType
        1 * ctx.erasure(dogType) >> dogType
        1 * ctx.isAssignableType(petType, dogType) >> false
        1 * ctx.permittedSubtypes(petType) >> [dogType, catType]
        1 * spy.isAbstract(petType, ctx) >> true
        1 * spy.missing(dogType, [dogType], ctx) >> []
        1 * spy.missing(catType, [dogType], ctx) >> [catType]
        1 * spy._
        0 * _

        expect:
        missing == [catType]
    }

    def 'a type that is not sealed or that has objects of its own is missing: #permitted.size() subtypes'() {
        SubtypeDispatch spy = Spy()

        when:
        def missing = spy.missing(petType, [], ctx)

        then:
        1 * ctx.permittedSubtypes(petType) >> permitted
        asked * spy.isAbstract(petType, ctx) >> false
        1 * spy._
        0 * _

        expect:
        missing == [petType]

        where:
        permitted          | asked
        []                 | 0
        [Mock(TypeMirror)] | 1
    }

    def 'an interface and an abstract class have no object of their own: #kind #modifiers'() {
        TypeElement found = Mock()

        when:
        def result = dispatch.isAbstract(petType, ctx)

        then:
        1 * ctx.asTypeElement(petType) >> Optional.of(found)
        1 * found.kind >> kind
        asked * found.modifiers >> (modifiers as Set)
        0 * _

        expect:
        result == expected

        where:
        kind                  | asked | modifiers           | expected
        ElementKind.INTERFACE | 0     | []                  | true
        ElementKind.CLASS     | 1     | [Modifier.ABSTRACT] | true
        ElementKind.CLASS     | 1     | []                  | false
    }

    def 'the reason names the source if it can arrive itself'() {
        when:
        def reason = dispatch.reason(pet, [petType], ctx)

        then:
        1 * ctx.simpleName(petType) >> 'Pet'
        1 * ctx.isSameType(petType, petType) >> true
        0 * _

        expect:
        reason.startsWith("a value of ${pet.text()} can arrive")
        reason.contains('can arrive that no @MapSubtype covers: Pet itself')
        reason.contains('using = "..."')
    }

    def 'the reason names the missing subtypes of a sealed type'() {
        when:
        def reason = dispatch.reason(pet, [dogType, catType], ctx)

        then:
        1 * ctx.simpleName(petType) >> 'Pet'
        1 * ctx.isSameType(dogType, petType) >> false
        1 * ctx.isSameType(catType, petType) >> false
        1 * ctx.simpleName(dogType) >> 'Dog'
        1 * ctx.simpleName(catType) >> 'Cat'
        0 * _

        expect:
        reason.startsWith('no @MapSubtype covers Dog, Cat of the sealed type Pet')
    }
    def 'each branch has a premise with a name of its own, and the code reads the body by this name: #missing.size() missing'() {
        TypeMirror first = Mock()
        TypeMirror second = Mock()
        def branches = [first, second].collect { new SubtypeDispatch.Declared(branch(), it, dto) }
        SubtypeDispatch spy = Spy()
        CodeContext context = Mock()
        Body body = Mock()

        when:
        def rule = spy.rule(pet, dto, branches, ctx)
        rule.codegen.render(context)

        then:
        1 * spy.missing(petType, [first, second], ctx) >> missing
        others * spy.reason(pet, missing, ctx) >> 'why'
        1 * spy._
        1 * context.sourceVersion() >> javax.lang.model.SourceVersion.RELEASE_21
        1 * ctx.option('percolate.switch.style') >> Optional.empty()
        1 * context.value() >> CodeBlock.of('pet')
        1 * context.body('branch1') >> body
        1 * context.body('branch2') >> body
        others * context.body('otherwise') >> body
        2 * body.variable() >> 'sub'
        (2 + others) * body.declarations() >> CodeBlock.of('')
        (2 + others) * body.value() >> CodeBlock.of('made')
        1 * first.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'Dog')
        1 * second.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('p', 'Cat')
        0 * _

        expect:
        rule.premises*.name.take(3) == ['source', 'branch1', 'branch2']

        where:
        missing            | others
        []                 | 0
        [Mock(TypeMirror)] | 1
    }

}
