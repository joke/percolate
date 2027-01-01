package io.github.joke.percolate.processor.nullability

import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.type.Nullability
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.ProcessingEnvironment
import javax.annotation.processing.Processor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.AnnotatedConstruct
import javax.lang.model.SourceVersion
import javax.lang.model.element.AnnotationMirror
import javax.lang.model.element.Element
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.ModuleElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.tools.JavaCompiler
import javax.tools.JavaFileObject
import javax.tools.SimpleJavaFileObject
import javax.tools.ToolProvider
import java.util.concurrent.atomic.AtomicReference

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.UNMODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.VIEW

@Tag('unit')
class JspecifyNullabilityResolverSpec extends Specification {

    private static final String OLD_NULLABLE = '''
            package test;
            import java.lang.annotation.ElementType;
            @java.lang.annotation.Target({ElementType.METHOD, ElementType.FIELD, ElementType.PARAMETER})
            public @interface OldNullable {}'''

    private static final String OLD_NON_NULL = '''
            package test;
            import java.lang.annotation.ElementType;
            @java.lang.annotation.Target({ElementType.METHOD, ElementType.FIELD, ElementType.PARAMETER})
            public @interface OldNonNull {}'''

    private static final NullabilityAnnotations ANNOTATIONS = new NullabilityAnnotations(
            ['org.jspecify.annotations.Nullable', 'test.OldNullable'] as Set,
            ['org.jspecify.annotations.NonNull', 'test.OldNonNull'] as Set,
            ['org.jspecify.annotations.NullMarked'] as Set,
            ['org.jspecify.annotations.NullUnmarked'] as Set)

    private static final Set<String> NON_NULL_CONTENT = ['java.util.Optional'] as Set

    private static final Map<String, String> MARKS = ['Unmodifiable', 'UnmodifiableView', 'Modifiable', 'Immutable']
            .collectEntries { name ->
                [("test.${name}".toString()): ('package test; import java.lang.annotation.ElementType; ' +
                        '@java.lang.annotation.Target({ElementType.TYPE_USE, ElementType.METHOD}) ' +
                        "public @interface ${name} {}").toString()]
            } + ['test.OnlyMember': 'package test; public @interface OnlyMember {}']

    def 'the parameter of #declaration is #expected with the default #fallback'() {
        expect:
        resolveParameter("""
                package test;
                import org.jspecify.annotations.*;
                ${declaration}""", fallback).nullness == expected

        where:
        declaration                                                                   | fallback             | expected
        'public class Holder { void consume(@Nullable String s) {} }'                 | Nullability.NON_NULL | Nullability.NULLABLE
        'public class Holder { void consume(@OldNullable String s) {} }'              | Nullability.NON_NULL | Nullability.NULLABLE
        'public class Holder { void consume(String @Nullable [] s) {} }'              | Nullability.NON_NULL | Nullability.NULLABLE
        'public class Holder { void consume(@OldNullable String[] s) {} }'            | Nullability.NON_NULL | Nullability.NULLABLE
        '@NullMarked public class Holder { void consume(String s) {} }'               | Nullability.NULLABLE | Nullability.NON_NULL
        '@NullMarked public class Holder { void consume(@Nullable String[] s) {} }'   | Nullability.NULLABLE | Nullability.NON_NULL
        'public class Holder { void consume(@NonNull String s) {} }'                  | Nullability.NULLABLE | Nullability.NON_NULL
        'public class Holder { void consume(@OldNonNull String s) {} }'               | Nullability.NULLABLE | Nullability.NON_NULL
        '@NullUnmarked public class Holder { void consume(@NonNull String s) {} }'    | Nullability.NULLABLE | Nullability.NON_NULL
        '@NullMarked public class Holder { @NullUnmarked void consume(String s) {} }' | Nullability.NON_NULL | Nullability.NON_NULL
        '@NullMarked public class Holder { @NullUnmarked void consume(String s) {} }' | Nullability.NULLABLE | Nullability.NULLABLE
        '@NullUnmarked public class Holder { @NullMarked void consume(String s) {} }' | Nullability.NULLABLE | Nullability.NON_NULL
        'public class Holder { void consume(String s) {} }'                           | Nullability.NON_NULL | Nullability.NON_NULL
        'public class Holder { void consume(String s) {} }'                           | Nullability.NULLABLE | Nullability.NULLABLE
        'public class Holder { void consume(int s) {} }'                              | Nullability.NULLABLE | Nullability.NON_NULL
    }

