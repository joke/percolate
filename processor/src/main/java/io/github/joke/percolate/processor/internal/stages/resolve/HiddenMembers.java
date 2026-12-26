package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.internal.stages.expand.MemberAccess;
import io.github.joke.percolate.processor.internal.stages.expand.RevealingResolveCtx;
import io.github.joke.percolate.spi.ResolveCtx;
import jakarta.inject.Inject;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import javax.lang.model.element.Element;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.joining;

// Why a name that is not found would exist if the generated code could use each member. It asks the strategies again
// with the unusable members shown, so it needs no naming convention of its own, and it names the members without which
// the strategies do not find the name.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class HiddenMembers {

    private final MemberAccess access;

    @VisibleForTesting
    Optional<String> reason(final ResolveCtx ctx, final Predicate<ResolveCtx> finds) {
        if (!(ctx instanceof RevealingResolveCtx)) {
            return Optional.empty();
        }
        final var revealing = (RevealingResolveCtx) ctx;
        final var asked = new LinkedHashSet<Element>();
        if (!finds.test(revealing.revealing(member -> isShown(member, asked)))) {
            return Optional.empty();
        }
        return Optional.of(needed(revealing, finds, asked).stream()
                        .map(access::reason)
                        .collect(joining(" and ")))
                .filter(reason -> !reason.isEmpty());
    }

    // Shows each member, also one that is asked for again, and records it.
    @VisibleForTesting
    boolean isShown(final Element member, final Set<Element> asked) {
        asked.add(member);
        return true;
    }

    // The members of asked that finds needs: one is dropped if the name is still found without it.
    @VisibleForTesting
    List<Element> needed(final RevealingResolveCtx ctx, final Predicate<ResolveCtx> finds, final Set<Element> asked) {
        final var kept = new LinkedHashSet<>(asked);
        asked.forEach(member -> drop(ctx, finds, kept, member));
        return List.copyOf(kept);
    }

    @VisibleForTesting
    void drop(
            final RevealingResolveCtx ctx,
            final Predicate<ResolveCtx> finds,
            final Set<Element> kept,
            final Element member) {
        kept.remove(member);
        if (!finds.test(ctx.revealing(kept::contains))) {
            kept.add(member);
        }
    }
}
