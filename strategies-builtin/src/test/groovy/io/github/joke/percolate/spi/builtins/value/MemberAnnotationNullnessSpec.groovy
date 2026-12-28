package io.github.joke.percolate.spi.builtins.value

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * An additional annotation that is permitted only on methods, fields and parameters is not a part of a type. It
 * describes the value of the member that carries it, and not the elements of that value.
 */
@Tag('integration')
class MemberAnnotationNullnessSpec extends Specification {

    private static final List<String> OPTIONS = ['-Apercolate.nullness.annotations.nullable=examples.OldNullable']

    private static final JavaFileObject OLD_NULLABLE = PercolateCompiler.source(
            'examples.OldNullable',
            'package examples;',
            'import java.lang.annotation.ElementType;',
            'import java.lang.annotation.Target;',
            '@Target({ElementType.METHOD, ElementType.FIELD, ElementType.PARAMETER})',
            'public @interface OldNullable {}')

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'import java.util.List;',
            'import java.util.UUID;',
            'import org.jspecify.annotations.NullMarked;',
            'import org.jspecify.annotations.Nullable;',
            '@NullMarked',
            'public final class Types {',
            '    public static final class GetterSource { @OldNullable public String getName() { return null; } }',
            '    public static final class FieldSource { @OldNullable public String name; }',
            '    public static final class NullableSource { @Nullable public String getName() { return null; } }',
            '    public static final class PresentIdSource { public UUID getId() { return new UUID(0, 0); } }',
            '    public static final class PresentDateSource { public java.util.Date getId() { return new java.util.Date(); } }',
            '    public static final class IdSource { @Nullable public UUID getId() { return null; } }',
            '    public static final class ListSource {',
            '        @OldNullable public List<UUID> getIds() { return null; }',
            '    }',
            '    public static final class Target { public Target(String name) {} }',
            '    public static final class ConstructorTarget {',
            '        public ConstructorTarget(@OldNullable String name) {}',
            '    }',
            '    public static final class SetterTarget { public void setName(@OldNullable String name) {} }',
            '    public static final class ListTarget { public ListTarget(@Nullable List<String> ids) {} }',
            '    public static final class NonNullListTarget { public NonNullListTarget(List<String> ids) {} }',
            '}')

    private static final String CONV = 'default String conv(UUID id) { return id.toString(); }'

    def 'a nullable #member does not feed a non-null target'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "name", source = "source.name")',
                "Target map(${source} source);")

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any {
            it.contains('can be null, but the target is not @Nullable')
        }

        where:
        member   | source
        'getter' | 'GetterSource'
        'field'  | 'FieldSource'
    }

    def 'a nullable source feeds a nullable #member'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "name", source = "source.name")',
                "${target} map(NullableSource source);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('source.getName()')
        !generated(compilation).contains('Optional')

        where:
        member                  | target
        'constructor parameter' | 'ConstructorTarget'
        'setter parameter'      | 'SetterTarget'
    }

    def 'a conversion method with a nullable parameter is called with a nullable value'() {
        when:
        Compilation compilation = compile(
                'default String conv(@OldNullable UUID id) { return String.valueOf(id); }',
                '@Map(target = "name", source = "source.id")',
                'Target map(IdSource source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Types.Target(this.conv(source.getId()))')
    }

    def 'a conversion method with a nullable result does not feed a non-null target'() {
        when:
        Compilation compilation = compile(
                '@OldNullable default String conv(java.util.Date id) { return id.toString(); }',
                '@Map(target = "name", source = "source.id")',
                'Target map(PresentDateSource source);')

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any { it.contains('conv') }
    }

    def 'the annotation describes the list and not its elements'() {
        when:
        Compilation compilation = compile(
                CONV,
                '@Map(target = "ids", source = "source.ids")',
                'ListTarget map(ListSource source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('Optional.ofNullable(source.getIds()).map(')
        !generated(compilation).contains('filter')
    }

    def 'the nullable list does not feed a non-null target'() {
        when:
        Compilation compilation = compile(
                CONV,
                '@Map(target = "ids", source = "source.ids")',
                'NonNullListTarget map(ListSource source);')

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any {
            it.contains('can be null, but the target is not @Nullable')
        }
    }

    private static Compilation compile(final String... members) {
        PercolateCompiler.compileWith(OPTIONS, OLD_NULLABLE, TYPES, PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import io.github.joke.percolate.Map;',
                'import io.github.joke.percolate.Mapper;',
                'import examples.Types.*;',
                'import java.util.UUID;',
                'import org.jspecify.annotations.NullMarked;',
                '@Mapper',
                '@NullMarked',
                'public interface M {',
                *members.collect { "    ${it}".toString() },
                '}'))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFiles()[0].getCharContent(true).toString()
    }
}
