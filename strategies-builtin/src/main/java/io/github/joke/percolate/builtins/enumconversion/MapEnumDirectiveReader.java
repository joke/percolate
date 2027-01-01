package io.github.joke.percolate.builtins.enumconversion;

import com.google.auto.service.AutoService;
import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.Ambient;
import io.github.joke.percolate.MapEnum;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import io.github.joke.percolate.spi.directive.Reversal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.AnnotationEntries.entriesOf;
import static io.github.joke.percolate.builtins.AnnotationEntries.writtenMembers;
import static io.github.joke.percolate.spi.directive.DirectiveInput.structured;
import static io.github.joke.percolate.spi.directive.Reversal.refused;
import static io.github.joke.percolate.spi.directive.Reversal.replacedBy;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static javax.lang.model.element.ElementKind.ENUM_CONSTANT;

// Reads a method's @MapEnum/@MapEnumList declarations into one repeated, structured "enum" input per entry,
// attached at the empty root target path — @MapEnum is method-level, in effect only for a conversion method's
// own return value (design D4/D7 of change decouple-engine-from-strategy-semantics). Unlike @Map, both members
// are mandatory (no default), so there is no presence decision.
@CoverageIgnore
@AutoService(Extension.class)
@NoArgsConstructor
public final class MapEnumDirectiveReader implements DirectiveReader {

    private static final String SOURCE = "source";
    private static final String TARGET = "target";
    private static final String ENUM_KEY = "@MapEnum";
    private static final List<String> ROOT_PATH = List.of();

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        final var entries = entriesOf(MapEnum.class, method);
        if (entries.isEmpty()) {
            return;
        }
        final var declared = entries.stream()
                .map(mirror -> writtenMembers(mirror).get(SOURCE))
                .map(value -> requireNonNull(value).getValue().toString())
                .collect(toUnmodifiableSet());
        final var constants = sourceConstants(method);
        entries.forEach(mirror -> sink.input(ROOT_PATH, toInput(method, mirror, constants, declared)));
    }

    // The constants of the parameter that is not @Ambient, or none if they cannot be seen, as for a type variable.
    @VisibleForTesting
    Set<String> sourceConstants(final ExecutableElement method) {
        return method.getParameters().stream()
                .filter(parameter -> parameter.getAnnotation(Ambient.class) == null)
                .map(VariableElement::asType)
                .filter(DeclaredType.class::isInstance)
                .flatMap(type -> ((DeclaredType) type).asElement().getEnclosedElements().stream())
                .filter(member -> member.getKind() == ENUM_CONSTANT)
                .map(member -> member.getSimpleName().toString())
                .collect(toUnmodifiableSet());
    }

    @VisibleForTesting
    DirectiveInput toInput(
            final ExecutableElement method,
            final AnnotationMirror mirror,
            final Set<String> constants,
            final Set<String> declared) {
        final var written = writtenMembers(mirror);
        final var targetValue = requireNonNull(written.get(TARGET));
        final var from = requireNonNull(written.get(SOURCE)).getValue().toString();
        final var to = targetValue.getValue().toString();
        final var subject = Subjects.of(method, mirror, targetValue);
        return entry(from, to, subject).withReversal(Optional.of(reversal(from, to, subject, constants, declared)));
    }

    // One entry, which a target can have one time for each source constant.
    @VisibleForTesting
    DirectiveInput entry(final String from, final String to, final Subject subject) {
        return structured(ENUM_KEY, Map.of(SOURCE, from, TARGET, to), subject).withSlot(from);
    }

    // The reverse is the exchanged entry. It would replace the constant that goes to the target by its name too, so
    // that a value would go to the wrong constant without a message.
    @VisibleForTesting
    Reversal reversal(
            final String from,
            final String to,
            final Subject subject,
            final Set<String> constants,
            final Set<String> declared) {
        final var line = "@MapEnum(source = \"" + from + "\", target = \"" + to + "\") cannot be reversed, because ";
        final var remedy = ". Add @MapEnum(source = \"" + to + "\", target = ...) to this method";
        if (constants.isEmpty()) {
            return refused(to, line + "the constants of the source are not known here" + remedy);
        }
        return constants.contains(to) && !declared.contains(to)
                ? refused(to, line + to + " also goes to " + to + " by its name" + remedy)
                : replacedBy(entry(to, from, subject));
    }
}