    def 'contradictory annotations give no answer, so the mark or the default decides: #declaration'() {
        expect:
        resolveParameter("""
                package test;
                import org.jspecify.annotations.*;
                ${declaration}""", fallback).nullness == expected

        where:
        declaration                                                                           | fallback             | expected
        '@NullMarked public class Holder { void consume(@Nullable @NonNull String s) {} }'    | Nullability.NULLABLE | Nullability.NON_NULL
        '@NullMarked public class Holder { void consume(@OldNullable @NonNull String s) {} }' | Nullability.NULLABLE | Nullability.NON_NULL
        '@NullMarked public class Holder { void consume(@Nullable @OldNonNull String s) {} }' | Nullability.NULLABLE | Nullability.NON_NULL
        'public class Holder { void consume(@Nullable @NonNull String s) {} }'                | Nullability.NULLABLE | Nullability.NULLABLE
        'public class Holder { void consume(@Nullable @NonNull String s) {} }'                | Nullability.NON_NULL | Nullability.NON_NULL
    }

    def 'contradictory marks give no answer, so the next mark decides'() {
        expect:
        resolveParameter('''
                package test;
                import org.jspecify.annotations.*;
                @NullMarked
                public class Holder {
                    @NullMarked
                    @NullUnmarked
                    void consume(String s) {}
                }''').nullness == Nullability.NON_NULL
    }

    def 'a mark on an outer class applies to a nested one'() {
        def source = '''
                package test;
                @org.jspecify.annotations.NullMarked
                public class Outer {
                    public static class Holder {
                        public void consume(String s) {}
                    }
                }'''

        expect:
        resolveAt(['test.Outer': source]) { env ->
            def parameter = method(env, 'test.Outer.Holder', 'consume').parameters[0]
            [parameter.asType(), parameter]
        }.nullness == Nullability.NON_NULL
    }

    def 'a mark on the package applies to a class without one'() {
        def sources = [
                'test.package-info': '@org.jspecify.annotations.NullMarked package test;',
                'test.Holder': 'package test; public class Holder { void consume(String s) {} }']

        expect:
        resolveAt(sources) { env ->
            def parameter = method(env, 'test.Holder', 'consume').parameters[0]
            [parameter.asType(), parameter]
        }.nullness == Nullability.NON_NULL
    }

    def 'the #name of a type has the annotation of its declaration'() {
        def source = '''
                package test;
                public class Holder {
                    @OldNullable public String field;
                    @OldNullable public java.util.List<String> getter() { return null; }
                }'''

        expect:
        resolveAt(['test.Holder': source]) { env ->
            def element = member(env, 'test.Holder', name)
            [element instanceof ExecutableElement ? element.returnType : element.asType(), element]
        }.nullness == Nullability.NULLABLE

        where:
        name << ['field', 'getter']
    }

    def 'the elements of #declaration are #expected, whatever annotates the container'() {
        def source = """
                package test;
                import org.jspecify.annotations.*;
                @Nullable
                public class Holder {
                    ${declaration}
                }"""

        expect:
        resolveAt(['test.Holder': source]) { env ->
            def getter = member(env, 'test.Holder', 'get')
            [(getter.returnType as DeclaredType).typeArguments[0], env.elementUtils.getTypeElement('test.Holder')]
        }.nullness == expected

        where:
        declaration                                                 | expected
        '@OldNullable java.util.List<String> get() { return null; }' | Nullability.NON_NULL
        'java.util.List<@Nullable String> get() { return null; }'    | Nullability.NULLABLE
        '@NullMarked java.util.List<String> get() { return null; }'  | Nullability.NON_NULL
    }

