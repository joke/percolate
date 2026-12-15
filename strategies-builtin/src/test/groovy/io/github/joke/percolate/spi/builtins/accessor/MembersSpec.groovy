package io.github.joke.percolate.spi.builtins.accessor

import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import java.lang.reflect.InvocationTargetException
import javax.lang.model.element.Element
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import java.util.stream.Stream

/**
 * {@link Members} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): {@code declaredMembersOf} is a thin delegation to the seam's
 * {@code membersOf}; {@code isInObjectClass} reads only the raw {@link Element#getEnclosingElement()} structural
 * link, never a seam question. No javac.
 */
@Tag('unit')
class MembersSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement parent = Mock()

    def 'declaredMembersOf delegates to the seam membersOf'() {
        Element member = Mock()

        when:
        def members = Members.declaredMembersOf(parent, ctx).toList()

        then:
        1 * ctx.membersOf(parent) >> Stream.of(member)
        0 * _

        expect:
        members == [member]
    }

    def 'isInObjectClass is true for a member enclosed by java.lang.Object'() {
        Element member = Mock()
        TypeElement objectElement = Mock()

        when:
        def inObject = Members.isInObjectClass(member)

        then:
        1 * member.enclosingElement >> objectElement
        1 * objectElement.qualifiedName >> nameOf('java.lang.Object')
        0 * _

        expect:
        inObject
    }

    def 'isInObjectClass is false for a member enclosed by a declared, non-Object type'() {
        Element member = Mock()

        when:
        def inObject = Members.isInObjectClass(member)

        then:
        1 * member.enclosingElement >> parent
        1 * parent.qualifiedName >> nameOf('io.example.Person')
        0 * _

        expect:
        !inObject
    }

    def 'isInObjectClass is false when the enclosing element is not a TypeElement'() {
        Element member = Mock()
        Element nonTypeEnclosing = Mock()

        when:
        def inObject = Members.isInObjectClass(member)

        then:
        1 * member.enclosingElement >> nonTypeEnclosing
        0 * _

        expect:
        !inObject
    }

    def 'asNoArgMethod is empty when the member is not a method'() {
        ExecutableElement member = Mock()

        when:
        def method = Members.asNoArgMethod(member, ctx)

        then:
        1 * ctx.isMethod(member) >> false
        0 * _

        expect:
        method.empty
    }

    def 'asNoArgMethod is empty for a method declared on java.lang.Object'() {
        ExecutableElement member = Mock()

        when:
        def method = Members.asNoArgMethod(member, ctx)

        then:
        1 * ctx.isMethod(member) >> true
        1 * member.enclosingElement >> parent
        1 * parent.qualifiedName >> nameOf('java.lang.Object')
        0 * _

        expect:
        method.empty
    }

    def 'asNoArgMethod is empty for a method with parameters'() {
        ExecutableElement member = Mock()
        VariableElement parameter = Mock()

        when:
        def method = Members.asNoArgMethod(member, ctx)

        then:
        1 * ctx.isMethod(member) >> true
        1 * member.enclosingElement >> parent
        1 * parent.qualifiedName >> nameOf('io.example.Person')
        1 * member.parameters >> [parameter]
        0 * _

        expect:
        method.empty
    }

    def 'asNoArgMethod is present for a declared, non-Object, zero-parameter method'() {
        ExecutableElement member = Mock()

        when:
        def method = Members.asNoArgMethod(member, ctx)

        then:
        1 * ctx.isMethod(member) >> true
        1 * member.enclosingElement >> parent
        1 * parent.qualifiedName >> nameOf('io.example.Person')
        1 * member.parameters >> []
        0 * _

        expect:
        method.get().is(member)
    }

    def 'noArgMethodNamed is empty when the name does not match'() {
        ExecutableElement member = Mock()

        when:
        def method = Members.noArgMethodNamed(member, 'getName', ctx)

        then:
        1 * ctx.isMethod(member) >> true
        1 * member.enclosingElement >> parent
        1 * parent.qualifiedName >> nameOf('io.example.Person')
        1 * member.parameters >> []
        1 * member.simpleName >> nameOf('getOther')
        0 * _

        expect:
        method.empty
    }

    def 'noArgMethodNamed is present when the name matches exactly'() {
        ExecutableElement member = Mock()

        when:
        def method = Members.noArgMethodNamed(member, 'getName', ctx)

        then:
        1 * ctx.isMethod(member) >> true
        1 * member.enclosingElement >> parent
        1 * parent.qualifiedName >> nameOf('io.example.Person')
        1 * member.parameters >> []
        1 * member.simpleName >> nameOf('getName')
        0 * _

        expect:
        method.get().is(member)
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

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
