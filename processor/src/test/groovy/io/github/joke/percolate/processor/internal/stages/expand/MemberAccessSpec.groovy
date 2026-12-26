package io.github.joke.percolate.processor.internal.stages.expand

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Modifier
import javax.lang.model.element.Name
import javax.lang.model.element.NestingKind
import javax.lang.model.element.PackageElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.ArrayType
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.WildcardType
import javax.lang.model.util.Elements
import javax.lang.model.util.Types

/** Which members of a class the generated class can use: the rule of Java for a class of the package of the mapper. */
@Tag('unit')
class MemberAccessSpec extends Specification {

    Elements elements = Mock()
    Types types = Mock()
    MemberAccess access = new MemberAccess(elements, types)
    PackageElement from = Mock()
    PackageElement other = Mock()

    def 'an element with #modifiers, in the same package: #same, is visible: #visible'() {
        Element element = Mock()

        when:
        def found = access.isVisible(element, from)

        then:
        1 * element.modifiers >> (modifiers as Set)
        asked * elements.getPackageOf(element) >> (same ? from : other)
        0 * _

        expect:
        found == visible

        where:
        modifiers            | same  | asked | visible
        [Modifier.PUBLIC]    | false | 0     | true
        []                   | true  | 1     | true
        []                   | false | 1     | false
        [Modifier.PROTECTED] | true  | 1     | true
        [Modifier.PROTECTED] | false | 1     | false
        [Modifier.PRIVATE]   | true  | 0     | false
    }

    def 'a class is accessible if it and each class around it is visible'() {
        TypeElement inner = Mock()
        TypeElement outer = Mock()
        PackageElement pkg = Mock()
        MemberAccess spied = Spy(constructorArgs: [elements, types])

        when:
        def found = spied.isAccessibleClass(inner, from)

        then:
        1 * spied.isVisible(inner, from) >> innerVisible
        (innerVisible ? 1 : 0) * inner.enclosingElement >> outer
        (innerVisible ? 1 : 0) * spied.isVisible(outer, from) >> outerVisible
        (innerVisible && outerVisible ? 1 : 0) * outer.enclosingElement >> pkg
        (innerVisible ? 1 : 0) * spied.isAccessibleClass(outer, from) >> { callRealMethod() }
        (innerVisible && outerVisible ? 1 : 0) * spied.isAccessibleClass(pkg, from) >> { callRealMethod() }
        1 * spied._
        0 * _

        expect:
        found == expected

        where:
        innerVisible | outerVisible | expected
        true         | true         | true
        true         | false        | false
        false        | true         | false
    }

    def 'a member is usable if its class is accessible, it is visible and it declares no checked exception'() {
        Element member = Mock()
        TypeElement type = Mock()
        MemberAccess spied = Spy(constructorArgs: [elements, types])

        when:
        def usable = spied.isUsable(member, type, from)

        then:
        1 * spied.isAccessibleClass(type, from) >> accessible
        (accessible ? 1 : 0) * spied.isVisible(member, from) >> visible
        (accessible && visible ? 1 : 0) * spied.checked(member) >> thrown.collect { Mock(TypeMirror) }
        1 * spied._
        0 * _

        expect:
        usable == expected

        where:
        accessible | visible | thrown | expected
        true       | true    | []     | true
        true       | true    | [1]    | false
        true       | false   | []     | false
        false      | true    | []     | false
    }

    def 'a #kind with #modifiers and the nesting #nesting can be created: #creatable'() {
        TypeElement type = Mock()

        when:
        def found = access.isCreatable(type)

        then:
        _ * type.kind >> kind
        _ * type.modifiers >> (modifiers as Set)
        _ * type.nestingKind >> nesting
        0 * _

        expect:
        found == creatable

        where:
        kind                           | modifiers           | nesting               | creatable
        ElementKind.CLASS              | []                  | NestingKind.TOP_LEVEL | true
        ElementKind.valueOf('RECORD')  | [Modifier.STATIC]   | NestingKind.MEMBER    | true
        ElementKind.CLASS              | [Modifier.STATIC]   | NestingKind.MEMBER    | true
        ElementKind.CLASS              | []                  | NestingKind.MEMBER    | false
        ElementKind.CLASS              | [Modifier.ABSTRACT] | NestingKind.TOP_LEVEL | false
        ElementKind.INTERFACE          | []                  | NestingKind.TOP_LEVEL | false
        ElementKind.ENUM               | []                  | NestingKind.TOP_LEVEL | false
    }

    def 'only a method or a constructor declares exceptions, and only the checked ones count'() {
        ExecutableElement method = Mock()
        TypeMirror checked = Mock()
        TypeMirror unchecked = Mock()
        MemberAccess spied = Spy(constructorArgs: [elements, types])

        when:
        def found = spied.checked(method)

        then:
        1 * method.thrownTypes >> [checked, unchecked]
        1 * spied.isUnchecked(checked) >> false
        1 * spied.isUnchecked(unchecked) >> true
        1 * spied._
        0 * _

        expect:
        found == [checked]
        access.checked(Mock(Element)) == []
    }

    def 'an exception is unchecked if it is a runtime exception or an error: #runtime, #error'() {
        TypeMirror thrown = Mock()
        MemberAccess spied = Spy(constructorArgs: [elements, types])

        when:
        def found = spied.isUnchecked(thrown)

        then:
        1 * spied.isSubtype(thrown, 'java.lang.RuntimeException') >> runtime
        (runtime ? 0 : 1) * spied.isSubtype(thrown, 'java.lang.Error') >> error
        1 * spied._
        0 * _

        expect:
        found == (runtime || error)

        where:
        runtime | error
        true    | false
        false   | true
        false   | false
    }

