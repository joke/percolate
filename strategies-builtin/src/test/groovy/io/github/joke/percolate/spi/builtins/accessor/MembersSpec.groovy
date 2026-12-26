package io.github.joke.percolate.spi.builtins.accessor

import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.lang.reflect.InvocationTargetException
import java.util.stream.Stream

/** {@link Members} unit-tested mock-only: it selects the methods without parameters from the members of a type. */
@Tag('unit')
class MembersSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeUse type = TypeUse.nonNull(Mock(TypeMirror))

    def 'noArgMethods gives the methods of the type that have no parameter'() {
        def getter = TestMembers.method('getName', type)
        def setter = TestMembers.method('setName', type, [TestMembers.parameter('name', type)])
        def field = TestMembers.field('name', type)
        def constructor = TestMembers.constructor(type)

        when:
        def found = Members.noArgMethods(type, ctx).toList()

        then:
        1 * ctx.members(type) >> Stream.of(getter, setter, field, constructor)
        0 * _

        expect:
        found == [getter]
    }

    // The @UtilityClass contract: Lombok generates a private constructor that refuses instantiation. Nothing in
    // production calls it, so it is exercised here — the holder is a namespace, and a stray `new Members()` from a
    // future edit must keep failing rather than quietly producing an instance.
    def 'the holder refuses instantiation'() {
        def constructor = Members.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }
}
