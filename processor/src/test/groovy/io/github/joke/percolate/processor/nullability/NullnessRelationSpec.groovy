package io.github.joke.percolate.processor.nullability

import io.github.joke.percolate.processor.test.CompilerProbe
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.ProcessingEnvironment
import javax.lang.model.util.ElementFilter
import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.UNMODIFIABLE

/**
 * {@link NullnessRelation} and {@link Supertypes} over the real compiler: which value fits which demand, and what a type
 * is as one of its supertypes.
 */
@Tag('unit')
class NullnessRelationSpec extends Specification {

    def 'a #value for a #demanded fits: #expected'() {
        when:
        def fits = CompilerProbe.ask(source(value, demanded)) { ProcessingEnvironment env ->
            def (TypeUse from, TypeUse to) = uses(env)
            new NullnessRelation(env.typeUtils, new Supertypes(env.typeUtils, resolver())).fits(from, to)
        }

        then:
        0 * _

        expect:
        fits == expected

        where:
        value                                    | demanded                                 | expected
        'String'                                 | 'String'                                 | true
        'String'                                 | '@Nullable String'                       | true
        '@Nullable String'                       | '@Nullable String'                       | true
        '@Nullable String'                       | 'String'                                 | false
        'List<String>'                           | 'List<String>'                           | true
        'List<@Nullable String>'                 | 'List<@Nullable String>'                 | true
        'List<@Nullable String>'                 | 'List<String>'                           | false
        'List<String>'                           | 'List<@Nullable String>'                 | false
        'Map<String, @Nullable String>'          | 'Map<String, String>'                    | false
        'Map<@Nullable String, String>'          | 'Map<String, String>'                    | false
        'List<List<@Nullable String>>'           | 'List<List<String>>'                     | false
        'List<List<@Nullable String>>'           | 'List<List<@Nullable String>>'           | true
        'List<ArrayList<@Nullable String>>'      | 'List<? extends List<String>>'           | false
        'List<ArrayList<@Nullable String>>'      | 'List<? extends List<@Nullable String>>' | true
        '@Nullable String[]'                     | 'String[]'                               | false
        'String[]'                               | '@Nullable String[]'                     | false
        'String[]'                               | 'String[]'                               | true
        'String @Nullable []'                    | 'String[]'                               | false
        'List<@Nullable String>[]'               | 'List<String>[]'                         | false
        'ArrayList<@Nullable String>[]'          | 'List<@Nullable String>[]'               | true
        'List<String>'                           | 'List<? extends @Nullable String>'       | true
        'List<@Nullable String>'                 | 'List<? extends @Nullable String>'       | true
        'List<@Nullable String>'                 | 'List<? extends String>'                 | false
        'List<? extends String>'                 | 'List<? extends @Nullable String>'       | true
        'List<? extends @Nullable String>'       | 'List<? extends String>'                 | false
        'List<@Nullable String>'                 | 'List<? super String>'                   | true
        'List<String>'                           | 'List<? super @Nullable String>'         | false
        'List<? super @Nullable String>'         | 'List<? super String>'                   | true
        'List<@Nullable String>'                 | 'List<?>'                                | true
        'List<?>'                                | 'List<?>'                                | true
        'List<?>'                                | 'List<? extends Object>'                 | true
        'List'                                   | 'List<String>'                           | true
        'List<@Nullable String>'                 | 'List'                                   | true
        'ArrayList<@Nullable String>'            | 'List<String>'                           | false
        'ArrayList<@Nullable String>'            | 'List<@Nullable String>'                 | true
        'Names'                                  | 'List<@Nullable String>'                 | true
        'Names'                                  | 'List<String>'                           | false
        'List<@Nullable String>'                 | 'Object'                                 | true
    }

