package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.ReverseDeclaration
import io.github.joke.percolate.spi.directive.UnmappedLevel
import io.github.joke.percolate.spi.directive.UnmappedSide
import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.processor.model.ScopeInputOverride
import io.github.joke.percolate.processor.model.IgnoredPath
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.processor.nullability.NullnessRelation
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.directive.Reversal
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.CallableDeclarations
import io.github.joke.percolate.spi.directive.DirectiveSink
import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.directive.Visibility
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

import javax.lang.model.element.Element
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements
import javax.lang.model.util.Types

/**
 * The declarations of one method, and the one of them that satisfies all.
 */
@Tag('unit')
class SharedSignaturesSpec extends Specification {

    Types types = Mock()
    NullabilityResolver nullness = Mock()
    NullnessRelation relation = Mock()
    Elements elements = Mock()
    GuardedReaders readers = Mock()
    MapperContext ctx = Mock()
    SharedSignatures signatures = Spy(constructorArgs: [types, nullness, relation, elements, readers])

    static DirectiveSinkImpl declaring(final Closure declarations) {
        def sink = new DirectiveSinkImpl()
        declarations(sink)
        sink
    }

    TypeMirror result = Mock()
    TypeMirror parameter = Mock()

    def 'methods with one name and one list of parameter types are one method: #same'() {
        def first = named('map', parameter)
        def second = named(name, parameter)

        when:
        def actual = signatures.isSame(first, second)

        then:
        1 * signatures._
        typeAsked * types.isSameType(parameter, parameter) >> sameType
        0 * _

        expect:
        actual == same

        where:
        name    | sameType | typeAsked | same
        'map'   | true     | 1         | true
        'map'   | false    | 1         | false
        'other' | true     | 0         | false
    }

    def 'a method with a different number of parameters is a different method'() {
        expect:
        !signatures.isSame(named('map', parameter), named('map'))
    }

    def 'the methods are grouped in the order of their first declaration'() {
        def first = method('a')
        def second = method('b')
        def third = method('c')

        when:
        def groups = signatures.groups([first, second, third])

        then:
        1 * signatures.isSame(first, second) >> false
        1 * signatures.isSame(first, third) >> true
        1 * signatures._
        0 * _

        expect:
        groups == [[first, third], [second]]
    }

    def 'of the declarations that satisfy all, the one of the first declaring type is taken'() {
        Element alpha = Mock()
        Element beta = Mock()
        def first = method('a')
        def second = method('b')

        when:
        def chosen = signatures.satisfyingAll([second, first])

        then:
        _ * first.method.enclosingElement >> alpha
        _ * second.method.enclosingElement >> beta
        _ * alpha.toString() >> 'Alpha'
        _ * beta.toString() >> 'Beta'
        1 * signatures.satisfies(first, second) >> true
        1 * signatures.satisfies(first, first) >> true
        1 * signatures._
        0 * _

        expect:
        chosen == Optional.of(first)
    }

    def 'a declaration satisfies itself, and another with a fitting result that takes all and throws less: #expected'() {
        def candidate = method('a')
        def other = method('b')

        when:
        def actual = signatures.satisfies(candidate, other)

        then:
        1 * signatures.hasFittingResult(candidate, other) >> fits
        taken * signatures.takesAllOf(candidate, other) >> takes
        thrown * signatures.throwsNoMoreThan(candidate, other) >> less
        1 * signatures._
        0 * _

        expect:
        actual == expected

        where:
        fits  | taken | takes | thrown | less  | expected
        false | 0     | false | 0      | false | false
        true  | 1     | false | 0      | false | false
        true  | 1     | true  | 1      | false | false
        true  | 1     | true  | 1      | true  | true
    }

    def 'a declaration satisfies itself without a question'() {
        def method = method('a')

        expect:
        signatures.satisfies(method, method)
    }

