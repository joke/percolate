package io.github.joke.percolate.spi.builtins.subtype;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Body;
import io.github.joke.percolate.spi.CodeContext;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.Map;
import javax.lang.model.type.TypeMirror;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.SwitchStyle.CLASSIC;
import static io.github.joke.percolate.spi.builtins.SwitchStyles.configured;
import static io.github.joke.percolate.spi.builtins.SwitchStyles.level;
import static io.github.joke.percolate.spi.builtins.SwitchStyles.parse;

// The statements of a selection by subtype: a switch over the types from Java 21, instanceof with a variable from Java
// 16, and before that instanceof with a cast. percolate.switch.style=classic prevents the switch.
class SubtypeRendering {

    // The first versions with type patterns in a switch, and in instanceof.
    private static final int SWITCH_PATTERNS = 21;
    private static final int INSTANCEOF_PATTERNS = 16;

    private static final String OTHERWISE = "otherwise";

    // branches has the name of each branch premise and its subtype, in the order of the tests.
    @VisibleForTesting
    CodeBlock render(
            final CodeContext code,
            final Map<String, TypeMirror> branches,
            final boolean hasOtherwise,
            final ResolveCtx ctx) {
        final var level = level(code.sourceVersion());
        final var style = parse(configured(ctx));
        if (level >= SWITCH_PATTERNS && style != CLASSIC) {
            return typeSwitch(code, branches, hasOtherwise);
        }
        return tests(code, branches, hasOtherwise, level >= INSTANCEOF_PATTERNS);
    }

    @VisibleForTesting
    CodeBlock typeSwitch(final CodeContext code, final Map<String, TypeMirror> branches, final boolean hasOtherwise) {
        final var builder =
                CodeBlock.builder().add("return switch ($L) {\n", code.value()).indent();
        for (final var branch : branches.entrySet()) {
            final var body = code.body(branch.getKey());
            builder.add(arm(CodeBlock.of("case $T $N", branch.getValue(), body.variable()), body));
        }
        if (hasOtherwise) {
            builder.add(arm(CodeBlock.of("default"), code.body(OTHERWISE)));
        }
        return builder.unindent().add("};\n").build();
    }

    @VisibleForTesting
    CodeBlock arm(final CodeBlock label, final Body body) {
        if (body.declarations().isEmpty()) {
            return CodeBlock.builder()
                    .addStatement("$L -> $L", label, body.value())
                    .build();
        }
        return CodeBlock.builder()
                .add("$L -> {\n", label)
                .indent()
                .add(body.declarations())
                .addStatement("yield $L", body.value())
                .unindent()
                .add("}\n")
                .build();
    }

    @VisibleForTesting
    CodeBlock tests(
            final CodeContext code,
            final Map<String, TypeMirror> branches,
            final boolean hasOtherwise,
            final boolean isPattern) {
        final var builder = CodeBlock.builder();
        final var source = code.value();
        branches.forEach((name, type) -> builder.add(test(code, source, type, code.body(name), isPattern)));
        builder.add(hasOtherwise ? returned(code.body(OTHERWISE)) : unknown());
        return builder.build();
    }

    @VisibleForTesting
    CodeBlock test(
            final CodeContext code,
            final CodeBlock source,
            final TypeMirror type,
            final Body body,
            final boolean isPattern) {
        final var builder = CodeBlock.builder();
        if (isPattern) {
            builder.add("if ($L instanceof $T $N) {\n", source, type, body.variable())
                    .indent();
        } else {
            builder.add("if ($L instanceof $T) {\n", source, type)
                    .indent()
                    .add(code.local(type, body.variable(), CodeBlock.of("($T) $L", type, source)));
        }
        return builder.add(returned(body)).unindent().add("}\n").build();
    }

    @VisibleForTesting
    CodeBlock returned(final Body body) {
        return CodeBlock.builder()
                .add(body.declarations())
                .addStatement("return $L", body.value())
                .build();
    }

    @VisibleForTesting
    CodeBlock unknown() {
        return CodeBlock.builder()
                .addStatement("throw new $T($S)", IllegalStateException.class, "Unexpected subtype")
                .build();
    }
}
