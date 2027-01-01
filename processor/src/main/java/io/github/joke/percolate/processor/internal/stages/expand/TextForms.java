package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Subjects.none;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;

// The text forms of the processor path (design D2 of change move-shared-decisions-into-engine). Percolate gives the one
// form of a type. The order of the processor path never decides between two.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class TextForms {

    private static final int SINGLE_FORM = 1;

    private final List<TextForm> forms;

    // The one form for the type, or none. Two forms refuse the goal.
    @VisibleForTesting
    Optional<TextForm> one(final TypeUse type, final ResolveCtx ctx) {
        final var matching = matching(type, ctx);
        if (matching.size() > SINGLE_FORM) {
            throw refused(matching, type, ctx);
        }
        return matching.stream().findFirst();
    }

    @VisibleForTesting
    boolean hasTwo(final TypeUse type, final ResolveCtx ctx) {
        return matching(type, ctx).size() > SINGLE_FORM;
    }

    @VisibleForTesting
    List<TextForm> matching(final TypeUse type, final ResolveCtx ctx) {
        return forms.stream().filter(form -> form.matches(type, ctx)).collect(toUnmodifiableList());
    }

    // The message is the text of the refusal, so that an exception that no one catches still names the forms.
    @VisibleForTesting
    TwoTextFormsException refused(final List<TextForm> matching, final TypeUse type, final ResolveCtx ctx) {
        final var names =
                matching.stream().map(form -> form.getClass().getName()).collect(joining(" and "));
        final var text = "percolate finds more than one form for the text of " + ctx.simpleName(type) + ": " + names;
        return new TwoTextFormsException(
                text, Refusal.of(none(), text).correcting("Remove one of them from the processor path"));
    }
}
