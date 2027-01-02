package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.stages.RecordingNullabilityResolver
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.UNMODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.VIEW

/** The description of the result of a method that percolate can call. */
@Tag('unit')
class CallResultsSpec extends Specification {

    NullabilityResolver nullness = Mock()
    CallParameters parameters = Mock()
    @Subject
    CallResults results = new CallResults(nullness, parameters)

    MapperContext ctx = Mock()
    TypeMirror type = Mock()

    def 'the results of all declarations are combined'() {
        CallResults subject = Spy(constructorArgs: [nullness, parameters])
        def kept = new ResolvedMethod(Mock(ExecutableElement), type, [], [])
        def other = new ResolvedMethod(Mock(ExecutableElement), type, [], [])
        def keptUse = TypeUse.nonNull(type)
        def otherUse = TypeUse.nullable(type)
        def agreed = marked(VIEW)

        when:
        def result = subject.of(ctx, kept, [kept, other])

        then:
        2 * subject.resolved({ it != null }, kept) >> keptUse
        1 * subject.resolved({ it != null }, other) >> otherUse
        1 * subject.agreed(keptUse, [keptUse, otherUse]) >> agreed
        1 * subject._
        0 * _

        expect:
        result.is(agreed)
    }

    def 'a part has the mark that all declarations have, else it is a view: #kept and #other'() {
        CallResults subject = new CallResults(nullness, new CallParameters(null, null, null))
        def declared = marked(MODIFIABLE, marked(kept))

        expect:
        subject.agreed(declared, [declared, marked(MODIFIABLE, marked(other))]).modifiabilities() ==
                [MODIFIABLE, expected]

        where:
        kept         | other        | expected
        MODIFIABLE   | MODIFIABLE   | MODIFIABLE
        UNMODIFIABLE | UNMODIFIABLE | UNMODIFIABLE
        VIEW         | VIEW         | VIEW
        UNMODIFIABLE | MODIFIABLE   | VIEW
        MODIFIABLE   | UNMODIFIABLE | VIEW
        UNMODIFIABLE | VIEW         | VIEW
        VIEW         | UNMODIFIABLE | VIEW
    }

    def 'the result itself has the mark that all declarations have, else no mark: #kept and #other'() {
        CallResults subject = new CallResults(nullness, new CallParameters(null, null, null))

        expect:
        subject.agreed(marked(kept), [marked(kept), marked(other)]).modifiability == expected

        where:
        kept         | other        | expected
        UNMODIFIABLE | UNMODIFIABLE | UNMODIFIABLE
        VIEW         | VIEW         | VIEW
        UNMODIFIABLE | MODIFIABLE   | MODIFIABLE
        MODIFIABLE   | UNMODIFIABLE | MODIFIABLE
        VIEW         | UNMODIFIABLE | MODIFIABLE
    }

    def 'a part at a second depth with different marks is a view'() {
        CallResults subject = new CallResults(nullness, new CallParameters(null, null, null))
        def kept = marked(MODIFIABLE, marked(UNMODIFIABLE, marked(UNMODIFIABLE)))
        def other = marked(MODIFIABLE, marked(UNMODIFIABLE, marked(MODIFIABLE)))

        expect:
        subject.agreed(kept, [kept, other]).modifiabilities() == [MODIFIABLE, UNMODIFIABLE, VIEW]
    }

    def 'a part that a declaration does not write has no mark'() {
        CallResults subject = new CallResults(nullness, new CallParameters(null, null, null))
        def kept = marked(MODIFIABLE, marked(UNMODIFIABLE), marked(MODIFIABLE))

        expect:
        subject.agreed(kept, [kept, marked(MODIFIABLE)]).modifiabilities() == [MODIFIABLE, VIEW, MODIFIABLE]
    }

    def 'the result is read at the declaration, and the class of the declaration is recorded'() {
        def recording = new RecordingNullabilityResolver(nullness, ctx)
        ExecutableElement element = Mock()
        TypeElement declaring = Mock()
        Name name = Mock()
        def method = new ResolvedMethod(element, type, [], [])

        when:
        def result = results.resolved(recording, method)

        then:
        1 * element.enclosingElement >> declaring
        1 * declaring.qualifiedName >> name
        1 * name.toString() >> 'm.Alpha'
        1 * ctx.readClass('m.Alpha')
        1 * nullness.resolve(type, element) >> TypeUse.nullable(type)
        0 * _

        expect:
        result == TypeUse.nullable(type)
    }

    private TypeUse marked(final Modifiability modifiability, final TypeUse... arguments) {
        new TypeUse(type, Nullability.NON_NULL, arguments.toList(), modifiability)
    }
}
