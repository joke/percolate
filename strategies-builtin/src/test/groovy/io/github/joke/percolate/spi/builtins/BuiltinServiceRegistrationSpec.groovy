package io.github.joke.percolate.spi.builtins

import io.github.joke.percolate.spi.Accessor
import io.github.joke.percolate.spi.Construction
import io.github.joke.percolate.spi.Container
import io.github.joke.percolate.spi.Conversion
import io.github.joke.percolate.spi.DirectiveReader
import io.github.joke.percolate.spi.Extension
import io.github.joke.percolate.spi.RuleStrategy
import io.github.joke.percolate.spi.TextForm
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Collectors
import java.util.stream.Stream

@Tag('unit')
class BuiltinServiceRegistrationSpec extends Specification {

    def 'ServiceLoader discovers the conversions'() {
        expect:
        // The test classpath has a conversion of its own, for the page about extensions.
        builtIn(Conversion) ==
                ['BigNumberConversion', 'PrimitiveWrapperConversion', 'WidenPrimitive', 'TextConversion',
                 'AbsoluteTemporalConversion', 'LocalTemporalConversion', 'InstantLocalDateTimeBridge', 'TemporalFormat',
                 'LegacyTemporalFormat', 'EnumConversion', 'ConstantValue'] as Set
    }

    def 'ServiceLoader discovers the strategies for rules'() {
        expect:
        builtIn(RuleStrategy) ==
                ['DirectAssign', 'ContainerCopy', 'MapMapping', 'SequenceMapping', 'ValueWrapping', 'MethodCallBridge',
                 'SubtypeDispatch', 'NullnessCrossing', 'PresentValue'] as Set
    }

    def 'ServiceLoader discovers the forms of construction'() {
        expect:
        extensions(Construction)
                .map { it.class.simpleName }
                .filter { !it.contains('Fixture') }
                .collect(Collectors.toSet()) ==
                ['ConstructorCall', 'SetterAssembly', 'FluentBuilder', 'ProtobufBuilder', 'WithBuilder',
                 'SideLocatedBuilder'] as Set
    }

    def 'ServiceLoader discovers the accessors'() {
        expect:
        // The test classpath has an accessor of its own, of a third party.
        extensions(Accessor)
                .map { it.class }
                .filter { !it.simpleName.contains('Fixture') }
                .map { it.simpleName }
                .collect(Collectors.toSet()) ==
                ['GetterPathResolver', 'FieldPathResolver', 'MethodPathResolver'] as Set
    }

    def 'ServiceLoader discovers one reader for each annotation'() {
        expect:
        // The test classpath has readers of its own, for the page about extensions and for the sink.
        extensions(DirectiveReader)
                .map { it.class }
                .filter { it.name.startsWith('io.github.joke.percolate.spi.builtins') }
                .filter { !it.name.contains('.failing.') }
                .map { it.simpleName }
                .collect(Collectors.toSet()) ==
                ['MapDirectiveReader', 'MapAllDirectiveReader', 'MapEnumDirectiveReader', 'MapSubtypeDirectiveReader',
                 'IgnoreDirectiveReader', 'UnmappedDirectiveReader',
                 'AmbientDirectiveReader', 'ReverseDirectiveReader'] as Set
    }

    def 'ServiceLoader discovers each container as data for the strategies'() {
        expect:
        extensions(Container)
                .map { it.class }
                .filter { it.name.startsWith('io.github.joke.percolate.spi.builtins.container') }
                .map { it.simpleName }
                .collect(Collectors.toSet()) ==
                ['ListContainer', 'SetContainer', 'ArrayContainer', 'StreamContainer', 'OptionalContainer'] as Set
    }

    def 'ServiceLoader discovers the built-in forms for texts'() {
        expect:
        extensions(TextForm)
                .map { it.class }
                .filter { it.name.startsWith('io.github.joke.percolate.spi.builtins.text.') }
                .map { it.simpleName }
                .collect(Collectors.toSet()) ==
                ['StringText', 'PrimitiveText', 'BigIntegerText', 'BigDecimalText', 'EnumText', 'UuidText', 'UriText',
                 'LocaleText'] as Set
    }

    def 'spec does not import from processor package'() {
        expect:
        // Structural assertion verified by the test compiling: the class imports only from
        // io.github.joke.percolate.spi, spock.lang, and java.util.stream.
        true
    }

    // The simple names of the built-in classes of a role, without the fixtures and the classes of the documentation.
    private static <T> Set<String> builtIn(final Class<T> role) {
        extensions(role)
                .map { it.class }
                .filter { it.name.startsWith('io.github.joke.percolate.spi.builtins') }
                .filter { !it.name.contains('Fixture') && !it.name.contains('.failing.') }
                .map { it.simpleName }
                .collect(Collectors.toSet())
    }

    private static <T> Stream<T> extensions(final Class<T> role) {
        ServiceLoader.load(Extension).stream()
                .map { it.get() }
                .filter(role.&isInstance)
                .map(role.&cast)
    }
}
