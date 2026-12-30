package io.github.joke.percolate.spi.builtins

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
import javax.lang.model.type.TypeMirror

/** Whether the author has a method that gives a value of a type. */
@Tag('unit')
class AuthorMethodsSpec extends Specification {

    ResolveCtx ctx = Mock()
    CallableMethods methods = Mock()
    ExecutableElement element = Mock()
    TypeMirror target = Mock()
    TypeMirror result = Mock()
    Receiver used = Mock()
    AuthorMethods authorMethods = new AuthorMethods()

    def 'without callable methods the author has none'() {
        when:
        def gives = authorMethods.gives(target, ctx)

        then:
        1 * ctx.callableMethods() >> null
        0 * _

        expect:
        !gives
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
        new MethodCandidate(new ResolvedMethod(element, result, [], []), receiver)
    }
}
