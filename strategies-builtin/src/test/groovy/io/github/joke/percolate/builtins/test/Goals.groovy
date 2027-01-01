package io.github.joke.percolate.builtins.test

import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.type.TypeUse

import javax.lang.model.type.TypeMirror

/**
 * Builds the goals that the engine gives to a strategy, for unit specs that ask one strategy on its own. A goal states
 * the target, the source if there is one, and the options of the mapping.
 */
final class Goals {

    private Goals() {
    }

    /** A goal for {@code target} without a source and without options. */
    static Goal forTarget(final TypeMirror target, final Nullability targetNullness = Nullability.NON_NULL) {
        demanding(new TypeUse(target, targetNullness, []))
    }

    /** A goal for {@code target}, from {@code source} if it is given. */
    static Goal demanding(final TypeUse target, final TypeUse source = null) {
        goal(target, [], source)
    }

    /** A goal for {@code target} with the option {@code constant}. */
    static Goal withConstant(final TypeMirror target, final String constant,
                             final Nullability targetNullness = Nullability.NON_NULL) {
        goal(new TypeUse(target, targetNullness, []), [scalar('constant', constant)])
    }

    /** A goal for {@code target}, with the option {@code defaultValue} if it is given. */
    static Goal crossing(final TypeMirror target, final String defaultValue = null,
                         final Nullability targetNullness = Nullability.NON_NULL) {
        goal(new TypeUse(target, targetNullness, []),
                defaultValue == null ? [] : [scalar('defaultValue', defaultValue)])
    }

    /** A goal for {@code target} with the option {@code format}, and {@code zone} if it is given. */
    static Goal withFormat(final TypeMirror target, final String format, final String zone = null,
                           final Nullability targetNullness = Nullability.NON_NULL) {
        goal(new TypeUse(target, targetNullness, []),
                [scalar('format', format)] + (zone == null ? [] : [scalar('zone', zone)]))
    }

    /** A goal for {@code target} with the option {@code zone} and no {@code format}. */
    static Goal withZone(final TypeMirror target, final String zone) {
        goal(TypeUse.nonNull(target), [scalar('zone', zone)])
    }

    /** A goal for {@code target} with the given {@code @MapEnum} entries. */
    static Goal withEnumOverrides(final TypeMirror target, final List<DirectiveInput> enumOverrides) {
        goal(TypeUse.nonNull(target), enumOverrides)
    }

    /** A scalar {@link DirectiveInput} under {@code key}. */
    static DirectiveInput scalar(final String key, final String value) {
        DirectiveInput.scalar(key, value, Subjects.none())
    }

    private static Goal goal(final TypeUse wanted, final List<DirectiveInput> given, final TypeUse from = null) {
        new Goal() {
            TypeUse target() { wanted }

            Optional<TypeUse> source() { Optional.ofNullable(from) }

            List<DirectiveInput> options() { given }
        }
    }
}
