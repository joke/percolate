package io.github.joke.percolate.spi.conversion

import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * Each factory of {@link Premise} states how the value is got, and the name under which the code reads it.
 */
@Tag('unit')
class PremiseSpec extends Specification {

    TypeUse type = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse item = TypeUse.nullable(Mock(TypeMirror))

    def 'the premise of kind #kind is named #name'() {
        when:
        def premise = factory(type, item)

        then:
        0 * _

        expect:
        premise.kind == kind
        premise.name == name
        premise.type == type
        premise.variable == (scoped ? Optional.of(item) : Optional.empty())
        premise.scoped == scoped
        !premise.inLambda
        premise.key == key

        where:
        factory                                      | kind                 | name      | scoped | key
        ({ t, i -> Premise.from(t) })                | Premise.Kind.FROM    | 'value'   | false  | ''
        ({ t, i -> Premise.from('first', t) })       | Premise.Kind.FROM    | 'first'   | false  | ''
        ({ t, i -> Premise.source(t) })              | Premise.Kind.SOURCE  | 'source'  | false  | ''
        ({ t, i -> Premise.each(i, t) })             | Premise.Kind.EACH    | 'element' | true   | ''
        ({ t, i -> Premise.each('key', i, t) })      | Premise.Kind.EACH    | 'key'     | true   | ''
        ({ t, i -> Premise.each('value', i, t) })    | Premise.Kind.EACH    | 'value'   | true   | ''
        ({ t, i -> Premise.present(i, t) })          | Premise.Kind.PRESENT | 'content' | true   | ''
        ({ t, i -> Premise.named('z', t, 'zone') })  | Premise.Kind.NAMED   | 'z'       | false  | 'zone'
        ({ t, i -> Premise.member('city', t) })      | Premise.Kind.MEMBER  | 'city'    | false  | ''
        ({ t, i -> Premise.input('p', t) })          | Premise.Kind.INPUT   | 'p'       | false  | ''
        ({ t, i -> Premise.branch('branch1', i, t) })| Premise.Kind.BRANCH  | 'branch1' | true   | ''
    }

    def 'a premise from a text holds the type of the text, the type of the value and the text'() {
        def string = TypeUse.nonNull(Mock(TypeMirror))
        def target = TypeUse.nonNull(Mock(TypeMirror))

        expect:
        verifyAll(Premise.text('fallback', string, target, 'x')) {
            kind == Premise.Kind.TEXT
            name == 'fallback'
            type == target
            variable == Optional.of(string)
            key == 'x'
            !scoped
            !inLambda
        }
    }

    def 'a premise for a source without a branch has its own body, no variable and the reason as its key'() {
        def target = TypeUse.nonNull(Mock(TypeMirror))

        expect:
        verifyAll(Premise.otherwise(target, 'declare one')) {
            kind == Premise.Kind.OTHERWISE
            name == 'otherwise'
            type == target
            variable.empty
            key == 'declare one'
            scoped
            !inLambda
        }
    }

    def 'a deferred premise is the same premise, made in a lambda'() {
        def premise = Premise.from(TypeUse.nonNull(Mock(TypeMirror)))

        expect:
        !premise.inLambda
        premise.deferred().inLambda
        premise.deferred().type == premise.type
        premise.deferred().kind == premise.kind
    }

    def 'a premise for a parameter asks for it by its name'() {
        def premise = Premise.input('settings', TypeUse.nonNull(Stub(TypeMirror)))

        expect:
        premise.kind == Premise.Kind.INPUT
        premise.name == 'settings'
        !premise.scoped
    }
}
