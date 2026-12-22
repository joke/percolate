package io.github.joke.percolate.spi.builtins.usedtypes

import spock.lang.Specification
import spock.lang.Tag

/**
 * Used types with the built-in strategies: the mappers are real source compiled by {@code compileTestJava}, and each
 * used method names itself in its result.
 */
@Tag('integration')
class UsedTypesEndToEndSpec extends Specification {

    def 'a generic base mapper calls a used helper'() {
        expect:
        new GenericCartMapperImpl().map(new Types.Cart()).item.origin == 'first'
    }

    def 'a used mapper that has used types maps each list element'() {
        expect:
        new NestedCartMapperImpl().mapAll([new Types.Cart(), new Types.Cart()])*.item*.origin == ['first', 'first']
    }

    def 'a used helper maps each element of a list'() {
        expect:
        new ItemListMapperImpl().map([new Types.Item()])*.origin == ['first']
    }

    def 'an ambient parameter of a used method receives the value of the mapper method'() {
        expect:
        new TaggedMapperImpl().map(new Types.Cart(), 'blue').item.origin == 'blue'
    }

    def 'a used type offers the method it implements from a generic base class'() {
        expect:
        new InheritedMapperImpl().map(new Types.Cart()).item.origin == 'inherited'
    }

    def '#rule'() {
        expect:
        mapper.map(new Types.Cart()).item.origin == origin

        where:
        rule                                         | mapper                       | origin
        'the mapper itself wins over a used type'    | new OwnFirstMapperImpl()     | 'own'
        'the order of uses decides between types'    | new OrderOfUsesMapperImpl()  | 'second'
        'the closer return type wins'                | new CloserReturnMapperImpl() | 'first'
        'at equal cost the mapper itself wins'       | new EqualCostMapperImpl()    | 'own'
    }
}
