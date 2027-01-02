package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.ParameterNames
import io.github.joke.percolate.processor.model.CallableDeclarations
import io.github.joke.percolate.processor.model.FieldReceiver
import io.github.joke.percolate.processor.model.ScopeInputOverride
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.spi.method.CallParameter
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.directive.Visibility
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.UNMODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.VIEW

/** The description of the parameters of a method that percolate can call. */
@Tag('unit')
class CallParametersSpec extends Specification {

    GuardedReaders readers = Mock()
    NullabilityResolver nullness = Mock()
    ParameterNames names = Mock()
    @Subject
    CallParameters parameters = new CallParameters(readers, nullness, names)

    MapperContext ctx = Mock()
    VariableElement parameter = Mock()
    TypeMirror type = Mock()

    def 'each parameter has its name, its type and what a reader declares, of a method of any receiver'() {
        CallParameters subject = Spy(constructorArgs: [readers, nullness, names])
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, Mock(TypeMirror), [type], [])
        def declared = [new ScopeInputOverride(parameter, 'tenant', Visibility.INHERITED)]
        def described = new CallParameter('p', TypeUse.nonNull(type), Optional.of('tenant'))
        def uses = [TypeUse.nonNull(type)]
        def agreed = new CallParameter('p', TypeUse.nullable(type), Optional.of('tenant'))

        when:
        def result = subject.of(ctx, method, [method])

        then:
        1 * readers.callable(ctx, method) >> new CallableDeclarations(declared, false)
        1 * element.parameters >> [parameter]
        1 * subject.parameter({ it != null }, parameter, type, declared) >> described
        1 * subject.declaredUses({ it != null }, [method], 0) >> uses
        1 * subject.withAgreedType(described, uses) >> agreed
        1 * subject._
        0 * _