    def '#declared with the type argument #argument is #expected'() {
        def base = """
                package test;
                import org.jspecify.annotations.*;
                @NullMarked
                public class Base<T extends @Nullable Object> {
                    public ${declared} get() { return null; }
                }"""
        def holder = """
                package test;
                public class Holder extends Base<${argument}> {}"""

        expect:
        resolveAt(['test.Base': base, 'test.Holder': holder]) { env ->
            def type = env.elementUtils.getTypeElement('test.Holder').asType()
            def get = member(env, 'test.Base', 'get')
            def parent = env.typeUtils.directSupertypes(type)[0] as DeclaredType
            [env.typeUtils.asMemberOf(parent, get).returnType, get]
        }.nullness == expected

        where:
        declared      | argument                                    | expected
        'T'           | 'String'                                    | Nullability.NON_NULL
        'T'           | '@org.jspecify.annotations.Nullable String' | Nullability.NULLABLE
        '@Nullable T' | 'String'                                    | Nullability.NULLABLE
        '@NonNull T'  | '@org.jspecify.annotations.Nullable String' | Nullability.NON_NULL
    }

    def 'each part of the parameter #parameter has its own nullness: #expected'() {
        expect:
        resolveParameter("""
                package test;
                import java.util.*;
                import org.jspecify.annotations.*;
                @NullMarked public class Holder { <T extends @Nullable Object> void consume(${parameter} s) {} }""",
                Nullability.NULLABLE).toString() == expected

        where:
        parameter                             | expected
        'List<@Nullable String>'              | 'java.util.List!<java.lang.String?>'
        '@Nullable List<String>'              | 'java.util.List?<java.lang.String!>'
        '@OldNullable List<String>'           | 'java.util.List?<java.lang.String!>'
        'List<List<@Nullable String>>'        | 'java.util.List!<java.util.List!<java.lang.String?>>'
        'List<@Nullable List<String>>'        | 'java.util.List!<java.util.List?<java.lang.String!>>'
        'Map<String, @Nullable Integer>'      | 'java.util.Map!<java.lang.String!,java.lang.Integer?>'
        '@Nullable String[]'                  | 'java.lang.String?[]!'
        '@OldNullable String[]'               | 'java.lang.String![]?'
        'List<@Nullable String> @Nullable []' | 'java.util.List!<java.lang.String?>[]?'
        'int[]'                               | 'int![]!'
        'List<? extends @Nullable String>'    | 'java.util.List!<? extends java.lang.String?!>'
        'List<? super List<@Nullable String>>' | 'java.util.List!<? super java.util.List!<java.lang.String?>!>'
        'List<?>'                             | 'java.util.List!<?!>'
        'List'                                | 'java.util.List!'
        'List<@Nullable T>'                   | 'java.util.List!<T?>'
    }

    def 'a part without an annotation and a mark has the default #fallback'() {
        expect:
        resolveParameter('''
                package test;
                public class Holder { void consume(java.util.List<java.util.List<String>> s) {} }''', fallback)
                .toString() == expected

        where:
        fallback             | expected
        Nullability.NON_NULL | 'java.util.List!<java.util.List!<java.lang.String!>>'
        Nullability.NULLABLE | 'java.util.List?<java.util.List?<java.lang.String?>>'
    }

    def 'the content of a type that never contains null ignores the mark and the default: #declaration'() {
        expect:
        resolveParameter("""
                package test;
                import java.util.*;
                import org.jspecify.annotations.*;
                ${declaration}""", Nullability.NULLABLE).toString() == expected

        where:
        declaration                                                                                | expected
        'public class Holder { void consume(Optional<String> s) {} }'                              | 'java.util.Optional?<java.lang.String!>'
        '@NullUnmarked public class Holder { void consume(Optional<String> s) {} }'                | 'java.util.Optional?<java.lang.String!>'
        '@NullMarked public class Holder { void consume(Optional<@Nullable String> s) {} }'        | 'java.util.Optional!<java.lang.String?>'
        'public class Holder { void consume(Optional<@Nullable String> s) {} }'                    | 'java.util.Optional?<java.lang.String?>'
        'public class Holder { void consume(Optional<List<String>> s) {} }'                        | 'java.util.Optional?<java.util.List!<java.lang.String?>>'
        'public class Holder { void consume(List<Optional<String>> s) {} }'                        | 'java.util.List?<java.util.Optional?<java.lang.String!>>'
        'public class Holder { void consume(Optional<? extends String> s) {} }'                    | 'java.util.Optional?<? extends java.lang.String!!>'
        'public class Holder { void consume(Optional<? extends List<? extends String>> s) {} }'    | 'java.util.Optional?<? extends java.util.List!<? extends java.lang.String??>!>'
        'public class Holder { void consume(Optional<String[]> s) {} }'                            | 'java.util.Optional?<java.lang.String?[]!>'
    }

