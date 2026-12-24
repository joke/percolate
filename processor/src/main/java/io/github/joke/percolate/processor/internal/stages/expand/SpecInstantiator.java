package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.ChildScopeSpec;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.PortType;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Map;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.OperationSpec.mapping;
import static java.util.stream.Collectors.toUnmodifiableList;

// Substitutes one binding map across a spec's ports and child scope, producing a fully-concrete OperationSpec
// (design D4 of change decompose-engine-stages, decomposed out of Grounding's instantiate family). .ground
// recurses over a PortType.App's nested argument shapes — the sole genuine self-recursion in this collaborator,
// isolated in its spec with a Spy.
@RequiredArgsConstructor
final class SpecInstantiator {

    private final ResolveCtx ctx;

    // spec with every template port and the child scope substituted by bindings.
    @VisibleForTesting
    OperationSpec instantiate(final OperationSpec spec, final Map<Integer, TypeUse> bindings) {
        final var ports =
                spec.getPorts().stream().map(port -> groundPort(port, bindings)).collect(toUnmodifiableList());
        final var childScope = spec.getChildScope().map(child -> groundChild(child, bindings));
        if (childScope.isPresent()) {
            return mapping(
                            spec.getLabel(),
                            spec.getCodegen(),
                            spec.getWeight(),
                            ports,
                            spec.getOutput(),
                            childScope.get())
                    .withConsumed(spec.getConsumed())
                    .withMemberRequests(spec.getMemberRequests());
        }
        if (spec.isPartial()) {
            return OperationSpec.ofPartial(
                            spec.getLabel(), spec.getCodegen(), spec.getWeight(), ports, spec.getOutput())
                    .withConsumed(spec.getConsumed())
                    .withMemberRequests(spec.getMemberRequests());
        }
        return OperationSpec.of(spec.getLabel(), spec.getCodegen(), spec.getWeight(), ports, spec.getOutput())
                .withConsumed(spec.getConsumed())
                .withMemberRequests(spec.getMemberRequests());
    }

    // port with its template substituted by bindings, or port unchanged when it has none.
    @VisibleForTesting
    Port groundPort(final Port port, final Map<Integer, TypeUse> bindings) {
        final var template = port.getTemplate();
        if (template == null) {
            return port;
        }
        // Preserve the original port's axes and binding name: grounding produces a concrete port, never resets them.
        return new Port(
                port.getName(),
                ground(template, bindings).withNullness(port.getUse().getNullness()),
                null,
                port.isSubTarget(),
                port.getSelector(),
                port.getOnMiss(),
                port.getBindingName());
    }

    // child with its element-in/out templates (if any) substituted by bindings.
    @VisibleForTesting
    ChildScopeSpec groundChild(final ChildScopeSpec child, final Map<Integer, TypeUse> bindings) {
        final var elementIn = groundOr(child.getElementInTemplate(), child.getElementIn(), bindings);
        final var elementOut = groundOr(child.getElementOutTemplate(), child.getElementOut(), bindings);
        return new ChildScopeSpec(elementIn, elementOut, null, null, child.isOwnerBinding());
    }

    // concrete when template is null, else template substituted by bindings. An element has the nullness of the match.
    @VisibleForTesting
    TypeUse groundOr(final @Nullable PortType template, final TypeUse concrete, final Map<Integer, TypeUse> bindings) {
        return template == null ? concrete : ground(template, bindings);
    }

    // The concrete TypeUse template denotes once every variable is substituted by bindings.
    @VisibleForTesting
    TypeUse ground(final PortType template, final Map<Integer, TypeUse> bindings) {
        if (template instanceof PortType.Concrete) {
            return ((PortType.Concrete) template).getUse();
        }
        if (template instanceof PortType.Var) {
            return groundVar((PortType.Var) template, bindings);
        }
        // PortType is a closed pseudo-sealed hierarchy (Concrete/Var/App): having excluded the first two, this is App.
        final var app = (PortType.App) template;
        final var args =
                app.getArgs().stream().map(arg -> ground(arg, bindings)).collect(toUnmodifiableList());
        final var types = args.stream().map(TypeUse::getType).toArray(TypeMirror[]::new);
        return new TypeUse(ctx.declaredType(app.getErasure(), types), NON_NULL, args);
    }

    @VisibleForTesting
    TypeUse groundVar(final PortType.Var template, final Map<Integer, TypeUse> bindings) {
        final var bound = bindings.get(template.getIndex());
        if (bound == null) {
            throw new IllegalStateException("Ungrounded type variable while instantiating: " + template);
        }
        return bound;
    }
}