    def 'a subtype is asked against the named type'() {
        TypeMirror type = Mock()
        TypeElement supertype = Mock()
        TypeMirror mirror = Mock()

        when:
        def found = access.isSubtype(type, 'java.lang.Error')

        then:
        1 * elements.getTypeElement('java.lang.Error') >> supertype
        1 * supertype.asType() >> mirror
        1 * types.isSubtype(type, mirror) >> true
        0 * _

        expect:
        found
    }

    def 'the reason names the member, its class and what prevents its use: #kind, #thrown'() {
        TypeElement owner = Mock()
        ExecutableElement member = [
                getEnclosingElement: { owner },
                getKind            : { kind },
                toString           : { 'x()' }] as ExecutableElement
        MemberAccess spied = Spy(constructorArgs: [elements, types])

        when:
        def reason = spied.reason(member, from)

        then:
        1 * owner.qualifiedName >> name('dto.Far')
        1 * spied.checked(member) >> thrown.collect { text -> [toString: { text }] as TypeMirror }
        asked * spied.inaccessibility(member, from) >> ' is not'
        1 * spied._
        0 * _

        expect:
        reason == expected

        where:
        kind                    | thrown               | asked | expected
        ElementKind.METHOD      | []                   | 1     | 'x() of dto.Far is not accessible from the generated class'
        ElementKind.CONSTRUCTOR | []                   | 1     | 'the constructor x() of dto.Far is not accessible from the generated class'
        ElementKind.METHOD      | ['a.Boom', 'b.Bang'] | 0     | 'x() of dto.Far declares throws a.Boom, b.Bang'
    }

    def 'a member that the generated class can call is left out for its types: #visible, #accessible'() {
        Element member = Mock()
        TypeElement owner = Mock()
        MemberAccess spied = Spy(constructorArgs: [elements, types])

        when:
        def found = spied.inaccessibility(member, from)

        then:
        1 * spied.isVisible(member, from) >> visible
        (visible ? 1 : 0) * member.enclosingElement >> owner
        (visible ? 1 : 0) * spied.isAccessibleClass(owner, from) >> accessible
        1 * spied._
        0 * _

        expect:
        found == expected

        where:
        visible | accessible | expected
        true    | true       | ' has a type that is not'
        true    | false      | ' is not'
        false   | true       | ' is not'
    }

    def 'a declared type can be written if its class and each of its arguments can: #accessible, #argument'() {
        Element element = Mock()
        TypeMirror nested = Mock()
        DeclaredType type = Mock()
        MemberAccess spied = Spy(constructorArgs: [elements, types])

        when:
        def found = spied.isNameableClass(type, from)

        then:
        1 * type.asElement() >> element
        1 * spied.isAccessibleClass(element, from) >> accessible
        (accessible ? 1 : 0) * type.typeArguments >> [nested]
        (accessible ? 1 : 0) * spied.isNameable(nested, from) >> argument
        1 * spied._
        0 * _

        expect:
        found == (accessible && argument)

        where:
        accessible | argument
        true       | true
        true       | false
        false      | true
    }

    def 'an array asks its component, a wildcard its bounds and a declared type its class: #answer'() {
        TypeMirror component = Mock()
        def array = [getComponentType: { component }] as ArrayType
        WildcardType wildcard = Mock()
        DeclaredType declared = Mock()
        def type = [array: array, wildcard: wildcard, declared: declared][kind]
        MemberAccess spied = Spy(constructorArgs: [elements, types])

        when:
        def found = spied.isNameable(type, from)

        then:
        (kind == 'array' ? 1 : 0) * spied.isNameable(component, from) >> answer
        (kind == 'wildcard' ? 1 : 0) * spied.isNameableBound(wildcard, from) >> answer
        (kind == 'declared' ? 1 : 0) * spied.isNameableClass(declared, from) >> answer
        1 * spied._
        0 * _

        expect:
        found == answer

        where:
        kind       | answer
        'array'    | true
        'array'    | false
        'wildcard' | true
        'wildcard' | false
        'declared' | true
        'declared' | false
    }

    def 'a type that names no class can be written'() {
        expect:
        access.isNameable(Mock(TypeMirror), from)
    }

    def 'each bound of a wildcard must be writable: #nameable'() {
        TypeMirror bound = Mock()
        WildcardType wildcard = Mock()
        MemberAccess spied = Spy(constructorArgs: [elements, types])

        when:
        def found = spied.isNameableBound(wildcard, from)

        then:
        1 * wildcard.extendsBound >> bound
        1 * wildcard.superBound >> null
        1 * spied.isNameable(bound, from) >> nameable
        1 * spied._
        0 * _

        expect:
        found == nameable

        where:
        nameable << [true, false]
    }


    def 'a type that is no subtype of the named type is none'() {
        TypeMirror type = Mock()
        TypeElement supertype = Mock()
        TypeMirror mirror = Mock()

        when:
        def found = access.isSubtype(type, 'java.lang.Error')

        then:
        1 * elements.getTypeElement('java.lang.Error') >> supertype
        1 * supertype.asType() >> mirror
        1 * types.isSubtype(type, mirror) >> false
        0 * _

        expect:
        !found
    }

    private static Name name(final String value) {
        [toString: { value }] as Name
    }
}