    def 'the part #part of #declared is #expected with the type argument #argument'() {
        def base = """
                package test;
                import java.util.*;
                import org.jspecify.annotations.*;
                @NullMarked
                public class Base<T extends @Nullable Object> {
                    public ${declared} get() { return null; }
                }"""
        def holder = """
                package test;
                public class Holder extends Base<${argument}> {}"""

        expect:
        resolveAt(['test.Base': base, 'test.Holder': holder]) { env ->
            def type = env.elementUtils.getTypeElement('test.Holder').asType()
            def get = member(env, 'test.Base', 'get')
            def parent = env.typeUtils.directSupertypes(type)[0] as DeclaredType
            [env.typeUtils.asMemberOf(parent, get).returnType, get]
        }.toString() == expected

        where:
        part       | declared            | argument                                                    | expected
        'variable' | 'List<T>'           | 'String'                                                    | 'java.util.List!<java.lang.String!>'
        'variable' | 'List<T>'           | '@org.jspecify.annotations.Nullable String'                 | 'java.util.List!<java.lang.String?>'
        'variable' | 'List<@Nullable T>' | 'String'                                                    | 'java.util.List!<java.lang.String?>'
        'variable' | 'List<@NonNull T>'  | '@org.jspecify.annotations.Nullable String'                 | 'java.util.List!<java.lang.String!>'
        'argument' | 'T'                 | 'java.util.List<@org.jspecify.annotations.Nullable String>' | 'java.util.List!<java.lang.String?>'
        'argument' | 'List<T>'           | 'java.util.List<@org.jspecify.annotations.Nullable String>' | 'java.util.List!<java.util.List!<java.lang.String?>>'
    }

    def 'a type variable separates the declaration from the type argument'() {
        Element scope = Mock(ExecutableElement)
        TypeMirror written = Mock()
        TypeMirror argument = Mock()
        JspecifyNullabilityResolver resolver = Spy(constructorArgs: [ANNOTATIONS, NON_NULL_CONTENT, Nullability.NON_NULL])

        when:
        def places = resolver.annotatedPlaces(argument, scope)

        then:
        1 * resolver.writtenType(scope) >> Optional.of(written)
        1 * written.kind >> TypeKind.TYPEVAR
        1 * resolver._
        0 * _

        expect:
        places == [[written, scope], [argument]]
    }

    def 'the written type, the declaration and the given type are one place without a type variable'() {
        Element scope = Mock(ExecutableElement)
        TypeMirror written = Mock()
        TypeMirror type = Mock()
        JspecifyNullabilityResolver resolver = Spy(constructorArgs: [ANNOTATIONS, NON_NULL_CONTENT, Nullability.NON_NULL])

        when:
        def places = resolver.annotatedPlaces(type, scope)

        then:
        1 * resolver.writtenType(scope) >> Optional.of(written)
        1 * written.kind >> TypeKind.DECLARED
        1 * resolver._
        0 * _

        expect:
        places == [[written, scope, type]]
    }

    def 'only the given type is a place at a scope without a written type'() {
        Element scope = Mock(TypeElement)
        TypeMirror type = Mock()
        JspecifyNullabilityResolver resolver = Spy(constructorArgs: [ANNOTATIONS, NON_NULL_CONTENT, Nullability.NON_NULL])

        when:
        def places = resolver.annotatedPlaces(type, scope)

        then:
        1 * resolver.writtenType(scope) >> Optional.empty()
        1 * resolver._
        0 * _

        expect:
        places == [[type]]
    }

    def 'a mark on the module applies to each of its classes'() {
        TypeElement scope = Mock()
        ModuleElement module = Mock()
        TypeMirror type = Mock()
        AnnotationMirror mirror = Mock()
        DeclaredType declared = Mock()
        TypeElement annotation = Mock()
        Name fqn = Mock()
        def resolver = new JspecifyNullabilityResolver(ANNOTATIONS, NON_NULL_CONTENT, Nullability.NON_NULL)

        when:
        def result = resolver.resolve(type, scope)

        then:
        1 * type.kind >> TypeKind.DECLARED
        3 * type.annotationMirrors >> []
        2 * scope.annotationMirrors >> []
        1 * scope.enclosingElement >> module
        2 * module.annotationMirrors >> [mirror]
        2 * mirror.annotationType >> declared
        2 * declared.asElement() >> annotation
        2 * annotation.qualifiedName >> fqn
        2 * fqn.toString() >> 'org.jspecify.annotations.NullMarked'
        0 * _

        expect:
        result == TypeUse.nonNull(type)
    }

