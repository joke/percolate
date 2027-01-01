package io.github.joke.percolate.spi.builtins

import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.builtins.SwitchStyle
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.SourceVersion
import java.lang.reflect.InvocationTargetException

@Tag('unit')
class SwitchStylesSpec extends Specification {

    ResolveCtx ctx = Mock()

    def 'the option takes the three styles'() {
        when:
        def option = SwitchStyles.option()

        then:
        0 * _

        expect:
        option.name == 'percolate.switch.style'
        option.values == 'AUTO, CLASSIC or ARROW'
    }

    def 'the configured value is the value of the option'() {
        when:
        def configured = SwitchStyles.configured(ctx)

        then:
        1 * ctx.option('percolate.switch.style') >> Optional.of('arrow')
        0 * _

        expect:
        configured == Optional.of('arrow')
    }

    def 'the level of a source version is its number'() {
        expect:
        SwitchStyles.level(SourceVersion.RELEASE_11) == 11
        SwitchStyles.level(SourceVersion.valueOf('RELEASE_21')) == 21
    }

    def 'parse degrades an absent value to AUTO'() {
        when:
        def style = SwitchStyles.parse(Optional.empty())

        then:
        0 * _

        expect:
        style == SwitchStyle.AUTO
    }

    def 'parse reads a present value through toStyle'() {
        when:
        def style = SwitchStyles.parse(Optional.of('arrow'))

        then:
        0 * _

        expect:
        style == SwitchStyle.ARROW
    }

    def 'toStyle reads a recognised value case-insensitively'() {
        when:
        def classic = SwitchStyles.toStyle('classic')
        def arrow = SwitchStyles.toStyle('ARROW')
        def auto = SwitchStyles.toStyle('Auto')

        then:
        0 * _

        expect:
        classic == SwitchStyle.CLASSIC
        arrow == SwitchStyle.ARROW
        auto == SwitchStyle.AUTO
    }

    def 'toStyle degrades an unrecognised value to AUTO'() {
        when:
        def style = SwitchStyles.toStyle('sideways')

        then:
        0 * _

        expect:
        style == SwitchStyle.AUTO
    }

    // Lombok gives the holder a private constructor that refuses instantiation.
    def 'the holder refuses instantiation'() {
        def constructor = SwitchStyles.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }
}
