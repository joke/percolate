package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.CallableDeclarations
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
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.UNMODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.VIEW

/** The description of the parameters of a method that percolate can call. */
@Tag('unit')
class CallParametersSpec extends Specification {

    GuardedReaders readers = Mock()
    NullabilityResolver nullness = Mock()
    @Subject
    CallParameters parameters = new CallParameters(readers, nullness)

    MapperContext ctx = Mock()
    VariableElement parameter = Mock()
    TypeMirror type = Mock()

    def 'each parameter has its name, its type and what a reader declares, of a method of any receiver'() {
        CallParameters subject = Spy(constructorArgs: [readers, nullness])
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
        CallParameters subject = Spy(constructorArgs: [readers, nullness])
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

    private TypeUse marked(final Modifiability modifiability, final TypeUse... arguments) {
        new TypeUse(type, Nullability.NON_NULL, arguments.toList(), modifiability)
    }
}
