package io.github.joke.percolate.processor

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Modifier

/**
 * {@link MemberVisibility} is the access modifier the generate stage puts on every strategy-requested class
 * member (design D3 of change {@code add-setter-assembly}). Each constant's lower-case name is the
 * {@code percolate.helpers.visibility} token it answers to.
 */
@Tag('unit')
class MemberVisibilitySpec extends Specification {

    def 'each constant answers to its own lower-case name'() {
        when:
        def tokens = [MemberVisibility.PRIVATE.token(), MemberVisibility.PACKAGE.token(),
                      MemberVisibility.PROTECTED.token(), MemberVisibility.PUBLIC.token()]

        then:
        0 * _

        expect:
        tokens == ['private', 'package', 'protected', 'public']
    }

    def 'each constant contributes its own access modifier, and package contributes none'() {
        when:
        def modifiers = [MemberVisibility.PRIVATE.modifiers(), MemberVisibility.PACKAGE.modifiers(),
                         MemberVisibility.PROTECTED.modifiers(), MemberVisibility.PUBLIC.modifiers()]

        then:
        0 * _

        expect:
        modifiers == [[Modifier.PRIVATE] as Set, [] as Set, [Modifier.PROTECTED] as Set, [Modifier.PUBLIC] as Set]
    }
}