    def 'an annotation whose type does not resolve to a TypeElement is ignored'() {
        TypeMirror construct = Mock()
        AnnotationMirror mirror = Mock()
        DeclaredType declared = Mock()
        Element nonType = Mock()
        def resolver = new JspecifyNullabilityResolver(ANNOTATIONS, NON_NULL_CONTENT, Nullability.NON_NULL)

        when:
        def result = resolver.hasAny(construct, ['anything'] as Set)

        then:
        1 * construct.annotationMirrors >> [mirror]
        1 * mirror.annotationType >> declared
        1 * declared.asElement() >> nonType
        0 * _

        expect:
        !result
    }

    def 'writtenType is the return type of a method'() {
        ExecutableElement scope = Mock()
        TypeMirror type = Mock()
        def resolver = new JspecifyNullabilityResolver(ANNOTATIONS, NON_NULL_CONTENT, Nullability.NON_NULL)

        when:
        def result = resolver.writtenType(scope)

        then:
        1 * scope.returnType >> type
        0 * _

        expect:
        result.get().is(type)
    }

    def 'writtenType is the own type of a parameter or field'() {
        VariableElement scope = Mock()
        TypeMirror type = Mock()
        def resolver = new JspecifyNullabilityResolver(ANNOTATIONS, NON_NULL_CONTENT, Nullability.NON_NULL)

        when:
        def result = resolver.writtenType(scope)

        then:
        1 * scope.asType() >> type
        0 * _

        expect:
        result.get().is(type)
    }

    def 'writtenType is empty for any other element'() {
        Element scope = Mock()
        def resolver = new JspecifyNullabilityResolver(ANNOTATIONS, NON_NULL_CONTENT, Nullability.NON_NULL)

        when:
        def result = resolver.writtenType(scope)

        then:
        0 * _

        expect:
        result.empty
    }

    def 'the mark of #declaration is #expected'() {
        def resolved = resolveMarked(declaration)

        expect:
        resolved.modifiabilities() == expected

        where:
        declaration                                                | expected
        'java.util.List<String> consume'                           | [MODIFIABLE, MODIFIABLE]
        '@Unmodifiable java.util.List<String> consume'             | [UNMODIFIABLE, MODIFIABLE]
        'java.util.@Unmodifiable List<String> consume'             | [UNMODIFIABLE, MODIFIABLE]
        '@OnlyMember java.util.List<String> consume'               | [MODIFIABLE, MODIFIABLE]
        '@UnmodifiableView java.util.List<String> consume'         | [VIEW, MODIFIABLE]
        'java.util.List<java.util.@Unmodifiable List<String>> consume' | [MODIFIABLE, UNMODIFIABLE, MODIFIABLE]
        '@Unmodifiable java.util.List<java.util.@Modifiable List<String>> consume' | [UNMODIFIABLE, MODIFIABLE, MODIFIABLE]
        '@Modifiable @Unmodifiable java.util.List<String> consume' | [MODIFIABLE, MODIFIABLE]
        '@Modifiable java.util.@Unmodifiable List<String> consume' | [MODIFIABLE, MODIFIABLE]
        '@Unmodifiable String[] consume'                           | [UNMODIFIABLE, UNMODIFIABLE]
        'String @Unmodifiable [] consume'                          | [UNMODIFIABLE, MODIFIABLE]
    }

    def 'the mark of the type argument of a type variable counts if the declaration has none: #declaration'() {
        def resolved = resolveAt([
                'test.Holder': "package test; public class Holder<T> { ${declaration} get() { return null; } }",
                'test.Use': 'package test; public class Use { Holder<java.util.@Unmodifiable List<String>> holder; }',
                *: MARKS]) { env ->
            def holder = member(env, 'test.Use', 'holder').asType() as DeclaredType
            [holder.typeArguments[0], method(env, 'test.Holder', 'get')]
        }

        expect:
        resolved.modifiability == expected

        where:
        declaration                  | expected
        'T'                          | UNMODIFIABLE
        '@test.Modifiable T'         | MODIFIABLE
        '@test.UnmodifiableView T'   | VIEW
    }

