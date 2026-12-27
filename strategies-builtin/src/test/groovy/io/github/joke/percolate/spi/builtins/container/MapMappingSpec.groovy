package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.WildcardType

/** {@link MapMapping}: each entry of a map into another map. */
@Tag('unit')
class MapMappingSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement map = Mock()
    TypeElement object = Mock()
    TypeMirror sourceMirror = Mock(name: 'source')
    TypeMirror targetMirror = Mock(name: 'target')
    TypeMirror keyMirror = Mock(name: 'key')
    TypeMirror valueMirror = Mock(name: 'value')
    TypeMirror otherKey = Mock(name: 'otherKey')
    TypeMirror otherValue = Mock(name: 'otherValue')
    TypeMirror objectMirror = Mock(name: 'object')

    @Subject
    MapMapping strategy = new MapMapping()

    def key = TypeUse.nonNull(keyMirror)
    def value = TypeUse.nullable(valueMirror)
    def sourceType = TypeUse.nonNull(sourceMirror, key, value)
    def targetType = TypeUse.nonNull(targetMirror, TypeUse.nonNull(otherKey), TypeUse.nullable(otherValue))

    def 'two maps give the answer for their uses of Map'() {
        MapMapping subject = Spy()
        def from = TypeUse.nonNull(Mock(TypeMirror, name: 'from'), key, value)
        def to = TypeUse.nonNull(Mock(TypeMirror, name: 'to'), key, value)
        def answer = Refusal.of(Subjects.none(), 'answer')

        when:
        def rules = subject.rules(
                Goals.demanding(TypeUse.nullable(targetMirror, targetType.arguments[0], targetType.arguments[1]), sourceType),
                ctx).toList()

        then:
        1 * subject.asMap(sourceType, ctx) >> Optional.of(from)
        1 * subject.asMap(targetType, ctx) >> Optional.of(to)
        1 * subject.answer(from, targetType, to, ctx) >> answer
        1 * subject._
        0 * _

        expect:
        rules == [answer]
    }

    def 'no answer #name'() {
        MapMapping subject = Spy()

        when:
        def rules = subject.rules(Goals.demanding(targetType, given ? sourceType : null), ctx).toList()

        then:
        (given ? 1 : 0) * subject.asMap(sourceType, ctx) >> from
        (from.present ? 1 : 0) * subject.asMap(targetType, ctx) >> Optional.empty()
        1 * subject._
        0 * _

        expect:
        rules.empty

        where:
        name                     | given | from
        'without a source'       | false | Optional.empty()
        'for a source no map'    | true  | Optional.empty()
        'for a target no map'    | true  | Optional.of(TypeUse.nonNull(Stub(TypeMirror)))
    }

    def 'the use of Map of a type: #name'() {
        def supertype = new TypeUse(targetMirror, targetType.nullness, arguments ? targetType.arguments : [])

        when:
        def found = strategy.asMap(sourceType, ctx)

        then:
        1 * ctx.typeElementNamed('java.util.Map') >> map
        1 * ctx.asSuper(sourceType, map) >> (isMap ? Optional.of(supertype) : Optional.empty())
        0 * _

        expect:
        found.present == expected

        where:
        name           | isMap | arguments | expected
        'a subtype'    | true  | true      | true
        'a raw map'    | true  | false     | false
        'no map'       | false | true      | false
    }

    def 'a class without a way to create it is refused with the method that solves it'() {
        TypeElement element = Mock()
        Name name = Mock()
        def from = TypeUse.nonNull(sourceMirror, key, value)

        when:
        def answer = strategy.answer(from, targetType, from, ctx)

        then:
        1 * ctx.kind(keyMirror) >> TypeKind.DECLARED
        1 * ctx.asTypeElement(targetMirror) >> Optional.of(element)
        1 * element.qualifiedName >> name
        1 * name.toString() >> 'p.Own'
        1 * element.kind >> javax.lang.model.element.ElementKind.INTERFACE
        1 * ctx.kind(otherKey) >> TypeKind.DECLARED
        1 * ctx.kind(otherValue) >> TypeKind.DECLARED
        0 * _

        expect:
        answer instanceof Refusal
        answer.subject == Subjects.none()
        answer.text.apply(null).get().startsWith("percolate cannot create ${targetType.text()}: ")
        answer.text.apply(null).get().endsWith(
                "Add a method such as '${targetType.text()} convert(${from.text()} source)'")
    }

    def 'the refusal of a target with a wildcard names the type argument as a second way'() {
        def from = TypeUse.nonNull(sourceMirror, key, value)

        when:
        def refusal = strategy.refusal(from, targetType, ctx)

        then:
        1 * ctx.kind(otherKey) >> TypeKind.WILDCARD
        0 * _

        expect:
        refusal.text.apply(null).get().endsWith(', or write a type argument in place of each wildcard')
    }

    def 'a class that can be created gives a rule with the key and the value'() {
        TypeElement element = Mock()
        Name name = Mock()
        TypeMirror erasure = Mock()
        def from = TypeUse.nonNull(sourceMirror, key, value)
        MapMapping subject = Spy()
        def target = new MapMapping.Result(targetMirror, targetType.arguments[0], targetType.arguments[1])
        def rule = Rule.of(Rule.Kind.USE, 'x', 1, { null } as io.github.joke.percolate.spi.OperationCodegen)

        when:
        def answer = subject.answer(from, targetType, from, ctx)

        then:
        1 * subject.targetContent(key, ctx) >> targetType.arguments[0]
        1 * ctx.asTypeElement(targetMirror) >> Optional.of(element)
        1 * element.qualifiedName >> name
        1 * name.toString() >> 'java.util.EnumMap'
        1 * ctx.isEnum(otherKey) >> true
        1 * ctx.erasure(otherKey) >> erasure
        1 * erasure.accept({ it != null }, null) >> ClassName.get('p', 'Color')
        1 * subject.targetContent(targetType, from, ctx) >> target
        1 * subject.rule(from, target, { it.className == 'java.util.EnumMap' }, ctx) >> rule
        1 * subject._
        0 * _

        expect:
        answer.is(rule)
    }

    def 'the rule has the source and a premise for the key and for the value'() {
        def from = TypeUse.nonNull(sourceMirror, key, value)
        def target = new MapMapping.Result(targetMirror, targetType.arguments[0], targetType.arguments[1])
        def created = new MapCreation.Created('p.Own', CodeBlock.of('Own::new'))

        when:
        def rule = strategy.rule(from, target, created, ctx)

        then:
        1 * ctx.kind(keyMirror) >> TypeKind.DECLARED
        1 * ctx.kind(valueMirror) >> TypeKind.DECLARED
        0 * _

        expect:
        verifyAll(rule) {
            kind == Rule.Kind.EACH
            label == 'entries'
            weight == Weights.STEP
            codegen instanceof MapEntries
            codegen.result.is(targetMirror)
            codegen.supplier == created.supplier
            premises == [
                    Premise.source(from),
                    Premise.each('key', key, targetType.arguments[0]),
                    Premise.each('value', value, targetType.arguments[1])]
            warnings.empty
        }
    }

    def 'the rule warns about the content that the created class refuses'() {
        def from = TypeUse.nonNull(sourceMirror, key, value)
        def target = new MapMapping.Result(targetMirror, TypeUse.nullable(otherKey), TypeUse.nullable(otherValue))
        def created = new MapCreation.Created('java.util.concurrent.ConcurrentHashMap', CodeBlock.of('x'))

        when:
        def rule = strategy.rule(from, target, created, ctx)

        then:
        1 * ctx.kind(keyMirror) >> TypeKind.DECLARED
        1 * ctx.kind(valueMirror) >> TypeKind.DECLARED
        0 * _

        expect:
        rule.warnings.size() == 2
    }

    def 'the created type has the parts of the key and of the value'() {
        MapMapping subject = Spy()

        when:
        def result = subject.targetContent(targetType, sourceType, ctx)

        then:
        1 * subject.writable(targetType, ctx) >> targetMirror
        1 * subject.targetContent(key, ctx) >> targetType.arguments[0]
        1 * subject.targetContent(value, ctx) >> targetType.arguments[1]
        1 * subject._
        0 * _

        expect:
        result == new MapMapping.Result(targetMirror, targetType.arguments[0], targetType.arguments[1])
    }

    def 'a type without a wildcard is written as it is'() {
        MapMapping subject = Spy()

        when:
        def written = subject.writable(targetType, ctx)

        then:
        1 * subject.isWildcard(targetType.arguments[0], ctx) >> false
        1 * subject.isWildcard(targetType.arguments[1], ctx) >> false
        1 * subject._
        0 * _

        expect:
        written.is(targetMirror)
    }

    def 'a type with a wildcard is written with the bounds'() {
        MapMapping subject = Spy()
        TypeElement element = Mock()
        TypeMirror declared = Mock()

        when:
        def written = subject.writable(targetType, ctx)

        then:
        1 * subject.isWildcard(targetType.arguments[0], ctx) >> true
        1 * subject.targetContent(targetType.arguments[0], ctx) >> key
        1 * subject.targetContent(targetType.arguments[1], ctx) >> value
        1 * ctx.asTypeElement(targetMirror) >> Optional.of(element)
        1 * ctx.declaredType(element, keyMirror, valueMirror) >> declared
        1 * subject._
        0 * _

        expect:
        written.is(declared)
    }

    def 'a wildcard is known by its kind: #kind'() {
        when:
        def found = strategy.isWildcard(key, ctx)

        then:
        1 * ctx.kind(keyMirror) >> kind
        0 * _

        expect:
        found == expected

        where:
        kind              | expected
        TypeKind.WILDCARD | true
        TypeKind.DECLARED | false
    }

    def 'a part that is no wildcard is read and written as it is'() {
        when:
        def read = strategy.sourceContent(key, ctx)
        def written = strategy.targetContent(key, ctx)

        then:
        2 * ctx.kind(keyMirror) >> TypeKind.DECLARED
        0 * _

        expect:
        read.is(key)
        written.is(key)
    }

    def 'an upper bound is what a wildcard of the source gives'() {
        WildcardType wildcard = Mock()
        def use = TypeUse.nonNull(wildcard, key)

        when:
        def read = strategy.sourceContent(use, ctx)

        then:
        1 * ctx.kind(wildcard) >> TypeKind.WILDCARD
        1 * wildcard.extendsBound >> keyMirror
        0 * _

        expect:
        read.is(key)
    }

    def 'a wildcard of the source without an upper bound gives an Object'() {
        WildcardType wildcard = Mock()
        def use = TypeUse.nullable(wildcard, key)

        when:
        def read = strategy.sourceContent(use, ctx)

        then:
        1 * ctx.kind(wildcard) >> TypeKind.WILDCARD
        1 * wildcard.extendsBound >> null
        1 * ctx.typeElementNamed('java.lang.Object') >> object
        1 * object.asType() >> objectMirror
        0 * _

        expect:
        read == TypeUse.nullable(objectMirror)
    }

    def 'a wildcard of the target takes its bound, or else an Object'() {
        WildcardType wildcard = Mock()

        when:
        def bounded = strategy.targetContent(TypeUse.nonNull(wildcard, key), ctx)
        def unbounded = strategy.targetContent(TypeUse.nonNull(wildcard), ctx)

        then:
        2 * ctx.kind(wildcard) >> TypeKind.WILDCARD
        1 * ctx.typeElementNamed('java.lang.Object') >> object
        1 * object.asType() >> objectMirror
        0 * _

        expect:
        bounded.is(key)
        unbounded == TypeUse.nonNull(objectMirror)
    }
}