    def 'the marks of two declarations are equal if each part has the same mark: #name'() {
        def plain = new SharedSignatures(types, nullness, relation, elements, readers)
        def first = new ResolvedMethod(Mock(ExecutableElement), result, [], [])
        def second = new ResolvedMethod(Mock(ExecutableElement), parameter, [], [])
        def mine = list(mark, parts.collect { list(it) } as TypeUse[])
        def theirs = new TypeUse(parameter, Nullability.NON_NULL, otherParts.collect { list(it) }, otherMark)

        when:
        def actual = plain.haveEqualMarks([first, second])

        then:
        1 * nullness.resolve(result, first.method) >> mine
        1 * nullness.resolve(parameter, second.method) >> theirs
        0 * _

        expect:
        actual == expected

        where:
        name                          | mark                        | parts | otherMark | otherParts | expected
        'a mark and no mark'          | Modifiability.UNMODIFIABLE  | []    | Modifiability.MODIFIABLE | [] | false
        'two names of one mark'       | Modifiability.UNMODIFIABLE  | []    | Modifiability.UNMODIFIABLE | [] | true
        'unmodifiable and a view'     | Modifiability.UNMODIFIABLE  | []    | Modifiability.VIEW | [] | false
        'modifiable and no mark'      | Modifiability.MODIFIABLE    | []    | Modifiability.MODIFIABLE | [] | true
        'a mark at a part' |
                Modifiability.MODIFIABLE | [Modifiability.UNMODIFIABLE] |
                Modifiability.MODIFIABLE | [Modifiability.MODIFIABLE] | false
        'two types without a mark' |
                Modifiability.MODIFIABLE | [Modifiability.MODIFIABLE] |
                Modifiability.MODIFIABLE | [] | true
    }

    def 'a mark at a parameter counts'() {
        VariableElement mine = Mock()
        VariableElement theirs = Mock()
        ExecutableElement firstElement = Mock()
        ExecutableElement secondElement = Mock()
        def plain = new SharedSignatures(types, nullness, relation, elements, readers)
        def first = new ResolvedMethod(firstElement, result, [parameter], [])
        def second = new ResolvedMethod(secondElement, result, [parameter], [])

        when:
        def actual = plain.haveEqualMarks([first, second])

        then:
        1 * nullness.resolve(result, firstElement) >> list(Modifiability.UNMODIFIABLE)
        1 * nullness.resolve(result, secondElement) >> list(Modifiability.UNMODIFIABLE)
        1 * firstElement.parameters >> [mine]
        1 * secondElement.parameters >> [theirs]
        1 * nullness.resolve(parameter, mine) >> list(Modifiability.UNMODIFIABLE)
        1 * nullness.resolve(parameter, theirs) >> list(Modifiability.MODIFIABLE)
        0 * _

        expect:
        !actual
    }

    def 'the same mark at the result and at a parameter is different'() {
        VariableElement mine = Mock()
        VariableElement theirs = Mock()
        ExecutableElement firstElement = Mock()
        ExecutableElement secondElement = Mock()
        def plain = new SharedSignatures(types, nullness, relation, elements, readers)
        def first = new ResolvedMethod(firstElement, result, [parameter], [])
        def second = new ResolvedMethod(secondElement, result, [parameter], [])

        when:
        def actual = plain.haveEqualMarks([first, second])

        then:
        1 * nullness.resolve(result, firstElement) >> list(Modifiability.UNMODIFIABLE)
        1 * nullness.resolve(result, secondElement) >> list(Modifiability.MODIFIABLE)
        1 * firstElement.parameters >> [mine]
        1 * secondElement.parameters >> [theirs]
        1 * nullness.resolve(parameter, mine) >> list(Modifiability.MODIFIABLE)
        1 * nullness.resolve(parameter, theirs) >> list(Modifiability.UNMODIFIABLE)
        0 * _

        expect:
        !actual
    }

    def 'the marks of all declarations are equal: #expected'() {
        def first = method('a')
        def second = method('b')

        when:
        def actual = signatures.haveEqualMarks([first, second])

        then:
        1 * signatures.marks(first) >> 'x'
        1 * signatures.marks(second) >> other
        1 * signatures._
        0 * _

        expect:
        actual == expected

        where:
        other | expected
        'x'   | true
        'y'   | false
    }

