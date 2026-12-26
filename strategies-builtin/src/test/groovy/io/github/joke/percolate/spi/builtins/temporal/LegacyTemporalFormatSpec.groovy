package io.github.joke.percolate.spi.builtins.temporal

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.Labels
import io.github.joke.percolate.spi.builtins.test.Goals
import io.github.joke.percolate.spi.Rule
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

    static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }

    def 'formatting a Date to String uses a fresh, per-call SimpleDateFormat — no member requested'() {
        when:
        def specs = legacyTemporalFormat.rules(Goals.withFormat(dateType, 'yyyy-MM-dd'), ctx).toList()
        def firstRender = specs[0].codegen.render(singleInput(CodeBlock.of('d'))).toString()
        def secondRender = specs[1].codegen.render(singleInput(CodeBlock.of('t'))).toString()

        then: 'exactly the two legacy source types are resolved — no third, unnamed source is attempted'
        1 * ctx.isType(dateType, 'java.lang.String') >> true
        1 * ctx.typeElementNamed('java.util.Date') >> dateElement
        1 * dateElement.asType() >> dateType
        1 * ctx.typeElementNamed('java.sql.Timestamp') >> timestampElement
        1 * timestampElement.asType() >> timestampType
        3 * dateType.kind >> TypeKind.ERROR
        1 * timestampType.kind >> TypeKind.ERROR
        0 * _

        expect:
        specs.size() == 2
        specs.every { it.memberRequests.empty }
        specs.every { it.consumed*.key == ['format'] }
        specs.every { !it.partial }

        and: 'the first candidate renders a fresh SimpleDateFormat().format(...) inline, not a shared field'
        specs.every { it.kind == Rule.Kind.CONVERT }
        specs.every { it.weight == Weights.STEP }
        specs.every { it.premises.size() == 1 }
        specs*.premises*.get(0)*.type*.type == [dateType, timestampType]
        specs[0].label == "${dateType}${Labels.ARROW}${dateType}"
        specs[1].label == "${timestampType}${Labels.ARROW}${dateType}"
        firstRender == 'new java.text.SimpleDateFormat("yyyy-MM-dd").format(d)'
        secondRender == 'new java.text.SimpleDateFormat("yyyy-MM-dd").format(t)'
    }

    def 'parsing String into Date wraps the checked ParseException, no member requested'() {
        when:
        def specs = legacyTemporalFormat.rules(Goals.withFormat(dateType, 'yyyy-MM-dd', null, Nullability.NULLABLE), ctx).toList()
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('s'))).toString()

        then:
        1 * ctx.isType(dateType, 'java.lang.String') >> false
        1 * ctx.isType(dateType, 'java.util.Date') >> true
        1 * ctx.typeElementNamed('java.lang.String') >> stringElement
        1 * stringElement.asType() >> stringType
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
        def specs = legacyTemporalFormat.rules(Goals.withFormat(timestampType, 'yyyy-MM-dd'), ctx).toList()
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('s'))).toString()

        then:
        1 * ctx.isType(timestampType, 'java.lang.String') >> false
        1 * ctx.isType(timestampType, 'java.util.Date') >> false
        1 * ctx.isType(timestampType, 'java.sql.Timestamp') >> true
        1 * ctx.typeElementNamed('java.lang.String') >> stringElement
        1 * stringElement.asType() >> stringType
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
        def specs = legacyTemporalFormat.rules(Goals.forTarget(dateType), ctx).toList()

        then:
        0 * _

        expect:
        specs.empty
    }

    def '@Map(format) on a non-legacy-temporal, non-String target is not matched (nothing to consume it)'() {
        TypeMirror intType = Mock()

        when:
        def specs = legacyTemporalFormat.rules(Goals.withFormat(intType, 'yyyy-MM-dd'), ctx).toList()

        then:
        1 * ctx.isType(intType, 'java.lang.String') >> false
        1 * ctx.isType(intType, 'java.util.Date') >> false
        1 * ctx.isType(intType, 'java.sql.Timestamp') >> false
        0 * _

        expect:
        specs.empty
    }

    def 'formatStep returns empty when the legacy source type is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = legacyTemporalFormat.formatStep('java.util.Date', TypeUse.nonNull(stringType), 'p', formatInput(), freshCtx)

        then:
        1 * freshCtx.typeElementNamed('java.util.Date')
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
        1 * ctx.isType(dateType, 'java.util.Date') >> true
        1 * ctx.isType(timestampType, 'java.util.Date') >> false
        1 * ctx.isType(timestampType, 'java.sql.Timestamp') >> true
        1 * ctx.isType(otherType, 'java.util.Date') >> false
        1 * ctx.isType(otherType, 'java.sql.Timestamp') >> false
        0 * _

        expect:
        dateKind == Optional.of(false)
        timestampKind == Optional.of(true)
        otherKind.empty
    }

    def 'parseStep returns empty when the target is neither Date nor Timestamp'() {
        TypeMirror otherType = Mock()

        when:
        def step = legacyTemporalFormat.parseStep(TypeUse.nonNull(otherType), 'p', formatInput(), ctx)

        then:
        1 * ctx.isType(otherType, 'java.util.Date') >> false
        1 * ctx.isType(otherType, 'java.sql.Timestamp') >> false
        0 * _

        expect:
        step.empty
    }

    def 'parseStep returns empty when String itself is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = legacyTemporalFormat.parseStep(TypeUse.nonNull(dateType), 'p', formatInput(), freshCtx)

        then:
        1 * freshCtx.isType(dateType, 'java.util.Date') >> true
        1 * freshCtx.typeElementNamed('java.lang.String')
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
        def answers = legacyTemporalFormat.refusal(TypeUse.nonNull(dateType), toText, formatInput(), 'wrong', ctx).toList()

        then:
        asked * ctx.isType(dateType, 'java.util.Date') >> true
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
        def answers = legacyTemporalFormat.refusal(TypeUse.nonNull(intType), false, formatInput(), 'wrong', ctx).toList()

        then:
        1 * ctx.isType(intType, 'java.util.Date') >> false
        1 * ctx.isType(intType, 'java.sql.Timestamp') >> false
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
        1 * ctx.qualifiedName(sourceType) >> name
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
        def rules = legacyTemporalFormat.formats(goal, 'HH', formatInput(), true, ctx).toList()

        then:
        1 * ctx.qualifiedName(sourceType) >> 'java.time.LocalDate'
        0 * _

        expect:
        rules.empty
    }

    def 'a wrong pattern gives the reason at the format, and no rule'() {
        TypeMirror textType = Mock()

        when:
        def answers = legacyTemporalFormat.rules(Goals.withFormat(textType, 'b'), ctx).toList()

        then:
        1 * ctx.isType(textType, 'java.lang.String') >> true
        0 * _

        expect:
        answers.size() == 1
        answers[0] instanceof Refusal
        answers[0].subject.is(Subjects.none())
        answers[0].text.apply(null).get().startsWith('format "b" is not a pattern of ')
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