    def 'a mark of the class or the package does not count'() {
        def resolved = resolveAt([
                'test.Holder': 'package test; @Immutable public class Holder { java.util.List<String> consume() { return null; } }',
                *: MARKS]) { env ->
            def method = method(env, 'test.Holder', 'consume')
            [method.returnType, method]
        }

        expect:
        resolved.modifiability == MODIFIABLE
    }

    def 'the mark of an annotation of a type is its answer'() {
        AnnotatedConstruct construct = Mock(TypeMirror)
        def resolver = new JspecifyNullabilityResolver(ANNOTATIONS, NON_NULL_CONTENT, Nullability.NON_NULL)

        when:
        def mark = resolver.annotatedModifiability(construct)

        then:
        1 * construct.annotationMirrors >> []
        0 * _

        expect:
        mark.empty
    }

    private static ExecutableElement method(final ProcessingEnvironment env, final String type, final String name) {
        member(env, type, name) as ExecutableElement
    }

    private static Element member(final ProcessingEnvironment env, final String type, final String name) {
        env.elementUtils.getTypeElement(type).enclosedElements.find { it.simpleName.contentEquals(name) }
    }

    private TypeUse resolveMarked(final String declaration) {
        resolveAt(['test.Holder': "package test; public class Holder { ${declaration}() { return null; } }",
                *: MARKS]) { env ->
            def method = method(env, 'test.Holder', 'consume')
            [method.returnType, method]
        }
    }

    private TypeUse resolveParameter(final String code, final Nullability fallback = Nullability.NON_NULL) {
        resolveAt(['test.Holder': code], fallback) { env ->
            def parameter = method(env, 'test.Holder', 'consume').parameters[0]
            [parameter.asType(), parameter]
        }
    }

    // Compiles the sources and the older annotations, and resolves the type at the scope that the locator returns.
    private TypeUse resolveAt(
            final Map<String, String> sources,
            final Nullability fallback = Nullability.NON_NULL,
            final Closure<List> locator) {
        def result = new AtomicReference<TypeUse>()
        Processor processor = new ProbeProcessor(locator, fallback, result)
        def all = [*: sources, 'test.OldNullable': OLD_NULLABLE, 'test.OldNonNull': OLD_NON_NULL]
        JavaCompiler compiler = ToolProvider.systemJavaCompiler
        def task = compiler.getTask(null, null, null, ['-proc:only'], null, all.collect { source(it.key, it.value) })
        task.processors = [processor]
        if (!task.call()) {
            throw new IllegalStateException('compilation failed')
        }
        if (result.get() == null) {
            throw new IllegalStateException('resolver did not run')
        }
        result.get()
    }

    private JavaFileObject source(final String name, final String code) {
        new SimpleJavaFileObject(URI.create('string:///' + name.replace('.', '/') + '.java'),
                JavaFileObject.Kind.SOURCE) {
            @Override
            CharSequence getCharContent(final boolean ignoreEncodingErrors) {
                code
            }
        }
    }

    private static final class ProbeProcessor extends AbstractProcessor {
        private final Closure<List> locator
        private final Nullability fallback
        private final AtomicReference<TypeUse> result

        ProbeProcessor(
                final Closure<List> locator,
                final Nullability fallback,
                final AtomicReference<TypeUse> result) {
            this.locator = locator
            this.fallback = fallback
            this.result = result
        }

        @Override
        boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment env) {
            if (!env.processingOver() && result.get() == null) {
                def (type, scope) = locator(processingEnv)
                result.set(new JspecifyNullabilityResolver(ANNOTATIONS, NON_NULL_CONTENT, fallback).resolve(type, scope))
            }
            false
        }

        @Override
        Set<String> getSupportedAnnotationTypes() {
            ['*'] as Set
        }

        @Override
        SourceVersion getSupportedSourceVersion() {
            SourceVersion.latestSupported()
        }
    }
}
