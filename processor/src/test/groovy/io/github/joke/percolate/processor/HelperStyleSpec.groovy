package io.github.joke.percolate.processor

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Modifier

/**
 * {@link HelperStyle} is the modifier policy the generate stage puts on every strategy-requested class member
 * (design D3 of change {@code add-setter-assembly}). Style only: it never changes which members are emitted.
 */
@Tag('unit')
class HelperStyleSpec extends Specification {

    def 'the default style reproduces the previous private static final field'() {
        when:
        def fields = new HelperStyle(MemberVisibility.PRIVATE, true).fieldModifiers() as List

        then:
        0 * _

        expect:
        fields == [Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL]
    }

    def 'the visibility sets the access modifier of both kinds'() {
        when:
        def members = new HelperStyle(visibility, true).memberModifiers() as List
        def fields = new HelperStyle(visibility, true).fieldModifiers() as List

        then:
        0 * _

        expect:
        members == access + [Modifier.STATIC]
        fields == access + [Modifier.STATIC, Modifier.FINAL]

        where:
        visibility                 | access
        MemberVisibility.PRIVATE   | [Modifier.PRIVATE]
        MemberVisibility.PACKAGE   | []
        MemberVisibility.PROTECTED | [Modifier.PROTECTED]
        MemberVisibility.PUBLIC    | [Modifier.PUBLIC]
    }

    def 'switching static off drops it from both kinds, and a field stays final regardless'() {
        when:
        def members = new HelperStyle(MemberVisibility.PRIVATE, false).memberModifiers() as List
        def fields = new HelperStyle(MemberVisibility.PRIVATE, false).fieldModifiers() as List

        then:
        0 * _

        expect:
        members == [Modifier.PRIVATE]
        fields == [Modifier.PRIVATE, Modifier.FINAL]
    }

    def 'the two options compose'() {
        when:
        def members = new HelperStyle(MemberVisibility.PUBLIC, false).memberModifiers() as List

        then:
        0 * _

        expect:
        members == [Modifier.PUBLIC]
    }

    def 'a method that uses the instance has the visibility and is not static'() {
        def style = new HelperStyle(MemberVisibility.PROTECTED, true)

        expect:
        style.instanceModifiers() as List == [Modifier.PROTECTED]
    }
}