    def 'the marks of a method are those of its result and of each parameter'() {
        def method = new ResolvedMethod(Mock(ExecutableElement), result, [parameter], [])
        def returned = TypeUse.nonNull(result)
        def taken = TypeUse.nonNull(parameter)

        when:
        def actual = signatures.marks(method)

        then:
        1 * signatures.result(method) >> returned
        1 * signatures.parameter(method, 0) >> taken
        1 * signatures.markTexts('result') { it.is(returned) } >> Stream.of('a')
        1 * signatures.markTexts('parameter 0') { it.is(taken) } >> Stream.of('b')
        1 * signatures._
        0 * _

        expect:
        actual == 'a, b'
    }

    def 'each part that is not modifiable is written with its position'() {
        def use = list(Modifiability.UNMODIFIABLE, list(Modifiability.MODIFIABLE, list(Modifiability.VIEW)))

        when:
        def actual = signatures.markTexts('result', use).toList()

        then:
        1 * signatures.markTexts('result.0') { it.is(use.argument(0)) } >> { callRealMethod() }
        1 * signatures.markTexts('result.0.0') { it.is(use.argument(0).argument(0)) } >> { callRealMethod() }
        1 * signatures._
        0 * _

        expect:
        actual == ['result UNMODIFIABLE', 'result.0.0 VIEW']
    }

    def 'the result fits by type and nullness: #expected'() {
        def candidate = new ResolvedMethod(Mock(ExecutableElement), result, [], [])
        def other = new ResolvedMethod(Mock(ExecutableElement), parameter, [], [])
        def mine = TypeUse.nonNull(result)
        def theirs = TypeUse.nonNull(parameter)

        when:
        def actual = signatures.hasFittingResult(candidate, other)

        then:
        1 * types.isSubtype(result, parameter) >> assignable
        asked * nullness.resolve(result, candidate.method) >> mine
        asked * nullness.resolve(parameter, other.method) >> theirs
        asked * relation.fits(mine, theirs) >> fits
        asked * signatures.result(candidate) >> { callRealMethod() }
        asked * signatures.use(result, candidate) >> { callRealMethod() }
        asked * signatures.result(other) >> { callRealMethod() }
        asked * signatures.use(parameter, other) >> { callRealMethod() }
        1 * signatures._
        0 * _

        expect:
        actual == expected

        where:
        assignable | asked | fits  | expected
        false      | 0     | false | false
        true       | 1     | false | false
        true       | 1     | true  | true
    }

    def 'a declaration takes all values of another if each parameter of the other fits its own'() {
        VariableElement mine = Mock()
        VariableElement theirs = Mock()
        ExecutableElement candidateElement = Mock()
        ExecutableElement otherElement = Mock()
        def candidate = new ResolvedMethod(candidateElement, result, [parameter], [])
        def other = new ResolvedMethod(otherElement, result, [parameter], [])
        def nullable = new TypeUse(parameter, Nullability.NULLABLE, [])
        def nonNull = TypeUse.nonNull(parameter)

        when:
        def actual = signatures.takesAllOf(candidate, other)

        then:
        1 * candidateElement.parameters >> [mine]
        1 * otherElement.parameters >> [theirs]
        1 * nullness.resolve(parameter, theirs) >> nullable
        1 * nullness.resolve(parameter, mine) >> nonNull
        1 * relation.fits(nullable, nonNull) >> false
        1 * signatures.parameter(candidate, 0) >> { callRealMethod() }
        1 * signatures.parameter(other, 0) >> { callRealMethod() }
        1 * signatures._
        0 * _

        expect:
        !actual
    }

    def 'a declaration throws no more if each checked exception is one of the other: #expected'() {
        TypeMirror thrown = Mock()
        TypeMirror declared = Mock()
        def candidate = new ResolvedMethod(Mock(ExecutableElement), result, [], [thrown])
        def other = new ResolvedMethod(Mock(ExecutableElement), result, [], [declared])

        when:
        def actual = signatures.throwsNoMoreThan(candidate, other)

        then:
        1 * signatures.isUnchecked(thrown) >> unchecked
        asked * types.isSubtype(thrown, declared) >> covered
        1 * signatures._
        0 * _

        expect:
        actual == expected

        where:
        unchecked | asked | covered | expected
        true      | 0     | false   | true
        false     | 1     | true    | true
        false     | 1     | false   | false
    }

