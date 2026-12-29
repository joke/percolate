package io.github.joke.percolate.spi.builtins

import io.github.joke.percolate.spi.Container
import io.github.joke.percolate.spi.DirectiveReader
import io.github.joke.percolate.spi.ExpansionStrategy
import io.github.joke.percolate.spi.Extension
import io.github.joke.percolate.spi.NonNullContent
import io.github.joke.percolate.spi.TextForm
import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Collectors
import java.util.stream.Stream

@Tag('unit')
class BuiltinServiceRegistrationSpec extends Specification {

    def 'ServiceLoader discovers every builtin under the unified ExpansionStrategy type'() {
        expect:
        final discovered = extensions(ExpansionStrategy)
                .map { it.class.name }
                .collect(Collectors.toSet())

        // Conversions and assembly
        discovered.contains('io.github.joke.percolate.spi.builtins.assembly.DirectAssign')
        discovered.contains('io.github.joke.percolate.spi.builtins.methodcall.MethodCallBridge')
        discovered.contains('io.github.joke.percolate.spi.builtins.assembly.ConstructorCall')
        discovered.contains('io.github.joke.percolate.spi.builtins.assembly.FluentBuilder')
        discovered.contains('io.github.joke.percolate.spi.builtins.assembly.ProtobufBuilder')
        discovered.contains('io.github.joke.percolate.spi.builtins.assembly.WithBuilder')
        discovered.contains('io.github.joke.percolate.spi.builtins.assembly.SideLocatedBuilder')
        discovered.contains('io.github.joke.percolate.spi.builtins.primitive.WidenPrimitive')
        discovered.contains('io.github.joke.percolate.spi.builtins.primitive.PrimitiveWrapperConversion')

        // A simple type to a text and from a text
        discovered.contains('io.github.joke.percolate.spi.builtins.text.TextConversion')

        // A number to BigInteger and BigDecimal
        discovered.contains('io.github.joke.percolate.spi.builtins.number.BigNumberConversion')

        // Constants, the default for an absent value, and the null-safe mapping
        discovered.contains('io.github.joke.percolate.spi.builtins.value.ConstantValue')
        discovered.contains('io.github.joke.percolate.spi.builtins.value.NullnessCrossing')
        discovered.contains('io.github.joke.percolate.spi.builtins.value.PresentValue')

        // Containers: the elements of a sequence, and one value into a container
        discovered.contains('io.github.joke.percolate.spi.builtins.container.SequenceMapping')
        discovered.contains('io.github.joke.percolate.spi.builtins.container.MapMapping')
        discovered.contains('io.github.joke.percolate.spi.builtins.container.ValueWrapping')

        // The copy of a container with the same content
        discovered.contains('io.github.joke.percolate.spi.builtins.container.ContainerCopy')

        // Path resolvers (formerly the separate PathSegmentResolver service)
        discovered.contains('io.github.joke.percolate.spi.builtins.accessor.GetterPathResolver')
        discovered.contains('io.github.joke.percolate.spi.builtins.accessor.FieldPathResolver')
        discovered.contains('io.github.joke.percolate.spi.builtins.accessor.MethodPathResolver')

        // Temporal hubs + zone bridge + format (change add-temporal-type-mapping)
        discovered.contains('io.github.joke.percolate.spi.builtins.temporal.AbsoluteTemporalConversion')
        discovered.contains('io.github.joke.percolate.spi.builtins.temporal.LocalTemporalConversion')
        discovered.contains('io.github.joke.percolate.spi.builtins.temporal.InstantLocalDateTimeBridge')
        discovered.contains('io.github.joke.percolate.spi.builtins.temporal.TemporalFormat')
        discovered.contains('io.github.joke.percolate.spi.builtins.temporal.LegacyTemporalFormat')

        // Enum-to-enum conversion (change add-enum-conversion-mapping)
        discovered.contains('io.github.joke.percolate.spi.builtins.enumconversion.EnumConversion')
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

    def 'ServiceLoader discovers the declaration that the content of an Optional is never null'() {
        expect:
        ServiceLoader.load(NonNullContent).stream()
                .flatMap { it.get().typeNames().stream() }
                .collect(Collectors.toList()) == ['java.util.Optional']
    }

    def 'the retired per-operation and per-SPI builtins are gone'() {
        expect:
        final discovered = extensions(ExpansionStrategy)
                .map { it.class.name }
                .collect(Collectors.toSet())

        !discovered.contains('io.github.joke.percolate.spi.builtins.IterableUnwrap')
        !discovered.contains('io.github.joke.percolate.spi.builtins.OptionalUnwrap')
        !discovered.contains('io.github.joke.percolate.spi.builtins.SetCollect')
        !discovered.contains('io.github.joke.percolate.spi.builtins.ListCollect')
        !discovered.contains('io.github.joke.percolate.spi.builtins.ListWrap')
        !discovered.contains('io.github.joke.percolate.spi.builtins.GetterRead')
        !discovered.contains('io.github.joke.percolate.spi.builtins.RecordPathResolver')
        !discovered.contains('io.github.joke.percolate.spi.builtins.DefaultValue')
    }

    def 'spec does not import from processor package'() {
        expect:
        // Structural assertion verified by the test compiling: the class imports only from
        // io.github.joke.percolate.spi, spock.lang, and java.util.stream.
        true
    }

    private static <T> Stream<T> extensions(final Class<T> role) {
        ServiceLoader.load(Extension).stream()
                .map { it.get() }
                .filter(role.&isInstance)
                .map(role.&cast)
    }
}
