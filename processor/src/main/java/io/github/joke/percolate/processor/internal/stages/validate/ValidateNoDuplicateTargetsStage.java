package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.Signatures;
import jakarta.inject.Inject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static java.lang.String.join;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toUnmodifiableList;

// Two bindings at one target path are an error (design D7 of change decouple-engine-from-strategy-semantics)
// regardless of which io.github.joke.percolate.spi.directive.DirectiveReader declared them — a property of the sink,
// not
// of any annotation.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ValidateNoDuplicateTargetsStage implements Stage {

    @Override
    public void run(final MapperContext ctx) {
        final var methodDirectives = ctx.getMethodDirectives();
        if (methodDirectives == null) {
            return;
        }
        methodDirectives.forEach(directives -> validate(directives, ctx));
    }

    @VisibleForTesting
    void validate(final MethodDirectives directives, final MapperContext ctx) {
        groupByTarget(directives.getBinds()).values().stream()
                .filter(binds -> binds.size() > 1)
                .forEach(binds -> reportDuplicates(binds, directives, ctx));
    }

    // The argument of a target is a duplicate exactly if its target is.
    @VisibleForTesting
    Map<String, List<Bind>> groupByTarget(final List<Bind> binds) {
        return binds.stream()
                .filter(bind -> !bind.getTargetPath().contains(ARGUMENT))
                .collect(groupingBy(bind -> join(".", bind.getTargetPath()), HashMap::new, toUnmodifiableList()));
    }

    @VisibleForTesting
    void reportDuplicates(final List<Bind> binds, final MethodDirectives directives, final MapperContext ctx) {
        binds.stream()
                .skip(1)
                .forEach(duplicate -> ctx.report(
                        directives.getMethod().getMethod(),
                        Diagnostic.error(
                                        duplicate.getSubject(),
                                        Signatures.of(directives.getMethod()) + ": "
                                                + duplicateMessage(duplicate.getTargetPath()))
                                .asPermanent()));
    }

    // The empty path is the return value itself, which has no name to quote.
    @VisibleForTesting
    String duplicateMessage(final List<String> targetPath) {
        return targetPath.isEmpty()
                ? "duplicate target: the return value has more than one source or constant"
                : "duplicate target '" + join(".", targetPath) + "'";
    }
}