    def 'runtime exceptions and errors are unchecked: #runtime, #error'() {
        TypeMirror thrown = Mock()
        TypeElement runtimeElement = Mock()
        TypeElement errorElement = Mock()
        TypeMirror runtimeType = Mock()
        TypeMirror errorType = Mock()

        when:
        def actual = signatures.isUnchecked(thrown)

        then:
        1 * elements.getTypeElement('java.lang.RuntimeException') >> runtimeElement
        1 * runtimeElement.asType() >> runtimeType
        1 * types.isSubtype(thrown, runtimeType) >> runtime
        asked * elements.getTypeElement('java.lang.Error') >> errorElement
        asked * errorElement.asType() >> errorType
        asked * types.isSubtype(thrown, errorType) >> error
        1 * signatures._
        0 * _

        expect:
        actual == (runtime || error)

        where:
        runtime | asked | error
        true    | 0     | false
        false   | 1     | true
        false   | 1     | false
    }

    def 'what all declarations declare is equal: #expected'() {
        def first = method('a')
        def second = method('b')

        when:
        def actual = signatures.haveEqualDirectives(ctx, [first, second])

        then:
        1 * signatures.directives(ctx, first) >> 'x'
        1 * signatures.directives(ctx, second) >> other
        1 * signatures._
        0 * _

        expect:
        actual == expected

        where:
        other | expected
        'x'   | true
        'y'   | false
    }

    def 'a declaration without a directive declares nothing'() {
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, result, [], [])

        when:
        def actual = signatures.directives(ctx, method)

        then:
        1 * readers.read(ctx, method) >> new DirectiveSinkImpl()
        1 * readers.callable(ctx, method) >> new CallableDeclarations([], false)
        1 * element.parameters >> []
        1 * signatures.branchTexts([]) >> { callRealMethod() }
        1 * signatures._
        0 * _

