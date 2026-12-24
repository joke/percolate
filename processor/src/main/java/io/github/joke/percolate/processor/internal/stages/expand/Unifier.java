package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.PortType;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// Matches one PortType template against one concrete TypeMirror source, recording each variable it binds
// (design D4 of change decompose-engine-stages). A PortType.Concrete leaf matches by isSameType; a PortType.Var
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
            return ctx.isSameType(((PortType.Concrete) template).getUse().getType(), source.getType());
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
            return ctx.isSameType(existing.getType(), source.getType());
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
        if (!matchesErasure(template, source)) {
            return false;
        }
        final var templateArgs = template.getArgs();
        for (var i = 0; i < templateArgs.size(); i++) {
            if (!unify(templateArgs.get(i), source.argument(i), bindings, depth + 1, refusals)) {
                return false;
            }
        }
        return true;
    }

    // static (not an instance method): unifyApp is exercised through a Spy in UnifierSpec to isolate the
    // self-recursive unify() call, and a static call bypasses the spy's interaction recording entirely — unlike
    // an instance helper, which would show up as an extra untracked interaction under strict `0 * _` mocking.
    // Whether source is declared, erases to template's erasure, and has as many type arguments.
    @VisibleForTesting
    boolean matchesErasure(final PortType.App template, final TypeUse source) {
        return ctx.isDeclared(source.getType())
                && ctx.isSameType(
                        ctx.erasure(source.getType()),
                        ctx.erasure(template.getErasure().asType()))
                && source.getArguments().size() == template.getArgs().size();
    }

    // Restrict-v1 policy: a variable matches only an invariant reference argument; never a wildcard/type-variable.
    @VisibleForTesting
    boolean isGroundable(final TypeUse source) {
        return ctx.isDeclared(source.getType()) || ctx.isArray(source.getType());
    }
}
