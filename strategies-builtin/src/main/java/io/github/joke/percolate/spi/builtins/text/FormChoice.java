package io.github.joke.percolate.spi.builtins.text;

import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.TextForm;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.joining;

// What a strategy does with the forms of a type: it goes on without one, it uses one, and it refuses two. The order of
// the processor path never decides between two.
@NoArgsConstructor
public final class FormChoice {

    private static final int ONE = 1;

    public <A extends Answer> Stream<A> choose(
            final List<TextForm> forms,
            final TypeMirror type,
            final Subject subject,
            final ResolveCtx ctx,
            final Function<Refusal, A> two,
            final Supplier<Stream<A>> none,
            final Function<TextForm, Stream<A>> one) {
        if (forms.size() > ONE) {
            return Stream.of(two.apply(Refusal.of(subject, clash(forms, type, ctx))
                    .correcting("Remove one of them from the processor path")));
        }
        return forms.isEmpty() ? none.get() : one.apply(forms.get(0));
    }

    @VisibleForTesting
    String clash(final List<TextForm> forms, final TypeMirror type, final ResolveCtx ctx) {
        final var names = forms.stream().map(form -> form.getClass().getName()).collect(joining(" and "));
        return "percolate finds more than one form for the text of " + ctx.simpleName(type) + ": " + names;
    }
}
