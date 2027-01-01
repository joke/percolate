package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.spi.type.Modifiability
import java.util.function.UnaryOperator
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/** {@link MapMapping}: each entry of a map into another map. */
@Tag('unit')
class MapMappingSpec extends Specification {

    ResolveCtx ctx = Mock()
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
        1 * ctx.asSuper(sourceType, 'java.util.Map') >> (isMap ? Optional.of(supertype) : Optional.empty())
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
        1 * ctx.kind(TypeUse.nonNull(keyMirror)) >> TypeKind.DECLARED
        1 * ctx.asTypeElement(targetType) >> Optional.of(element)
        1 * element.qualifiedName >> name
        1 * name.toString() >> 'p.Own'
        1 * element.kind >> javax.lang.model.element.ElementKind.INTERFACE
        1 * ctx.kind(TypeUse.nonNull(otherKey)) >> TypeKind.DECLARED
        1 * ctx.kind(targetType.arguments[1]) >> TypeKind.DECLARED
        0 * _

        expect:
        answer instanceof Refusal
        answer.subject == Subjects.none()
        answer.reason.apply(null).get().startsWith("percolate cannot create ${targetType.text()}: ")
        answer.correction.apply(null).get().endsWith(
                "Add a method such as '${targetType.text()} convert(${from.text()} source)'")
    }

    def 'the refusal of a target with a wildcard names the type argument as a second way'() {
        def from = TypeUse.nonNull(sourceMirror, key, value)

        when:
        def refusal = strategy.refusal(from, targetType, ctx)

        then:
        1 * ctx.kind(TypeUse.nonNull(otherKey)) >> TypeKind.WILDCARD
        0 * _

        expect:
        refusal.correction.apply(null).get().endsWith(', or write a type argument in place of each wildcard')
    }

    def 'a class that can be created gives a rule with the key and the value'() {
        TypeElement element = Mock()
        Name name = Mock()
        TypeMirror erasure = Mock()
        def from = TypeUse.nonNull(sourceMirror, key, value)
        MapMapping subject = Spy()
        def target = new MapMapping.Result(targetType, targetType.arguments[0], targetType.arguments[1])
        def rule = Rule.of(Rule.Kind.USE, 'x', 1, { null } as io.github.joke.percolate.spi.code.Codegen)
        UnaryOperator<CodeBlock> finished = { it }

        when:
        def answer = subject.answer(from, targetType, from, ctx)

        then:
        1 * ctx.kind(TypeUse.nonNull(keyMirror)) >> TypeKind.DECLARED
        1 * ctx.asTypeElement(targetType) >> Optional.of(element)
        1 * element.qualifiedName >> name
        1 * name.toString() >> 'java.util.EnumMap'
        1 * ctx.isEnum(TypeUse.nonNull(keyMirror)) >> true
        1 * ctx.erasure(TypeUse.nonNull(keyMirror)) >> TypeUse.nonNull(erasure)
        1 * erasure.accept({ it != null }, null) >> ClassName.get('p', 'Color')
        1 * subject.targetContent(targetType, from, ctx) >> target
        1 * subject.finish(targetType, ctx) >> finished
        1 * subject.rule(from, target, { it.className == 'java.util.EnumMap' }, finished, ctx) >> rule
        1 * subject._
        0 * _

        expect:
        answer.is(rule)
    }

    def 'the rule has the source and a premise for the key and for the value'() {
        def from = TypeUse.nonNull(sourceMirror, key, value)
        def target = new MapMapping.Result(targetType, targetType.arguments[0], targetType.arguments[1])
        def created = new MapCreation.Created('p.Own', CodeBlock.of('Own::new'))
        UnaryOperator<CodeBlock> finished = { it }

        when:
        def rule = strategy.rule(from, target, created, finished, ctx)

        then:
        1 * ctx.kind(TypeUse.nonNull(keyMirror)) >> TypeKind.DECLARED
        1 * ctx.kind(value) >> TypeKind.DECLARED
        0 * _

        expect:
        verifyAll(rule) {
            kind == Rule.Kind.EACH
            label == 'entries'
            weight == Weights.STEP
            codegen instanceof MapEntries
            codegen.result.is(targetMirror)
            codegen.supplier == created.supplier
            codegen.finished.is(finished)
            premises == [
                    Premise.source(from),
                    Premise.each('key', key, targetType.arguments[0]),
                    Premise.each('value', value, targetType.arguments[1])]
            warnings.empty
        }
    }

    def 'the rule warns about the content that the created class refuses'() {
        def from = TypeUse.nonNull(sourceMirror, key, value)
        def target = new MapMapping.Result(targetType, TypeUse.nullable(otherKey), TypeUse.nullable(otherValue))
        def created = new MapCreation.Created('java.util.concurrent.ConcurrentHashMap', CodeBlock.of('x'))
        UnaryOperator<CodeBlock> finished = { it }

        when:
        def rule = strategy.rule(from, target, created, finished, ctx)

        then:
        1 * ctx.kind(TypeUse.nonNull(keyMirror)) >> TypeKind.DECLARED
        1 * ctx.kind(value) >> TypeKind.DECLARED
        0 * _

        expect:
        rule.warnings.size() == 2
    }

    def 'the created type has the parts of the key and of the value'() {
        when:
        def result = strategy.targetContent(targetType, sourceType, ctx)

        then:
        1 * ctx.kind(TypeUse.nonNull(otherKey)) >> TypeKind.DECLARED
        1 * ctx.kind(targetType.arguments[1]) >> TypeKind.DECLARED
        1 * ctx.kind(TypeUse.nonNull(keyMirror)) >> TypeKind.DECLARED
        1 * ctx.kind(value) >> TypeKind.DECLARED
        0 * _

        expect:
        result == new MapMapping.Result(targetType, sourceType.arguments[0], sourceType.arguments[1])
    }

    def 'the collected map of an unmarked target is the result as it is'() {
        when:
        def code = strategy.finish(targetType, ctx).apply(CodeBlock.of('m'))

        then:
        0 * _

        expect:
        code == CodeBlock.of('m')
    }

    def 'the collected map of a marked target gets its wrapper'() {
        TypeElement declaration = Mock()
        Name name = Mock()
        def target = targetType.withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def code = strategy.finish(target, ctx).apply(CodeBlock.of('m'))

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(declaration)
        1 * declaration.qualifiedName >> name
        1 * name.toString() >> 'java.util.Map'
        1 * ctx.kind(TypeUse.nonNull(otherKey)) >> TypeKind.DECLARED
        1 * ctx.kind(targetType.arguments[1]) >> TypeKind.DECLARED
        1 * otherKey.accept({ it != null }, null) >> ClassName.get('p', 'K')
        1 * otherValue.accept({ it != null }, null) >> ClassName.get('p', 'V')
        0 * _

        expect:
        code.toString() == 'java.util.Collections.<p.K, p.V>unmodifiableMap(m)'
    }
}