    def 'a #type as a #supertype is #expected'() {
        when:
        def text = CompilerProbe.ask(source(type, 'Object')) { ProcessingEnvironment env ->
            def use = uses(env)[0]
            new Supertypes(env.typeUtils, resolver())
                    .asSuper(use, env.elementUtils.getTypeElement(supertype))*.text()
        }

        then:
        0 * _

        expect:
        text == expected

        where:
        type                                    | supertype             | expected
        'ArrayList<@Nullable String>'           | 'java.util.List'      | ['java.util.List<@Nullable java.lang.String>']
        '@Nullable ArrayList<String>'           | 'java.util.List'      | ['@Nullable java.util.List<java.lang.String>']
        'List<@Nullable String>'                | 'java.util.List'      | ['java.util.List<@Nullable java.lang.String>']
        'List<@Nullable String>'                | 'java.lang.Iterable'  | ['java.lang.Iterable<@Nullable java.lang.String>']
        'Set<String>'                           | 'java.util.List'      | []
        'String'                                | 'java.util.List'      | []
        'int'                                   | 'java.util.List'      | []
        'String[]'                              | 'java.util.List'      | []
        'Names'                                 | 'java.util.List'      | ['java.util.List<@Nullable java.lang.String>']
        'Swapped<String, @Nullable Integer>'    | 'java.util.Map'       | ['java.util.Map<@Nullable java.lang.Integer, java.lang.String>']
        'Explicit<String, @Nullable Integer>'   | 'java.util.Map'       | ['java.util.Map<@Nullable java.lang.String, java.lang.Integer>']
        'Nested<@Nullable String>'              | 'java.util.List'      | ['java.util.List<java.util.Set<@Nullable java.lang.String>>']
        'Array<@Nullable String>'               | 'java.util.List'      | ['java.util.List<@Nullable java.lang.String[]>']
        'ArrayList<? extends @Nullable String>' | 'java.util.List'      | ['java.util.List<? extends @Nullable java.lang.String>']
        'ArrayList'                             | 'java.util.List'      | ['java.util.List']
        'T'                                     | 'java.util.List'      | ['java.util.List<@Nullable java.lang.String>']
        'List<String>'                          | 'java.lang.Object'    | ['java.lang.Object']
    }

    def 'the marks of #type as #supertype are #expected'() {
        when:
        def marks = CompilerProbe.ask(source(type, 'Object')) { ProcessingEnvironment env ->
            def use = uses(env)[0]
            new Supertypes(env.typeUtils, resolver())
                    .asSuper(use, env.elementUtils.getTypeElement(supertype))
                    .get()
                    .modifiabilities()
        }

        then:
        0 * _

        expect:
        marks == expected

        where:
        type                                        | supertype        | expected
        '@Unmodifiable ArrayList<String>'           | 'java.util.List' | [UNMODIFIABLE, MODIFIABLE]
        'ArrayList<@Unmodifiable String>'           | 'java.util.List' | [MODIFIABLE, UNMODIFIABLE]
        '@Unmodifiable Names'                       | 'java.util.List' | [UNMODIFIABLE, MODIFIABLE]
        'Frozen<String>'                            | 'java.util.List' | [MODIFIABLE, UNMODIFIABLE]
        'Nested<@Unmodifiable String>'              | 'java.util.List' | [MODIFIABLE, MODIFIABLE, UNMODIFIABLE]
        'Writable<@Unmodifiable String>'            | 'java.util.List' | [MODIFIABLE, MODIFIABLE]
        'ArrayList<? extends @Unmodifiable String>' | 'java.util.List' | [MODIFIABLE, MODIFIABLE, UNMODIFIABLE]
    }

    // The two parameters of the method, with the nullness that the class declares.
    private static List<TypeUse> uses(final ProcessingEnvironment env) {
        def type = env.elementUtils.getTypeElement('test.Test')
        ElementFilter.methodsIn(type.enclosedElements).first().parameters.collect { resolver().resolve(it.asType(), it) }
    }

    private static JspecifyNullabilityResolver resolver() {
        new JspecifyNullabilityResolver(NullabilityAnnotations.jspecifyDefaults(), [] as Set, Nullability.NON_NULL)
    }

    private static String source(final String value, final String demanded) {
        """package test;
        import java.util.*;
        import org.jspecify.annotations.*;
        @NullMarked
        interface Test {
            <T extends List<@Nullable String>> void method(${value} value, ${demanded} demanded);

            abstract class Names implements List<@Nullable String> {}

            abstract class Swapped<A, B> implements Map<B, A> {}

            abstract class Explicit<A, B> implements Map<@Nullable A, @NonNull B> {}

            abstract class Nested<E> implements List<Set<E>> {}

            abstract class Array<E> implements List<E[]> {}

            abstract class Frozen<E> implements List<@Unmodifiable E> {}

            abstract class Writable<E> implements List<@Modifiable E> {}

            @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
            @interface Unmodifiable {}

            @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
            @interface Modifiable {}
        }"""
    }
}
