package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.lib.javapoet.NameAllocator;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.declaration.UsedTypeDescriptor;
import io.github.joke.percolate.processor.declaration.UsedTypeReader;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.UsedType;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.lang.Character.toLowerCase;
import static java.lang.String.join;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;

// Reads the uses declaration of a mapper, reports what percolate cannot use, and fixes the field name of each used
// type: the call receiver needs it during expansion, before the class members are named. Every error is permanent.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class DiscoverUsedTypesStage implements Stage {

    private final UsedTypeReader reader;
    private final UsedTypeCycleFinder cycleFinder;

    @Override
    public void run(final MapperContext ctx) {
        final var mapperType = ctx.getMapperType();
        final var declared = new LinkedHashMap<String, UsedTypeDescriptor>();
        reader.declared(mapperType).forEach(used -> declared.putIfAbsent(used.getName(), used));
        if (declared.isEmpty()) {
            return;
        }
        declared.values().forEach(used -> problem(used)
                .ifPresent(
                        problem -> ctx.report(error(used.getPosition(), problem).asPermanent())));
        final var names = new NameAllocator();
        ctx.setUsedTypes(declared.values().stream()
                .filter(used -> problem(used).isEmpty())
                .map(used -> usedType(used, names))
                .collect(toUnmodifiableList()));
        reportCycle(ctx, mapperType.getQualifiedName().toString());
    }

    // Why percolate cannot use this type, or empty when it can.
    @VisibleForTesting
    Optional<String> problem(final UsedTypeDescriptor used) {
        if (used.getElement() == null) {
            return Optional.of("used type " + used.getName() + " is not a class or an interface");
        }
        if (used.isGeneric()) {
            return Optional.of("used type " + used.getName() + " declares type parameters");
        }
        return Optional.empty();
    }

    @VisibleForTesting
    UsedType usedType(final UsedTypeDescriptor used, final NameAllocator names) {
        final var simpleName = used.getSimpleName();
        final var fieldName = names.newName(toLowerCase(simpleName.charAt(0)) + simpleName.substring(1));
        return new UsedType(requireNonNull(used.getElement()), fieldName, used.isMapper(), used.getPosition());
    }

    @VisibleForTesting
    void reportCycle(final MapperContext ctx, final String mapperName) {
        final var cycle = cycleFinder.cycleThrough(mapperName, ctx.getMapperType());
        if (!cycle.isEmpty()) {
            ctx.report(error(none(), "cyclic uses declaration between " + join(", ", cycle))
                    .asPermanent());
        }
    }
}
