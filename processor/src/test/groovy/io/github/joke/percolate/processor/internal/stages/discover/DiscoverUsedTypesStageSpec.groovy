package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.declaration.UsedTypeDescriptor
import io.github.joke.percolate.processor.declaration.UsedTypeReader
import io.github.joke.percolate.lib.javapoet.NameAllocator
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement

/** {@link DiscoverUsedTypesStage} on plain descriptors, with the reader and the cycle finder mocked. */
@Tag('unit')
class DiscoverUsedTypesStageSpec extends Specification {

    UsedTypeReader reader = Mock()
    UsedTypeCycleFinder cycleFinder = Mock()
    DiscoverUsedTypesStage stage = new DiscoverUsedTypesStage(reader, cycleFinder)

    TypeElement mapperType = Mock()
    Name mapperName = Mock()
    def ctx = new MapperContext(mapperType)

    def 'a mapper without uses is left alone'() {
        when:
        stage.run(ctx)

        then:
        1 * reader.declared(mapperType) >> []
        0 * _

        expect:
        ctx.usedTypes == []
        ctx.diagnostics.empty
    }

    def 'used types keep their order, occur once and get distinct field names'() {
        TypeElement first = Mock()
        TypeElement second = Mock()
        def a = used('a.Helper', 'Helper', first)
        def b = used('b.Helper', 'Helper', second)

        when:
        stage.run(ctx)

        then:
        1 * reader.declared(mapperType) >> [a, b, a]
        1 * mapperType.qualifiedName >> mapperName
        1 * mapperName.toString() >> 'Mapper'
        1 * cycleFinder.cycleThrough('Mapper', mapperType) >> []
        0 * _

        expect:
        ctx.usedTypes*.type == [first, second]
        ctx.usedTypes*.fieldName == ['helper', 'helper_']
        ctx.diagnostics.empty
    }

    def 'a type that cannot be used is reported permanently and left out'() {
        def primitive = new UsedTypeDescriptor(null, 'int', 'int', false, false, Subjects.none())

        when:
        stage.run(ctx)

        then:
        1 * reader.declared(mapperType) >> [primitive]
        1 * mapperType.qualifiedName >> mapperName
        1 * mapperName.toString() >> 'Mapper'
        1 * cycleFinder.cycleThrough('Mapper', mapperType) >> []
        0 * _

        expect:
        ctx.usedTypes == []
        ctx.diagnostics*.message == ['used type int is not a class or an interface']
        ctx.diagnostics*.permanent == [true]
    }

    def 'problem names a type that is no class or declares type parameters'() {
        when:
        def actual = stage.problem(new UsedTypeDescriptor(element ? Mock(TypeElement) : null, 'T', 'T', generic, false, Subjects.none()))

        then:
        0 * _

        expect:
        actual == Optional.ofNullable(expected)

        where:
        element | generic | expected
        false   | false   | 'used type T is not a class or an interface'
        true    | true    | 'used type T declares type parameters'
        true    | false   | null
    }

    def 'the field is named after the type, avoiding keywords'() {
        TypeElement type = Mock()

        when:
        def actual = stage.usedType(used('a.Int', 'Int', type), new NameAllocator())

        then:
        0 * _

        expect:
        actual.fieldName == 'int_'
        actual.type.is(type)
    }

    def 'a cycle is reported at the mapper with its members'() {
        when:
        stage.reportCycle(ctx, 'A')

        then:
        1 * cycleFinder.cycleThrough('A', mapperType) >> ['A', 'B']
        0 * _

        expect:
        ctx.diagnostics*.message == ['cyclic uses declaration between A, B']
        ctx.diagnostics*.permanent == [true]
    }

    private UsedTypeDescriptor used(String name, String simpleName, TypeElement element) {
        new UsedTypeDescriptor(element, name, simpleName, false, false, Subjects.none())
    }
}
