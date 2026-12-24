package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.PortType;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// Matches one PortType template against one concrete TypeMirror source, recording each variable it binds
// (design D4 of change decompose-engine-stages). A PortType.Concrete leaf matches a source that fits it; a PortType.Var
// binds (or re-checks an existing binding), first consulting its PortType.Bound if it carries one (design D6 of
// change decouple-engine-from-strategy-semantics) — a refused grounding is recorded to refusals rather than
// instantiated; a PortType.App recurses structurally over its erasure and argument shapes — the sole genuine
// self-recursion in this collaborator (.unify &rarr; .unifyApp &rarr; .unify), isolated in its spec with a Spy.
@RequiredArgsConstructor
final class Unifier {

    // Defensive bound on nested-generic recursion; subterm bindings already bound depth structurally.
    private static final int MAX_DEPTH = 32;

    private final ResolveCtx ctx;

    // Whether template matches source at depth, recording any variable it binds.
    @VisibleForTesting
    boolean unify(
            final PortType template,
            final TypeUse source,
            final Map<Integer, TypeUse> bindings,
            final int depth,
            final List<Offer> refusals) {
        if (depth > MAX_DEPTH) {
            return false;
        }
        if (template instanceof PortType.Concrete) {
            return ctx.fits(source, ((PortType.Concrete) template).getUse());
        }
        if (template instanceof PortType.Var) {
            return bindVariable((PortType.Var) template, source, bindings, refusals);
        }
        // PortType is a closed pseudo-sealed hierarchy (Concrete/Var/App): having excluded the first two, this is App.
        return unifyApp((PortType.App) template, source, bindings, depth, refusals);
    }

    // Binds var's index to source (or confirms an existing binding is the same type); refuses a non-groundable
    // source, and refuses (recording why) a source var's own PortType.Bound rejects.
    @VisibleForTesting
    boolean bindVariable(
            final PortType.Var var,
            final TypeUse source,
            final Map<Integer, TypeUse> bindings,
            final List<Offer> refusals) {
        if (!isGroundable(source) || refusedByBound(var, source, refusals)) {
            return false;
        }
        final var index = var.getIndex();
        final var existing = bindings.get(index);
        if (existing != null) {
            return existing.equals(source);
        }
        bindings.put(index, source);
        return true;
    }

    // Whether var's own PortType.Bound rejects source, recording why to refusals.
    @VisibleForTesting
    boolean refusedByBound(final PortType.Var var, final TypeUse source, final List<Offer> refusals) {
        final var bound = var.getBound();
        if (bound == null) {
            return false;
        }
        final var refusal = bound.check(source, ctx);
        refusal.ifPresent(refusals::add);
        return refusal.isPresent();
    }

    // Whether the parameterised template matches the declared source, unifying each argument in turn.
    @VisibleForTesting
    boolean unifyApp(
            final PortType.App template,
            final TypeUse source,
            final Map<Integer, TypeUse> bindings,
            final int depth,
            final List<Offer> refusals) {
        final var described = asTemplate(template, source);
        if (described.isEmpty()) {
            return false;
        }
        final var arguments = described.get().getArguments();
        final var templateArgs = template.getArgs();
        for (var i = 0; i < templateArgs.size(); i++) {
            if (!unify(templateArgs.get(i), arguments.get(i), bindings, depth + 1, refusals)) {
                return false;
            }
        }
        return true;
    }

    // The source as the type that template names: a class that implements List<A> is a List<A>. Empty if it is no
    // subtype, or if it has other type arguments, as a raw type has.
    @VisibleForTesting
    Optional<TypeUse> asTemplate(final PortType.App template, final TypeUse source) {
        if (!ctx.isDeclared(source.getType())) {
            return Optional.empty();
        }
        return ctx.asSuper(source, template.getErasure())
                .filter(use -> use.getArguments().size() == template.getArgs().size());
    }

    // Restrict-v1 policy: a variable matches only an invariant reference argument; never a wildcard/type-variable.
    @VisibleForTesting
    boolean isGroundable(final TypeUse source) {
        return ctx.isDeclared(source.getType()) || ctx.isArray(source.getType());
    }
}
