package io.github.joke.percolate.spi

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
        premise.key == key

        where:
        factory                                      | kind                 | name      | scoped | key
        ({ t, i -> Premise.from(t) })                | Premise.Kind.FROM    | 'value'   | false  | ''
        ({ t, i -> Premise.from('first', t) })       | Premise.Kind.FROM    | 'first'   | false  | ''
        ({ t, i -> Premise.source(t) })              | Premise.Kind.SOURCE  | 'source'  | false  | ''
        ({ t, i -> Premise.each(i, t) })             | Premise.Kind.EACH    | 'element' | true   | ''
        ({ t, i -> Premise.present(i, t) })          | Premise.Kind.PRESENT | 'content' | true   | ''
        ({ t, i -> Premise.named('z', t, 'zone') })  | Premise.Kind.NAMED   | 'z'       | false  | 'zone'
        ({ t, i -> Premise.member('city', t) })      | Premise.Kind.MEMBER  | 'city'    | false  | ''
    }
}