        expect:
        result == [agreed]
    }

    def 'the type of a parameter is read at each declaration'() {
        ExecutableElement first = Mock()
        ExecutableElement second = Mock()
        VariableElement other = Mock()
        TypeMirror otherType = Mock()
        def declarations = [
                new ResolvedMethod(first, Mock(TypeMirror), [type], []),
                new ResolvedMethod(second, Mock(TypeMirror), [otherType], [])]

        when:
        def result = parameters.declaredUses(nullness, declarations, 0)

        then:
        1 * first.parameters >> [parameter]
        1 * second.parameters >> [other]
        1 * nullness.resolve(type, parameter) >> TypeUse.nonNull(type)
        1 * nullness.resolve(otherType, other) >> TypeUse.nullable(otherType)
        0 * _

        expect:
        result == [TypeUse.nonNull(type), TypeUse.nullable(otherType)]
    }

    def 'a parameter keeps its name and key with the agreed type'() {
        CallParameters subject = Spy(constructorArgs: [readers, nullness, names])
        def described = new CallParameter('p', TypeUse.nonNull(type), Optional.of('tenant'))
        def declared = [marked(UNMODIFIABLE)]

        when:
        def result = subject.withAgreedType(described, declared)

        then:
        1 * subject.agreed(described.type, declared) >> TypeUse.nullable(type)
        1 * subject._
        0 * _

        expect:
        result == new CallParameter('p', TypeUse.nullable(type), Optional.of('tenant'))
    }

    def 'the mark counts only if all declarations have one: kept #kept of #declared gives #expected'() {
        expect:
        parameters.agreed(marked(kept), declared.collect { marked(it) }).modifiability == expected

        where:
        kept         | declared                     | expected
        MODIFIABLE   | [MODIFIABLE, MODIFIABLE]     | MODIFIABLE
        UNMODIFIABLE | [UNMODIFIABLE, MODIFIABLE]   | MODIFIABLE
        MODIFIABLE   | [UNMODIFIABLE, MODIFIABLE]   | MODIFIABLE
        UNMODIFIABLE | [UNMODIFIABLE, UNMODIFIABLE] | UNMODIFIABLE
        UNMODIFIABLE | [VIEW, UNMODIFIABLE]         | UNMODIFIABLE
        VIEW         | [VIEW, UNMODIFIABLE]         | VIEW
    }

    def 'a method with one declaration keeps its marks'() {
        def kept = marked(UNMODIFIABLE, marked(VIEW))

        expect:
        parameters.agreed(kept, [kept]).modifiabilities() == [UNMODIFIABLE, VIEW]
    }

    def 'the mark of a part counts only if all declarations have one'() {
        def kept = marked(UNMODIFIABLE, marked(UNMODIFIABLE), marked(UNMODIFIABLE))
        def other = marked(UNMODIFIABLE, marked(MODIFIABLE), marked(UNMODIFIABLE))

        expect:
        parameters.agreed(kept, [kept, other]).modifiabilities() == [UNMODIFIABLE, MODIFIABLE, UNMODIFIABLE]
    }

    def 'a part that a declaration does not write has no mark'() {
        def kept = marked(UNMODIFIABLE, marked(UNMODIFIABLE, marked(UNMODIFIABLE)))

        expect:
        parameters.agreed(kept, [kept, marked(UNMODIFIABLE)]).modifiabilities() == [UNMODIFIABLE, MODIFIABLE, MODIFIABLE]
    }

    def 'the bound of a wildcard is compared with a type argument that is no wildcard'() {
        TypeMirror wildcard = Mock()
        TypeMirror declared = Mock()
        def kept = TypeUse.nonNull(declared)
        def bound = TypeUse.nonNull(declared)

        when:
        def result = parameters.comparable(kept, TypeUse.nonNull(wildcard, bound))

        then:
        1 * wildcard.kind >> TypeKind.WILDCARD
        1 * declared.kind >> TypeKind.DECLARED
        0 * _

        expect:
        result.is(bound)
    }

    def 'a wildcard is compared as it is if the kept part is a wildcard, too'() {
        TypeMirror wildcard = Mock()
        def part = TypeUse.nonNull(wildcard, TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def result = parameters.comparable(TypeUse.nonNull(wildcard), part)

        then:
        1 * wildcard.kind >> TypeKind.WILDCARD
        0 * _

        expect:
        result.is(part)
    }

    def 'a wildcard without a bound is compared as it is'() {
        TypeMirror wildcard = Mock()
        TypeMirror declared = Mock()
        def part = TypeUse.nonNull(wildcard)

        when:
        def result = parameters.comparable(TypeUse.nonNull(declared), part)

        then:
        1 * wildcard.kind >> TypeKind.WILDCARD
        1 * declared.kind >> TypeKind.DECLARED
        0 * _

        expect:
        result.is(part)
    }

    def 'the type of a parameter is resolved with its nullness'() {
        Name name = Mock()

        when:
        def result = parameters.parameter(nullness, parameter, type, [])

        then:
        1 * parameter.simpleName >> name
        1 * name.toString() >> 'arg'
        1 * nullness.resolve(type, parameter) >> TypeUse.nullable(type)
        0 * _

        expect:
        result == new CallParameter('arg', TypeUse.nullable(type), Optional.empty())
    }

    def 'only a parameter with an inherited value has a key: #visibility'() {
        def declared = [new ScopeInputOverride(Mock(VariableElement), 'other', Visibility.INHERITED),
                        new ScopeInputOverride(parameter, 'tenant', visibility)]

        expect:
        parameters.key(parameter, declared) == key

        where:
        visibility           | key
        Visibility.INHERITED | Optional.of('tenant')
        Visibility.LOCAL     | Optional.empty()
    }

    def 'the keys of a method are in the order of its parameters'() {
        ExecutableElement element = Mock()
        VariableElement mapped = Mock()
        def method = new ResolvedMethod(element, Mock(TypeMirror), [type, type], [])

        when:
        def result = parameters.keys(ctx, method)

        then:
        1 * readers.callable(ctx, method) >>
                new CallableDeclarations([new ScopeInputOverride(parameter, 'tenant', Visibility.INHERITED)], false)
        1 * element.parameters >> [mapped, parameter]
        0 * _

        expect:
        result == [Optional.empty(), Optional.of('tenant')]
    }

    def 'a class file without names comes before different names: #cause'() {
        CallParameters subject = Spy(constructorArgs: [readers, nullness, names])
        def method = new ResolvedMethod(Mock(ExecutableElement), type, [], [])
        def receiver = new FieldReceiver('texts', 1)

        when:
        def result = subject.unnamed(ctx, receiver, method, [method])

        then:
        1 * subject.unknown([method]) >> unknown
        (unknown.present ? 0 : 1) * subject.differing(ctx, receiver, method, [method]) >> Optional.of('differ')
        1 * subject._
        0 * _

        expect:
        result == Optional.of(expected)

        where:
        cause       | unknown               | expected
        'unknown'   | Optional.of('none')   | 'none'
        'different' | Optional.empty()      | 'differ'
    }

    def 'of several declarations without names the first text counts'() {
        ExecutableElement first = Mock()
        ExecutableElement second = Mock()
        ExecutableElement third = Mock()
        def declarations = [first, second, third].collect { new ResolvedMethod(it, type, [], []) }

        when:
        def result = parameters.unknown(declarations)

        then:
        1 * names.unknown(first) >> Optional.of('b')
        1 * names.unknown(second) >> Optional.empty()
        1 * names.unknown(third) >> Optional.of('a')
        0 * _

        expect:
        result == Optional.of('a')
    }

    def 'only different names of a parameter without a key count: keys #keys'() {
        CallParameters subject = Spy(constructorArgs: [readers, nullness, names])
        def method = new ResolvedMethod(Mock(ExecutableElement), type, [type, type], [])
        def receiver = new FieldReceiver('texts', 1)

        when:
        def result = subject.differing(ctx, receiver, method, [method])

        then:
        1 * subject.keys(ctx, method) >> keys
        (0..1) * subject.haveDifferentNames([method], 0) >> false
        (0..1) * subject.haveDifferentNames([method], 1) >> false
        1 * subject._
        0 * _

        expect:
        result == Optional.empty()

        where:
        keys << [[Optional.empty(), Optional.empty()], [Optional.of('a'), Optional.of('b')]]
    }

    def 'different names are said with the declaring types and the type that inherits the method'() {
        CallParameters subject = Spy(constructorArgs: [readers, nullness, names])
        ExecutableElement element = Mock()
        Name name = Mock()
        TypeElement inheriting = Mock()
        Name qualified = Mock()
        TypeMirror text = Mock()
        def method = new ResolvedMethod(element, type, [text], [])
        def receiver = new FieldReceiver('texts', 1)

        when:
        def result = subject.differing(ctx, receiver, method, [method])

        then:
        1 * subject.keys(ctx, method) >> [Optional.empty()]
        1 * subject.haveDifferentNames([method], 0) >> true
        1 * element.simpleName >> name
        1 * name.toString() >> 'box'
        1 * text.toString() >> 'java.lang.String'
        1 * subject.declaringTypes([method]) >> 'm.Alpha and m.Beta'
        1 * ctx.containerOf(receiver) >> inheriting
        1 * inheriting.qualifiedName >> qualified
        1 * qualified.toString() >> 'm.Service'
        1 * subject._
        0 * _

        expect:
        result == Optional.of("the parameters of 'box(java.lang.String)' have different names in m.Alpha and m.Beta. " +
                'Declare the method in m.Service')
    }

    def 'the names of a parameter differ if the declarations write different ones: #first and #second'() {
        expect:
        parameters.haveDifferentNames([declaration(first), declaration(second)], 0) == expected

        where:
        first   | second   | expected
        'width' | 'width'  | false
        'width' | 'height' | true
    }

    def 'the declaring types are in the order of their names'() {
        ExecutableElement first = Mock()
        ExecutableElement second = Mock()
        TypeElement beta = Mock()
        TypeElement alpha = Mock()

        when:
        def result = parameters.declaringTypes(
                [new ResolvedMethod(first, type, [], []), new ResolvedMethod(second, type, [], [])])

        then:
        1 * first.enclosingElement >> beta
        1 * second.enclosingElement >> alpha
        1 * beta.toString() >> 'm.Beta'
        1 * alpha.toString() >> 'm.Alpha'
        0 * _

        expect:
        result == 'm.Alpha and m.Beta'
    }

    def 'a method is called only by its name if a reader declares it: #declared'() {
        def method = new ResolvedMethod(Mock(ExecutableElement), type, [], [])

        when:
        def result = parameters.isOnlyByName(ctx, method)

        then:
        1 * readers.callable(ctx, method) >> new CallableDeclarations([], declared)
        0 * _

        expect:
        result == declared

        where:
        declared << [true, false]
    }

    private ResolvedMethod declaration(final String parameterName) {
        ExecutableElement element = Stub()
        VariableElement declared = Stub()
        Name name = Stub()
        element.parameters >> [declared]
        declared.simpleName >> name
        name.toString() >> parameterName
        new ResolvedMethod(element, type, [type], [])
    }

    private TypeUse marked(final Modifiability modifiability, final TypeUse... arguments) {
        new TypeUse(type, Nullability.NON_NULL, arguments.toList(), modifiability)
    }
}
