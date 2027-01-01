package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.CallableDeclarations
import io.github.joke.percolate.processor.model.ScopeInputOverride
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.spi.method.CallParameter
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.directive.Visibility
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror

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

        when:
        def result = subject.of(ctx, method)

        then:
        1 * readers.callable(ctx, method) >> new CallableDeclarations(declared, false)
        1 * element.parameters >> [parameter]
        1 * subject.parameter({ it != null }, parameter, type, declared) >> described
        1 * subject._
        0 * _

        expect:
        result == [described]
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
}
