package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/**
 * Presence types: {@code defaultValue} for a target that is one, which holds the default if the source is {@code null}
 * or empty; and a presence type of a third party.
 */
@Tag('integration')
class PresenceMatrixSpec extends Specification {

    def '#source to #target of #argument with a default gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "value", source = "in.value", ' +
                "defaultValue = \"${fallback}\") Out map(In in); }"
        def in_ = "public class In { private final ${source} value; public In(${source} value) { this.value = value; } " +
                "public ${source} getValue() { return value; } }"

        expect:
        new MapperRunner().run([qualified(mapper), qualified(in_), outOf(qualified(target))], 'map',
                qualified("new In(${argument})")) == expected

        where:
        source              | target              | fallback | argument            | expected
        'Optional<String>'  | 'Optional<String>'  | 'd'      | 'Optional.empty()'  | 'Optional[d]'
        'Optional<String>'  | 'Optional<String>'  | 'd'      | 'Optional.of("a")'  | 'Optional[a]'
        '@Nullable String'  | 'Optional<String>'  | 'd'      | 'null'              | 'Optional[d]'
        'Optional<Integer>' | 'Optional<Integer>' | '7'      | 'Optional.empty()'  | 'Optional[7]'
        'Mono<String>'      | 'Mono<String>'      | 'd'      | 'Mono.empty()'      | 'Mono[d]'
        'Mono<String>'      | 'Mono<String>'      | 'd'      | 'Mono.just("a")'    | 'Mono[a]'
        '@Nullable Mono<String>' | 'Mono<String>' | 'd'      | 'null'              | 'Mono[d]'
        '@Nullable Mono<String>' | 'Mono<String>' | 'd'      | 'Mono.empty()'      | 'Mono[d]'
        'Optional<String>'  | 'Mono<String>'      | 'd'      | 'Optional.empty()'  | 'Mono[d]'
        '@Nullable String'  | 'Mono<String>'      | 'd'      | 'null'              | 'Mono[d]'
    }

    def 'a presence type of a third party gets the default if it can be read: #argument gives #expected'() {
        expect:
        boxed('Box', argument) == expected

        where:
        argument       | expected
        'Box.of("a")'  | 'Box[a]'
        'new Box<>(null)' | 'Box[d]'
    }

    def 'a presence type that cannot be read refuses the default'() {
        expect:
        boxed('Latch', 'Latch.of("a")') == MapperRunner.REFUSED
    }

    def 'a Mono takes the Optional content of a presence type of a third party as it is: #argument'() {
        def mapper = '@Mapper public interface TheMapper { reactor.core.publisher.Mono<Optional<String>> ' +
                'map(Box<Optional<String>> source); ' +
                'default String read(Box<Optional<String>> source) { return String.valueOf(map(source).block()); } }'

        expect:
        new MapperRunner().run([mapper, boxDeclaration('Box')], 'read', argument) == expected

        where:
        argument                      | expected
        'Box.of(Optional.of("a"))'    | 'Optional[a]'
        'Box.of(Optional.empty())'    | 'Optional.empty'
        'new Box<>(null)'             | 'null'
    }

    def '#source using a method that accepts null, to Mono, of #argument gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "value", source = "in.value", ' +
                'using = "show") Out map(In in); default String show(@Nullable String s) { return "[" + s + "]"; } }'
        def in_ = "public class In { private final ${source} value; public In(${source} value) { this.value = value; } " +
                "public ${source} getValue() { return value; } }"

        expect:
        new MapperRunner().run([qualified(mapper), qualified(in_), outOf(qualified('Mono<String>'))], 'map',
                qualified("new In(${argument})")) == expected

        where:
        source                   | argument         | expected
        'Mono<String>'           | 'Mono.just("a")' | 'Mono[[a]]'
        'Mono<String>'           | 'Mono.empty()'   | 'Mono[null]'
        '@Nullable Mono<String>' | 'null'           | 'Mono[null]'
        '@Nullable String'       | 'null'           | 'Mono[[null]]'
        'Optional<String>'       | 'Optional.empty()' | 'Mono[[null]]'
    }

    private static String boxDeclaration(String type) {
        "public class ${type}<T> { private final T value; public ${type}(T value) { this.value = value; } " +
                "public static <T> ${type}<T> of(T value) { return new ${type}<>(value); } " +
                "public static <T> ${type}<T> ofNullable(T value) { return new ${type}<>(value); } " +
                'public T orNull() { return value; } ' +
                "public String toString() { return \"${type}[\" + value + \"]\"; } }"
    }

    private static String boxed(String type, String argument) {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "value", source = "in.value", ' +
                'defaultValue = "d") Out map(In in); }'
        def in_ = "public class In { private final ${type}<String> value; " +
                "public In(${type}<String> value) { this.value = value; } public ${type}<String> getValue() { return value; } }"
        def out = "public class Out { private final ${type}<String> value; " +
                "public Out(${type}<String> value) { this.value = value; } " +
                'public String toString() { return value.toString(); } }'
        new MapperRunner().run([mapper, in_, out, boxDeclaration(type)], 'map', "new In(${argument})")
    }

    private static String outOf(String target) {
        "public class Out { private final ${target} value; public Out(${target} value) { this.value = value; } " +
                'public String toString() { return String.valueOf((Object) ((Object) value instanceof reactor.core.publisher.Mono ' +
                '? "Mono[" + ((reactor.core.publisher.Mono<?>) (Object) value).block() + "]" : value)); } }'
    }

    private static String qualified(String text) {
        text.replaceAll(/(@Nullable )?\b(Flux|Mono)\b/, 'reactor.core.publisher.$1$2')
    }
}
