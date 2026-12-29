package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.ResolveCtx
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

    def 'the content of an Optional is never null, but its functions take a nullable value'() {
        expect:
        optional.typeNames() == ['java.util.Optional'] as Set
        optional.contentNullness() == Nullability.NULLABLE
    }

    def 'it is the container of java.util.Optional'() {
        expect:
        optional.typeName() == 'java.util.Optional'
    }

    def 'its code wraps, reads and maps the value'() {
        def o = CodeBlock.of('o')

        expect:
        optional.wrap(o).toString() == 'java.util.Optional.ofNullable(o)'
        optional.ofNullable(o).toString() == 'java.util.Optional.ofNullable(o)'
        CodeBlock.of('$L\n', optional.valueOrNull(o).get()).toString() == 'o.orElse(null)\n'
        optional.asOptional(o) == Optional.of(o)
        CodeBlock.of('$L\n', optional.map(o, 'v', CodeBlock.of('b'))).toString() == 'o.map(v -> b)\n'
        CodeBlock.of('$L\n', optional.flatMap(o, 'v', CodeBlock.of('b'))).toString() == 'o.flatMap(v -> b)\n'
        CodeBlock.of('$L\n', optional.withDefault(o, CodeBlock.of('d')).get()).toString() ==
                'o.or(() -> java.util.Optional.of(d))\n'
    }
}
