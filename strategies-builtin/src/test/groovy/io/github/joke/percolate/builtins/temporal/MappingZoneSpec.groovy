package io.github.joke.percolate.builtins.temporal

import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link MappingZone}: the zone of a binding, then the processor option, then the system default. */
@Tag('unit')
class MappingZoneSpec extends Specification {

    ResolveCtx ctx = Mock()
    MappingZone mappingZone = new MappingZone()

    def 'declared is the zone input of the binding'() {
        TypeMirror target = Mock()

        when:
        def declared = mappingZone.declared(Goals.withZone(target, 'UTC'))

        then:
        0 * _

        expect:
        declared == Optional.of(zoneInput('UTC'))
    }

    def 'declared is empty for a binding without a zone and for a demand without a directive'() {
        TypeMirror target = Mock()

        when:
        def withoutZone = mappingZone.declared(Goals.withFormat(target, 'yyyy'))
        def withoutDirective = mappingZone.declared(Goals.forTarget(target))

        then:
        0 * _

        expect:
        withoutZone.empty
        withoutDirective.empty
    }

    def 'expression prefers the declared zone and does not read the option'() {
        when:
        def zone = mappingZone.expression(Optional.of(zoneInput('Europe/Berlin')), ctx).toString()

        then:
        0 * _

        expect:
        zone == 'java.time.ZoneId.of("Europe/Berlin")'
    }

    def 'expression without a declared zone is #expected if the option is #option'() {
        when:
        def zone = mappingZone.expression(Optional.empty(), ctx).toString()

        then:
        1 * ctx.option('percolate.time.zone') >> Optional.ofNullable(option)
        0 * _

        expect:
        zone == expected

        where:
        option | expected
        'UTC'  | 'java.time.ZoneId.of("UTC")'
        null   | 'java.time.ZoneId.systemDefault()'
    }

    def 'the option of the zone takes a zone'() {
        expect:
        mappingZone.option().name == 'percolate.time.zone'
        mappingZone.option().accepts('Europe/Berlin')
        !mappingZone.option().accepts('Nowhere')
    }

    private static DirectiveInput zoneInput(final String value) {
        DirectiveInput.scalar('zone', value, Subjects.none())
    }
}
