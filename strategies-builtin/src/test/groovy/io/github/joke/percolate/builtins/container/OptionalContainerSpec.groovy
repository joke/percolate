package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.builtins.test.Rendering
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.code.CodeContext
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link OptionalContainer}: the presence type Optional. */
@Tag('unit')
class OptionalContainerSpec extends Specification {

    TypeMirror type = Mock()

    @Subject
    OptionalContainer optional = new OptionalContainer()

    def 'its functions take a value that can be null'() {
        expect:
        optional.acceptsNull()
    }

    def 'it is the container of java.util.Optional'() {
        expect:
        optional.typeName() == 'java.util.Optional'
    }

    def 'its code wraps, reads and maps the value'() {
        def mapping = Rendering.of('o', Rendering.body('b'))

        expect:
        Rendering.text(optional.wrap(), Rendering.of('o')) == 'java.util.Optional.ofNullable(o)'
        Rendering.text(optional.ofNullable(), Rendering.of('o')) == 'java.util.Optional.ofNullable(o)'
        Rendering.text(optional.valueOrNull().get(), Rendering.of('o')) == 'o.orElse(null)'
        Rendering.text(optional.asOptional().get(), Rendering.of('o')) == 'o'
        Rendering.text(optional.map(), mapping) == 'o.map(v -> b)'
        Rendering.text(optional.flatMap(), mapping) == 'o.flatMap(v -> b)'
        Rendering.text(optional.withDefault({ CodeContext code -> CodeBlock.of('d') } as Codegen).get(), Rendering.of('o')) ==
                'o.or(() -> java.util.Optional.of(d))'
    }
}