        expect:
        actual == ''
    }

    def 'what the readers find is written in a fixed order, with the parameter names'() {
        ExecutableElement element = Mock()
        VariableElement parameter = Mock()
        Name name = Mock()
        Subject subject = Mock()
        def method = new ResolvedMethod(element, result, [], [])

        when:
        def actual = signatures.directives(ctx, method)

        then:
        1 * readers.read(ctx, method) >> declaring { DirectiveSink sink ->
            sink.ignoreTarget(['u'], subject)
            sink.ignoreSource(['v'], subject)
            sink.unmapped(UnmappedSide.TARGET, UnmappedLevel.WARN)
            sink.bind(['t'], ['s'], subject)
            sink.input(['t'], DirectiveInput.scalar('format', 'yy', subject))
        }
        1 * readers.callable(ctx, method) >> new CallableDeclarations(
                [new ScopeInputOverride(parameter, 'tenant', Visibility.INHERITED)], false)
        1 * element.parameters >> [parameter]
        1 * signatures.branchTexts([]) >> { callRealMethod() }
        1 * signatures.bindText { Bind bind -> bind.targetPath == ['t'] } >> 'c'
        1 * signatures.ignoredTargetText { IgnoredPath path -> path.path == ['u'] } >> 'd'
        1 * signatures.ignoredSourceText { IgnoredPath path -> path.path == ['v'] } >> 'e'
        1 * signatures.levelText { Map.Entry entry -> entry.key == UnmappedSide.TARGET } >> 'f'
        1 * signatures.texts { Map.Entry entry -> entry.key == 't' } >> Stream.of('a')
        1 * signatures.parameterText({ ScopeInputOverride override -> override.name == 'tenant' }, [parameter]) >> 'b'
        1 * parameter.simpleName >> name
        1 * name.toString() >> 'source'
        1 * signatures._
        0 * _

        expect:
        actual == '[a, b, c, d, e, f] [source]'
    }

    def 'a level and an ignored source are written without their position'() {
        when:
        def level = signatures.levelText(Map.entry(UnmappedSide.SOURCE, UnmappedLevel.ERROR))
        def ignored = signatures.ignoredSourceText(new IgnoredPath(['p', 'age'], Mock(Subject)))

        then:
        1 * signatures._
        1 * signatures._
        0 * _

        expect:
        level == 'unmapped SOURCE ERROR'
        ignored == 'ignore source [p, age]'
    }

    def 'a bind, an ignored path, an input and a parameter are written without their position'() {
        VariableElement parameter = Mock()
        Subject subject = Mock()
        def structured = DirectiveInput.structured('enum', [target: 'B', source: 'A'], subject)

        when:
        def bind = signatures.bindText(new Bind(['a'], ['b'], subject))
        def ignored = signatures.ignoredTargetText(new IgnoredPath(['c'], subject))
        def inputs = signatures.texts(Map.entry('t', [structured])).toList()
        def override = signatures.parameterText(new ScopeInputOverride(parameter, 'n', Visibility.INHERITED), [parameter])

        then:
        1 * signatures.inputText(structured) >> 'i'
        4 * signatures._
        0 * _

        expect:
        bind == 'bind [a] [b]'
        ignored == 'ignore target [c]'
        inputs == ['input t i']
        override == 'parameter 0 n INHERITED'
    }

    def 'a mapping of equal names is a declaration of its own, written without its position'() {
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, result, [], [])

        when:
        def actual = signatures.directives(ctx, method)

        then:
        1 * readers.read(ctx, method) >> declaring { DirectiveSink sink ->
            sink.bindAll(['t'], ['s'], ['o'], Subjects.none())
        }
        1 * readers.callable(ctx, method) >> new CallableDeclarations([], false)
        1 * element.parameters >> []
        1 * signatures.fillText(new Fill(['t'], ['s'], ['o'], Subjects.none())) >> { callRealMethod() }
        1 * signatures.branchTexts([]) >> { callRealMethod() }
        1 * signatures._
        0 * _

        expect:
        actual == '[bindAll [t] [s] [o]] []'
    }

    def 'the branches are written in the order of their declaration'() {
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, result, [], [])

        when:
        def actual = signatures.directives(ctx, method)

        then:
        1 * readers.read(ctx, method) >> declaring { DirectiveSink sink ->
            sink.branch(DirectiveInput.structured('b', [target: 'T', source: 'Z'], Subjects.none()))
            sink.branch(DirectiveInput.structured('b', [target: 'T', source: 'A'], Subjects.none()))
        }
        1 * readers.callable(ctx, method) >> new CallableDeclarations([], false)
        1 * element.parameters >> []
        1 * signatures.branchTexts { it*.members*.source == ['Z', 'A'] } >> { callRealMethod() }
        1 * signatures.inputText { it.members.source == 'Z' } >> 'z'
        1 * signatures.inputText { it.members.source == 'A' } >> 'a'
        1 * signatures._
        0 * _

        expect:
        actual == '[branch 0 z, branch 1 a] []'
    }

    def 'a rejection is a declaration of its own, written without its position'() {
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, result, [], [])

        when:
        def actual = signatures.directives(ctx, method)

        then:
        1 * readers.read(ctx, method) >> declaring { DirectiveSink sink ->
            sink.reject(Mock(Subject), 'no level')
        }
        1 * readers.callable(ctx, method) >> new CallableDeclarations([], false)
        1 * element.parameters >> []
        1 * signatures.rejectionText { it.message == 'no level' } >> { callRealMethod() }
        1 * signatures.quoted('no level') >> 'q'
        1 * signatures.branchTexts([]) >> { callRealMethod() }
        1 * signatures._
        0 * _

        expect:
        actual == '[reject q] []'
    }

    def 'an input is written with its slot and its statement, without its position'() {
        def input = DirectiveInput.structured('enum', [target: 'B', source: 'A'], Mock(Subject))
                .withSlot('A')
                .withReversal(Optional.of(Reversal.dropped()))

        when:
        def actual = signatures.inputText(input)

        then:
        1 * signatures.reversalText(Reversal.dropped()) >> 'r'
        6 * signatures.quoted { it in ['source', 'target', 'A', 'B', 'enum'] } >> { String text -> text }
        1 * signatures._
        0 * _

        expect:
        actual == 'enum - {source=A, target=B} A r'
    }

    def 'a value is written, and an input without a statement says so'() {
        expect:
        signatures.inputText(DirectiveInput.scalar('format', 'yy', Mock(Subject))) == '"format" "yy" {} "" -'
    }

    def 'a statement is written with its reason, its slot and its replacement: #text'() {
        expect:
        signatures.reversalText(reversal) == text

        where:
        reversal                                                                | text
        Reversal.dropped()                                                      | '(- "" -)'
        Reversal.refused('s', 'no')                                             | '("no" "s" -)'
        Reversal.replacedBy(DirectiveInput.scalar('k', 'v', Subjects.none()))   | '(- "" "k" "v" {} "" -)'
    }

    def 'a text of a reader is quoted: #text'() {
        expect:
        signatures.quoted(text) == quoted

        where:
        text    | quoted
        ''      | '""'
        'a b'   | '"a b"'
        'a"b'   | '"a\\"b"'
        'a\\b'  | '"a\\\\b"'
    }

    def 'two inputs are equal only if they say the same: #name'() {
        expect:
        (signatures.inputText(first) == signatures.inputText(second)) == equal

        where:
        name | first | second | equal
        'the same replacement at another position' |
                option(Reversal.replacedBy(option('b', Mock(Subject))), Mock(Subject)) |
                option(Reversal.replacedBy(option('b', Mock(Subject))), Mock(Subject)) | true
        'both dropped' | option(Reversal.dropped()) | option(Reversal.dropped()) | true
        'different replacements' |
                option(Reversal.replacedBy(option('b'))) | option(Reversal.replacedBy(option('c'))) | false
        'dropped and no statement' |
                option(Reversal.dropped()) | option('a') | false
        'different reasons' |
                option(Reversal.refused('', 'x')) | option(Reversal.refused('', 'y')) | false
        'a different slot' | option('a') | option('a').withSlot('s') | false
        'a replacement with a different statement of its own' |
                option(Reversal.replacedBy(option(Reversal.dropped()))) |
                option(Reversal.replacedBy(option('a'))) | false
    }

    def 'a method that is called only by its name declares it'() {
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, result, [], [])

        when:
        def actual = signatures.directives(ctx, method)

        then:
        1 * readers.read(ctx, method) >> new DirectiveSinkImpl()
        1 * readers.callable(ctx, method) >> new CallableDeclarations([], true)
        1 * element.parameters >> []
        1 * signatures.branchTexts([]) >> { callRealMethod() }
        1 * signatures._
        0 * _

        expect:
        actual == '[onlyByName] []'
    }

    def 'a reverse declaration is written with its name: #name'() {
        expect:
        signatures.reverseText(new ReverseDeclaration(name, Subjects.none())) == text

        where:
        name               | text
        Optional.empty()   | 'reverse '
        Optional.of('to')  | 'reverse to'
    }

    def 'a reverse declaration is a part of what the readers find'() {
        ExecutableElement element = Mock()
        def method = new ResolvedMethod(element, result, [], [])

        when:
        def actual = signatures.directives(ctx, method)

        then:
        1 * readers.read(ctx, method) >> declaring { DirectiveSink sink ->
            sink.reverse(Optional.of('to'), Subjects.none())
        }
        1 * readers.callable(ctx, method) >> new CallableDeclarations([], false)
        1 * element.parameters >> []
        1 * signatures.branchTexts([]) >> { callRealMethod() }
        1 * signatures.reverseText { it.method == Optional.of('to') } >> 'r'
        1 * signatures._
        0 * _

        expect:
        actual == '[r] []'
    }

    private static DirectiveInput option(final String value, final Subject subject = Subjects.none()) {
        DirectiveInput.scalar('format', value, subject)
    }

    private static DirectiveInput option(final Reversal reversal, final Subject subject = Subjects.none()) {
        option('a', subject).withReversal(Optional.of(reversal))
    }

    private TypeUse list(final Modifiability modifiability, final TypeUse... parts) {
        new TypeUse(result, Nullability.NON_NULL, parts.toList(), modifiability)
    }

    private ResolvedMethod method(final String name) {
        ExecutableElement element = Mock(name: name)
        new ResolvedMethod(element, result, [], [])
    }

    private ResolvedMethod named(final String name, final TypeMirror... parameters) {
        Name simple = Stub()
        simple.toString() >> name
        ExecutableElement element = Stub()
        element.simpleName >> simple
        new ResolvedMethod(element, result, parameters.toList(), [])
    }
}
