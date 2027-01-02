package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** The description of the result of a method that percolate can call. */
@Tag('unit')
class CallResultsSpec extends Specification {

    NullabilityResolver nullness = Mock()
    @Subject
    CallResults results = new CallResults(nullness)

    MapperContext ctx = Mock()
    TypeMirror type = Mock()

    def 'the result is read at the declaration, and the class of the declaration is recorded'() {
        ExecutableElement element = Mock()
        TypeElement declaring = Mock()
        Name name = Mock()
        def method = new ResolvedMethod(element, type, [], [])

        when:
        def result = results.of(ctx, method)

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
}
