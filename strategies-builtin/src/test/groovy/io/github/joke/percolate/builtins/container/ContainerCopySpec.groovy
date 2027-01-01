package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.spi.code.Codegen
import spock.lang.Specification
import spock.lang.Tag

import java.lang.reflect.InvocationTargetException
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link ContainerCopy} and the types of {@link ContainerCopies}. */
@Tag('unit')
class ContainerCopySpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()
    TypeMirror element = Mock()
    TypeUse demanded = TypeUse.nonNull(type)

    def 'a #name of the same type gets a copy'() {
        TypeElement typeElement = Mock()
        demanded = TypeUse.nonNull(type, TypeUse.nullable(element))

        when:
        def rules = new ContainerCopy().rules(Goals.demanding(TypeUse.nullable(type, demanded.arguments[0]), demanded), ctx)
                .toList()

        then:
        1 * ctx.isAssignable(demanded, demanded) >> true
        1 * ctx.isArray { it.type.is(type) } >> false
        1 * ctx.containers() >> []
        1 * ctx.asTypeElement { it.type.is(type) } >> Optional.of(typeElement)
        1 * typeElement.qualifiedName >> nameOf(name)
        0 * _

        expect:
        verifyAll(rules[0]) {
            kind == Rule.Kind.COPY
            label == 'copy'
            weight == Weights.NOOP
            premises == [Premise.source(demanded)]
            codegen.render(single()).toString() == code
        }

        where:
        name                   | code
        'java.util.Collection' | 'new java.util.ArrayList<>(s)'
        'java.util.Map'        | 'new java.util.LinkedHashMap<>(s)'
    }

    def 'a sequence gets the copy that it states'() {
        Sequence sequence = Mock()
        Codegen stated = Mock()

        when:
        def copy = ContainerCopies.copyCode(demanded, demanded, demanded, ctx)

        then:
        1 * ctx.containers() >> [sequence]
        1 * ctx.isContainer({ it.type.is(type) }, sequence) >> true
        1 * sequence.copy(demanded, ctx) >> Optional.of(stated)
        0 * _

        expect:
        copy.get().is(stated)
    }

    def 'a type that is no copied container gets no copy: #name'() {
        TypeElement typeElement = Mock()
        Sequence sequence = Mock()

        when:
        def copy = ContainerCopies.copyCode(demanded, demanded, demanded, ctx)

        then:
        1 * ctx.containers() >> [sequence]
        1 * ctx.isContainer({ it.type.is(type) }, sequence) >> matches
        (matches ? 1 : 0) * sequence.copy(demanded, ctx) >> Optional.empty()
        1 * ctx.asTypeElement { it.type.is(type) } >> Optional.of(typeElement)
        1 * typeElement.qualifiedName >> nameOf(name)
        0 * _

        expect:
        copy.empty

        where:
        name                      | matches
        'java.util.stream.Stream' | true
        'java.util.ArrayList'     | false
        'java.lang.String'        | false
    }

    def 'only a sequence is asked for a copy'() {
        Presence presence = Mock()

        when:
        def copy = ContainerCopies.copyCode(demanded, demanded, demanded, ctx)

        then:
        1 * ctx.containers() >> [presence]
        1 * ctx.asTypeElement { it.type.is(type) } >> Optional.empty()
        0 * _

        expect:
        copy.empty
    }

    def 'a target without a copy takes the copy of the source type'() {
        TypeMirror sourceType = Mock()
        TypeElement typeElement = Mock()
        def source = TypeUse.nonNull(sourceType)

        when:
        def rules = new ContainerCopy().rules(Goals.demanding(demanded, source), ctx).toList()

        then:
        1 * ctx.isAssignable(source, demanded) >> true
        1 * ctx.isArray { it.type.is(type) } >> false
        2 * ctx.containers() >> []
        1 * ctx.asTypeElement { it.type.is(type) } >> Optional.empty()
        1 * ctx.asTypeElement { it.type.is(sourceType) } >> Optional.of(typeElement)
        1 * typeElement.qualifiedName >> nameOf('java.util.Map')
        0 * _

        expect:
        rules*.label == ['copy']
    }

    def 'a source that Java does not accept is not copied'() {
        TypeMirror sourceType = Mock()

        when:
        def rules = new ContainerCopy()
                .rules(Goals.demanding(TypeUse.nonNull(type), TypeUse.nonNull(sourceType)), ctx).toList()

        then:
        1 * ctx.isAssignable(TypeUse.nonNull(sourceType), TypeUse.nonNull(type)) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'a type that is no class gets no copy'() {
        when:
        def copy = ContainerCopies.copyCode(demanded, demanded, demanded, ctx)

        then:
        1 * ctx.containers() >> []
        1 * ctx.asTypeElement { it.type.is(type) } >> Optional.empty()
        0 * _

        expect:
        copy.empty
    }

    def 'a source that can be null gets no copy, because the copy of null throws'() {
        when:
        def rules = new ContainerCopy()
                .rules(Goals.demanding(TypeUse.nonNull(type), TypeUse.nullable(type)), ctx).toList()

        then:
        0 * _

        expect:
        rules.empty
    }

    def 'only a source that Java accepts is copied, and an array only of its own type: #name'() {
        TypeMirror sourceType = Mock()

        when:
        def copyable = new ContainerCopy().isCopyable(TypeUse.nonNull(sourceType), TypeUse.nonNull(type), ctx)

        then:
        1 * ctx.isAssignable(TypeUse.nonNull(sourceType), TypeUse.nonNull(type)) >> assignable
        (assignable ? 1 : 0) * ctx.isArray { it.type.is(type) } >> array
        (assignable && array ? 1 : 0) * ctx.isSameType(TypeUse.nonNull(sourceType), TypeUse.nonNull(type)) >> same
        0 * _

        expect:
        copyable == expected

        where:
        name                     | assignable | array | same  | expected
        'not assignable'         | false      | false | false | false
        'a collection'           | true       | false | false | true
        'an array of this type'  | true       | true  | true  | true
        'an array of a subtype'  | true       | true  | false | false
    }

    def 'the holder refuses instantiation'() {
        def constructor = ContainerCopies.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }

    def 'a source that never changes is passed on, so it gets no copy'() {
        def marked = demanded.withModifiability(Modifiability.UNMODIFIABLE)
        TypeElement declaration = Mock()
        Name declared = Mock()

        when:
        def rules = new ContainerCopy().rules(Goals.demanding(marked, marked), ctx).toList()

        then:
        1 * ctx.asTypeElement { it.type.is(type) } >> Optional.of(declaration)
        1 * declaration.qualifiedName >> declared
        1 * declared.toString() >> 'java.util.List'
        0 * _

        expect:
        rules.empty
    }

    def 'a #source source is passed on to a #target target of the same type: #passed'() {
        TypeElement declaration = Mock()
        Name declared = Mock()

        when:
        def answers = [
                ContainerCopies.isPassedOn(
                        demanded.withModifiability(source), demanded.withModifiability(target), ctx),
                ContainerCopies.isPassedOn(
                        demanded.withModifiability(source), TypeUse.nullable(type).withModifiability(target), ctx),
                ContainerCopies.isPassedOn(
                        TypeUse.nullable(type).withModifiability(source),
                        TypeUse.nullable(type).withModifiability(target), ctx)]

        then:
        (passed ? 3 : 0) * ctx.asTypeElement { it.type.is(type) } >> Optional.of(declaration)
        (passed ? 3 : 0) * declaration.qualifiedName >> declared
        (passed ? 3 : 0) * declared.toString() >> 'java.util.List'
        0 * _

        expect:
        answers == [passed] * 3

        where:
        source                     | target                     | passed
        Modifiability.UNMODIFIABLE | Modifiability.UNMODIFIABLE | true
        Modifiability.VIEW         | Modifiability.UNMODIFIABLE | false
        Modifiability.UNMODIFIABLE | Modifiability.MODIFIABLE   | false
    }

    def 'a type without a wrapper is not passed on, so its mark has no effect'() {
        def marked = demanded.withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def passed = ContainerCopies.isPassedOn(marked, marked, ctx)

        then:
        1 * ctx.asTypeElement { it.type.is(type) } >> Optional.empty()
        0 * _

        expect:
        !passed
    }

    def 'a source of another type is not passed on'() {
        TypeMirror other = Mock()
        def source = TypeUse.nonNull(other).withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def passed = ContainerCopies.isPassedOn(source, demanded.withModifiability(Modifiability.UNMODIFIABLE), ctx)

        then:
        0 * _

        expect:
        !passed
    }

    def 'a #name is copied if the source or the target is marked: #source to #target'() {
        TypeElement declaration = Mock()
        Name declared = Mock()
        def from = demanded.withModifiability(source)
        def to = demanded.withModifiability(target)

        when:
        def copy = ContainerCopies.mapCopy(name, from, to, ctx)

        then:
        (asked ? 1 : 0) * ctx.asTypeElement { it.type.is(type) } >> Optional.of(declaration)
        (asked ? 1 : 0) * declaration.qualifiedName >> declared
        (asked ? 1 : 0) * declared.toString() >> name
        0 * _

        expect:
        copy == Optional.ofNullable(copied)

        where:
        name                     | source                     | target                     | asked | copied
        'java.util.SortedMap'    | Modifiability.MODIFIABLE   | Modifiability.UNMODIFIABLE | true  | TreeMap
        'java.util.NavigableMap' | Modifiability.MODIFIABLE   | Modifiability.UNMODIFIABLE | true  | TreeMap
        'java.util.SequencedMap' | Modifiability.MODIFIABLE   | Modifiability.UNMODIFIABLE | true  | LinkedHashMap
        'java.util.SortedMap'    | Modifiability.UNMODIFIABLE | Modifiability.MODIFIABLE   | false | TreeMap
        'java.util.SortedMap'    | Modifiability.VIEW         | Modifiability.MODIFIABLE   | false | TreeMap
        'java.util.SortedMap'    | Modifiability.MODIFIABLE   | Modifiability.MODIFIABLE   | false | null
    }

    def 'the copy of a map for a marked target is wrapped'() {
        TypeElement declaration = Mock()
        Name declared = Mock()
        def target = demanded.withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def code = ContainerCopies.copyCode(target, target, target, ctx).get().render(single())

        then:
        1 * ctx.containers() >> []
        3 * ctx.asTypeElement { it.type.is(type) } >> Optional.of(declaration)
        3 * declaration.qualifiedName >> declared
        3 * declared.toString() >> 'java.util.Map'
        0 * _

        expect:
        code.toString() == 'java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(s))'
    }

    def 'a copy of a #name with a diamond takes its type from the place'() {
        TypeElement declaration = Mock()
        Name declared = Mock()

        when:
        def copy = ContainerCopies.copyCode(demanded, demanded, demanded, ctx).get()

        then:
        1 * ctx.containers() >> []
        1 * ctx.asTypeElement { it.type.is(type) } >> Optional.of(declaration)
        1 * declaration.qualifiedName >> declared
        1 * declared.toString() >> name
        0 * _

        expect:
        copy.form() == Codegen.Form.INFERRED

        where:
        name << ['java.util.Collection', 'java.util.Map']
    }

    def 'a map in a wrapper names its type arguments, so it has the type of the target'() {
        TypeElement declaration = Mock()
        Name declared = Mock()
        def target = demanded.withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def copy = ContainerCopies.copyCode(target, target, target, ctx).get()

        then:
        1 * ctx.containers() >> []
        2 * ctx.asTypeElement { it.type.is(type) } >> Optional.of(declaration)
        2 * declaration.qualifiedName >> declared
        2 * declared.toString() >> 'java.util.Map'
        0 * _

        expect:
        copy.form() == Codegen.Form.EXPRESSION
    }

    private static CodeContext single() {
        [value: { -> CodeBlock.of('s') }] as CodeContext
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
