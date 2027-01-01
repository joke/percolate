package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.processor.nullability.Supertypes
import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.WildcardType
import javax.lang.model.util.Elements
import javax.lang.model.util.Types

/** {@link MemberReader}: the marks for modifiability that a captured type keeps. */
@Tag('unit')
class MemberReaderSpec extends Specification {

    MemberReader reader = new MemberReader(
            Mock(Elements), Mock(Types), Mock(NullabilityResolver), new Supertypes(Mock(Types), Mock(NullabilityResolver)))

    TypeMirror captured = Mock()
    TypeMirror bound = Mock()

    def 'a captured wildcard has the mark of its upper bound'() {
        WildcardType wildcard = Mock()
        def use = new TypeUse(wildcard, Nullability.NON_NULL,
                [new TypeUse(bound, Nullability.NON_NULL, [], Modifiability.UNMODIFIABLE)])

        when:
        def result = reader.captured(use, captured)

        then:
        1 * wildcard.extendsBound >> bound
        0 * _

        expect:
        result.modifiability == Modifiability.UNMODIFIABLE
    }

    def 'a captured wildcard without an upper bound has its own mark'() {
        WildcardType wildcard = Mock()
        def use = new TypeUse(wildcard, Nullability.NON_NULL, [], Modifiability.VIEW)

        when:
        def result = reader.captured(use, captured)

        then:
        1 * wildcard.extendsBound >> null
        0 * _

        expect:
        result.modifiability == Modifiability.VIEW
    }

    def 'the captured type of a use keeps its mark'() {
        DeclaredType site = Mock()
        WildcardType wildcard = Mock()
        def use = new TypeUse(Mock(DeclaredType), Nullability.NON_NULL, [TypeUse.nonNull(wildcard)],
                Modifiability.UNMODIFIABLE)

        when:
        def result = reader.captured(use, site)

        then:
        1 * wildcard.extendsBound >> null
        1 * site.typeArguments >> [captured]
        0 * _

        expect:
        result.modifiability == Modifiability.UNMODIFIABLE
    }
}
