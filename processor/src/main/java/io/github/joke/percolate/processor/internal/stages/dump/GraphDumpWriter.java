package io.github.joke.percolate.processor.internal.stages.dump;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.ProcessorOptions;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import jakarta.inject.Inject;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.processing.Filer;
import javax.lang.model.element.TypeElement;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.warning;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toUnmodifiableList;
import static javax.tools.StandardLocation.SOURCE_OUTPUT;

// The GraphViz files of a mapper: one for each method and view, if the debug option is on. A mapper that already has an
// error before the view is rendered gets none.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class GraphDumpWriter {

    private final Filer filer;
    private final ProcessorOptions options;
    private final DotRenderer renderer;

    // The text of each file of one view, by the name of the file.
    @VisibleForTesting
    Map<String, String> render(final MapperContext ctx, final String view, final Predicate<RuleNode> selected) {
        final var files = new LinkedHashMap<String, String>();
        if (!options.isDebugGraphs() || ctx.hasErrors()) {
            return files;
        }
        final var names = names(ctx.getPlans());
        final var prefix = ctx.getMapperType().getQualifiedName() + ".";
        for (var index = 0; index < names.size(); index++) {
            final var dot = renderer.render(ctx.getPlans().get(index), selected);
            files.put(prefix + names.get(index) + "." + view + ".dot", dot);
        }
        return files;
    }

    // Writes each file, and returns a warning for each one that cannot be written.
    public List<Diagnostic> write(final TypeElement mapperType, final Map<String, String> files) {
        return files.entrySet().stream()
                .map(file -> writeFile(mapperType, file.getKey(), file.getValue()))
                .flatMap(Optional::stream)
                .collect(toUnmodifiableList());
    }

    // The name of each method. Methods with equal names get a number.
    @VisibleForTesting
    List<String> names(final List<MethodPlan> plans) {
        final var simple = plans.stream()
                .map(plan -> plan.getMethod().getMethod().getSimpleName().toString())
                .collect(toUnmodifiableList());
        final var total = simple.stream().collect(groupingBy(name -> name, counting()));
        final var next = new HashMap<String, Integer>();
        return simple.stream()
                .map(name -> total.getOrDefault(name, 0L) > 1 ? numbered(name, next) : name)
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    String numbered(final String name, final Map<String, Integer> next) {
        final var count = next.merge(name, 1, Integer::sum);
        return name + "-" + (count - 1);
    }

    @VisibleForTesting
    Optional<Diagnostic> writeFile(final TypeElement mapperType, final String name, final String dot) {
        try {
            final var resource = filer.createResource(SOURCE_OUTPUT, "", name, mapperType);
            try (var writer = new OutputStreamWriter(resource.openOutputStream(), UTF_8)) {
                writer.write(dot);
            }
            return Optional.empty();
        } catch (final IOException e) {
            return Optional.of(warning(none(), "Failed to write debug graph " + name + ": " + e.getMessage()));
        }
    }
}
