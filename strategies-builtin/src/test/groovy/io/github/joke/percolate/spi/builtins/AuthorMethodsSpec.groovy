package io.github.joke.percolate.spi.builtins

import io.github.joke.percolate.Ambient
import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.ThisReceiver
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Modifier
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror

/** Whether the author has a method for a pair of types. */
@Tag('unit')
class AuthorMethodsSpec extends Specification {

    ResolveCtx ctx = Mock()
    CallableMethods methods = Mock()
    ExecutableElement element = Mock()
    VariableElement parameter = Mock()
    TypeMirror source = Mock()
    TypeMirror target = Mock()
    TypeMirror result = Mock()
    TypeMirror taken = Mock()
    Receiver used = Mock()
    AuthorMethods authorMethods = new AuthorMethods()

    def 'without callable methods the author has none'() {
        when:
        def converts = authorMethods.converts(source, target, ctx)
        def gives = authorMethods.gives(target, ctx)

        then:
        2 * ctx.callableMethods() >> null
        0 * _

        expect:
        !converts
        !gives
    }

    def 'a method with one parameter for the source and the target as result converts: #converting'() {
        when:
        def converts = authorMethods.converts(source, target, ctx)

        then:
        1 * ctx.callableMethods() >> methods
        1 * methods.producing(target) >> [candidate(ThisReceiver.INSTANCE)].stream()
        1 * element.modifiers >> [Modifier.PUBLIC]
        1 * ctx.isAssignable(target, result) >> true
        1 * element.parameters >> [parameter]
        1 * parameter.getAnnotation(Ambient) >> null
        1 * ctx.isAssignable(source, taken) >> converting
        0 * _

        expect:
        converts == converting

        where:
        converting << [true, false]
    }

    def 'a method with a narrower result is one for a different pair'() {
        when:
        def converts = authorMethods.converts(source, target, ctx)

        then:
        1 * ctx.callableMethods() >> methods
        1 * methods.producing(target) >> [candidate(used)].stream()
        1 * ctx.isAssignable(target, result) >> false
        0 * _

        expect:
        !converts
    }

    def 'an abstract method of the mapper is none of the author'() {
        when:
        def converts = authorMethods.converts(source, target, ctx)

        then:
        1 * ctx.callableMethods() >> methods
        1 * methods.producing(target) >> [candidate(ThisReceiver.INSTANCE)].stream()
        1 * element.modifiers >> [Modifier.ABSTRACT]
        0 * _

        expect:
        !converts
    }

    def 'an ambient parameter is not the one for the source'() {
        VariableElement ambient = Mock()
        Ambient annotation = Mock()

        when:
        def accepts = authorMethods.accepts(candidate(used), source, ctx)

        then:
        1 * element.parameters >> [ambient]
        1 * ambient.getAnnotation(Ambient) >> annotation
        0 * _

        expect:
        !accepts
    }

    def 'a generated method is an abstract one of the mapper: #mapper #modifier'() {
        def receiver = mapper ? ThisReceiver.INSTANCE : used

        when:
        def generated = authorMethods.isGenerated(candidate(receiver))

        then:
        (mapper ? 1 : 0) * element.modifiers >> [modifier]
        0 * _

        expect:
        generated == expected

        where:
        mapper | modifier          | expected
        true   | Modifier.ABSTRACT | true
        true   | Modifier.DEFAULT  | false
        false  | Modifier.ABSTRACT | false
    }

    def 'a value is given by a method that is not generated: #modifier'() {
        when:
        def gives = authorMethods.gives(target, ctx)

        then:
        1 * ctx.callableMethods() >> methods
        1 * methods.producing(target) >> [candidate(ThisReceiver.INSTANCE)].stream()
        1 * element.modifiers >> [modifier]
        0 * _

        expect:
        gives == expected

        where:
        modifier          | expected
        Modifier.PUBLIC   | true
        Modifier.ABSTRACT | false
    }

    private MethodCandidate candidate(final Receiver receiver) {
        new MethodCandidate(new ResolvedMethod(element, result, [taken], []), receiver)
    }
}
