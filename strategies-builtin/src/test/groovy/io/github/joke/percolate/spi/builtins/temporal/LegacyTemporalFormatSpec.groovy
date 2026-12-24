package io.github.joke.percolate.spi.builtins.temporal

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.Labels
import io.github.joke.percolate.spi.builtins.test.Demands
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
        def specs = legacyTemporalFormat.expand(Demands.withFormat(dateType, 'yyyy-MM-dd'), ctx)*.spec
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
        specs.every { it.weight == Weights.STEP }
        specs.every { it.output.type.is(dateType) && it.output.nullness == Nullability.NON_NULL }
        specs*.ports*.get(0)*.use*.type == [dateType, timestampType]
        specs[0].label == "${dateType}${Labels.ARROW}${dateType}"
        specs[1].label == "${timestampType}${Labels.ARROW}${dateType}"
        firstRender == 'new java.text.SimpleDateFormat("yyyy-MM-dd").format(d)'
        secondRender == 'new java.text.SimpleDateFormat("yyyy-MM-dd").format(t)'
    }

    def 'parsing String into Date wraps the checked ParseException, no member requested'() {
        when:
        def specs = legacyTemporalFormat.expand(Demands.withFormat(dateType, 'yyyy-MM-dd', null, Nullability.NULLABLE), ctx)*.spec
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
        spec.ports[0].use.type.is(stringType)
        spec.output.type.is(dateType)
        spec.weight == Weights.STEP
        spec.output.nullness == Nullability.NON_NULL
        spec.label == "${stringType}${Labels.ARROW}${dateType}"
        rendered == parseAsDateExpr('yyyy-MM-dd', 's')
    }

    def 'parsing String into Timestamp wraps the parsed Date in a new Timestamp'() {
        when:
        def specs = legacyTemporalFormat.expand(Demands.withFormat(timestampType, 'yyyy-MM-dd'), ctx)*.spec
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
        specs[0].output.type.is(timestampType)
        specs[0].ports[0].use.type.is(stringType)
        !specs[0].partial
        rendered == "new java.sql.Timestamp(${parseAsDateExpr('yyyy-MM-dd', 's')}.getTime())"
    }

    def 'a demand with no format directive is not matched'() {
        when:
        def specs = legacyTemporalFormat.expand(Demands.forTarget(dateType), ctx).toList()

        then:
        0 * _

        expect:
        specs.empty
    }

    def '@Map(format) on a non-legacy-temporal, non-String target is not matched (nothing to consume it)'() {
        TypeMirror intType = Mock()

        when:
        def specs = legacyTemporalFormat.expand(Demands.withFormat(intType, 'yyyy-MM-dd'), ctx).toList()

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

    private static String parseAsDateExpr(final String pattern, final String source) {
        '((java.util.function.Supplier<java.util.Date>) () -> { try { return new java.text.SimpleDateFormat' +
                "(\"${pattern}\").parse(${source}); } catch (java.text.ParseException e) " +
                '{ throw new java.lang.RuntimeException(e); } }).get()'
    }

    private static DirectiveInput formatInput() {
        DirectiveInput.scalar('format', 'p', Subjects.none())
    }
}
