package io.github.joke.percolate.builtins.temporal

import io.github.joke.percolate.builtins.test.Steps
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.Labels
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * {@link LegacyTemporalFormat} unit-tested mock-only: {@code @Map(format = …)} for {@code java.util.Date}/
 * {@code java.sql.Timestamp}, always a fresh per-call {@code SimpleDateFormat} — never a shared member (it is not
 * thread-safe).
 */
@Tag('unit')
class LegacyTemporalFormatSpec extends Specification {

    ResolveCtx ctx = Mock()
    LegacyTemporalFormat legacyTemporalFormat = new LegacyTemporalFormat()

    TypeMirror stringType = Mock()
    TypeMirror dateType = Mock()
    TypeMirror timestampType = Mock()

    TypeElement stringElement = Mock()
    TypeElement dateElement = Mock()
    TypeElement timestampElement = Mock()

    static CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as CodeContext
    }

    def 'formatting to String has one step from a Date, which also reads a Timestamp: no member requested'() {
        when:
        def specs = Steps.of(legacyTemporalFormat.conversions(Goals.withFormat(dateType, 'yyyy-MM-dd'), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('d'))).toString()

        then:
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.lang.String') >> true
        1 * ctx.typeNamed('java.util.Date') >> Optional.of(TypeUse.nonNull(dateType))
        2 * dateType.kind >> TypeKind.ERROR
        0 * _

        expect:
        specs.size() == 1
        specs[0].memberRequests.empty
        specs[0].consumed*.key == ['format']
        !specs[0].partial
        specs[0].kind == Rule.Kind.CONVERT
        specs[0].weight == Weights.STEP
        specs[0].premises*.type*.type == [dateType]
        specs[0].label == "${dateType}${Labels.ARROW}${dateType}"
        rendered == 'new java.text.SimpleDateFormat("yyyy-MM-dd").format(d)'
    }

    def 'parsing String into Date wraps the checked ParseException, no member requested'() {
        when:
        def specs = Steps.of(legacyTemporalFormat.conversions(Goals.withFormat(dateType, 'yyyy-MM-dd', null, Nullability.NULLABLE), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('s'))).toString()

        then:
        1 * ctx.isType(TypeUse.nullable(dateType), 'java.lang.String') >> false
        1 * ctx.isType(TypeUse.nullable(dateType), 'java.util.Date') >> true
        1 * ctx.typeNamed('java.lang.String') >> Optional.of(TypeUse.nonNull(stringType))
        1 * stringType.kind
        1 * dateType.kind
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        !spec.partial
        spec.memberRequests.empty
        spec.consumed*.key == ['format']
        spec.premises[0].type.type.is(stringType)
        spec.weight == Weights.STEP
        spec.label == "${stringType}${Labels.ARROW}${dateType}"
        rendered == parseAsDateExpr('yyyy-MM-dd', 's')
    }

    def 'parsing String into Timestamp wraps the parsed Date in a new Timestamp'() {
        when:
        def specs = Steps.of(legacyTemporalFormat.conversions(Goals.withFormat(timestampType, 'yyyy-MM-dd'), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('s'))).toString()

        then:
        1 * ctx.isType(TypeUse.nonNull(timestampType), 'java.lang.String') >> false
        1 * ctx.isType(TypeUse.nonNull(timestampType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(timestampType), 'java.sql.Timestamp') >> true
        1 * ctx.typeNamed('java.lang.String') >> Optional.of(TypeUse.nonNull(stringType))
        1 * stringType.kind
        1 * timestampType.kind
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises[0].type.type.is(stringType)
        !specs[0].partial
        rendered == "new java.sql.Timestamp(${parseAsDateExpr('yyyy-MM-dd', 's')}.getTime())"
    }

    def 'a demand with no format directive is not matched'() {
        when:
        def specs = Steps.of(legacyTemporalFormat.conversions(Goals.forTarget(dateType), ctx))

        then:
        0 * _

        expect:
        specs.empty
    }

    def '@Map(format) on a non-legacy-temporal, non-String target is not matched (nothing to consume it)'() {
        TypeMirror intType = Mock()

        when:
        def specs = Steps.of(legacyTemporalFormat.conversions(Goals.withFormat(intType, 'yyyy-MM-dd'), ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.lang.String') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.sql.Timestamp') >> false
        0 * _

        expect:
        specs.empty
    }

    def 'formatStep returns empty when the legacy source type is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(legacyTemporalFormat.formatStep('java.util.Date', TypeUse.nonNull(stringType), 'p', formatInput(), freshCtx))

        then:
        1 * freshCtx.typeNamed('java.util.Date') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'legacyTargetKind is false for Date, true for Timestamp, empty otherwise'() {
        TypeMirror otherType = Mock()

        when:
        def dateKind = legacyTemporalFormat.legacyTargetKind(TypeUse.nonNull(dateType), ctx)
        def timestampKind = legacyTemporalFormat.legacyTargetKind(TypeUse.nonNull(timestampType), ctx)
        def otherKind = legacyTemporalFormat.legacyTargetKind(TypeUse.nonNull(otherType), ctx)

        then:
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.util.Date') >> true
        1 * ctx.isType(TypeUse.nonNull(timestampType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(timestampType), 'java.sql.Timestamp') >> true
        1 * ctx.isType(TypeUse.nonNull(otherType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(otherType), 'java.sql.Timestamp') >> false
        0 * _

        expect:
        dateKind == Optional.of(false)
        timestampKind == Optional.of(true)
        otherKind.empty
    }

    def 'parseStep returns empty when the target is neither Date nor Timestamp'() {
        TypeMirror otherType = Mock()

        when:
        def step = Steps.unwrap(legacyTemporalFormat.parseStep(TypeUse.nonNull(otherType), 'p', formatInput(), ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(otherType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(otherType), 'java.sql.Timestamp') >> false
        0 * _

        expect:
        step.empty
    }

    def 'parseStep returns empty when String itself is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(legacyTemporalFormat.parseStep(TypeUse.nonNull(dateType), 'p', formatInput(), freshCtx))

        then:
        1 * freshCtx.isType(TypeUse.nonNull(dateType), 'java.util.Date') >> true
        1 * freshCtx.typeNamed('java.lang.String') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'dateParseCodegen renders a fresh SimpleDateFormat parse, wrapping the checked exception'() {
        when:
        def rendered = legacyTemporalFormat.dateParseCodegen('yyyy-MM-dd').render(singleInput(CodeBlock.of('s'))).toString()

        then:
        0 * _

        expect:
        rendered == parseAsDateExpr('yyyy-MM-dd', 's')
    }

    def 'timestampParseCodegen wraps a parsed Date in a new Timestamp'() {
        when:
        def rendered = legacyTemporalFormat.timestampParseCodegen('yyyy-MM-dd').render(singleInput(CodeBlock.of('s'))).toString()

        then:
        0 * _

        expect:
        rendered == "new java.sql.Timestamp(${parseAsDateExpr('yyyy-MM-dd', 's')}.getTime())"
    }

    def 'parseAsDate builds the checked-exception-wrapping supplier both parse codegens share'() {
        when:
        def rendered = legacyTemporalFormat.parseAsDate('dd.MM.yyyy', CodeBlock.of('raw')).toString()

        then:
        0 * _

        expect:
        rendered == parseAsDateExpr('dd.MM.yyyy', 'raw')
    }

    def 'a pattern that SimpleDateFormat does not take is refused for a text and for a legacy target: #toText'() {
        when:
        def answers = Steps.of(legacyTemporalFormat.refusal(TypeUse.nonNull(dateType), toText, formatInput(), 'wrong', ctx))

        then:
        asked * ctx.isType(TypeUse.nonNull(dateType), 'java.util.Date') >> true
        0 * _

        expect:
        answers.size() == 1
        answers[0] instanceof Refusal

        where:
        toText | asked
        true   | 0
        false  | 1
    }

    def 'a wrong pattern is no concern of a target that no format reaches'() {
        TypeMirror intType = Mock()

        when:
        def answers = Steps.of(legacyTemporalFormat.refusal(TypeUse.nonNull(intType), false, formatInput(), 'wrong', ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.sql.Timestamp') >> false
        0 * _

        expect:
        answers.empty
    }

    def 'a source of java.time is not formatted by way of a Date: #name'() {
        TypeMirror sourceType = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(dateType), TypeUse.nonNull(sourceType))

        when:
        def javaTime = legacyTemporalFormat.isJavaTime(goal, ctx)

        then:
        1 * ctx.qualifiedName(TypeUse.nonNull(sourceType)) >> name
        0 * _

        expect:
        javaTime == expected

        where:
        name              | expected
        'java.time.Instant' | true
        'java.util.Date'  | false
    }

    def 'a text goal of a java.time source gets no rule'() {
        TypeMirror sourceType = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(dateType), TypeUse.nonNull(sourceType))

        when:
        def rules = Steps.of(legacyTemporalFormat.formats(goal, 'HH', formatInput(), true, ctx))

        then:
        1 * ctx.qualifiedName(TypeUse.nonNull(sourceType)) >> 'java.time.LocalDate'
        0 * _

        expect:
        rules.empty
    }

    def 'a wrong pattern gives the reason at the format, and no rule'() {
        TypeMirror textType = Mock()

        when:
        def answers = Steps.of(legacyTemporalFormat.conversions(Goals.withFormat(textType, 'b'), ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(textType), 'java.lang.String') >> true
        0 * _

        expect:
        answers.size() == 1
        answers[0] instanceof Refusal
        answers[0].subject.is(Subjects.none())
        answers[0].reason.apply(null).get().startsWith('format "b" is not a pattern of ')
    }

    private static String parseAsDateExpr(final String pattern, final String source) {
        '((java.util.function.Supplier<java.util.Date>) () -> { try { return new java.text.SimpleDateFormat' +
                "(\"${pattern}\").parse(${source}); } catch (java.text.ParseException e) " +
                '{ throw new java.lang.RuntimeException(e); } }).get()'
    }

    private static DirectiveInput formatInput() {
        DirectiveInput.scalar('format', 'p', Subjects.none())
    }
}
