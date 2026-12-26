package io.github.joke.percolate.spi.builtins.subtype;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Branch;
import io.github.joke.percolate.spi.BranchBody;
import io.github.joke.percolate.spi.BranchRenderContext;
import io.github.joke.percolate.spi.ResolveCtx;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.SwitchStyle.CLASSIC;
import static io.github.joke.percolate.spi.builtins.SwitchStyles.configured;
import static io.github.joke.percolate.spi.builtins.SwitchStyles.level;
import static io.github.joke.percolate.spi.builtins.SwitchStyles.parse;

// The statements of a selection by subtype: a switch over the types from Java 21, instanceof with a variable from Java
// 16, and before that instanceof with a cast. percolate.switch.style=classic prevents the switch.
class SubtypeRendering {

    // The first versions with type patterns in a switch, and in instanceof.
    private static final int SWITCH_PATTERNS = 21;
    private static final int INSTANCEOF_PATTERNS = 16;

    @VisibleForTesting
    CodeBlock render(final BranchRenderContext context, final ResolveCtx ctx) {
        final var level = level(context.sourceVersion());
        final var style = parse(configured(ctx));
        if (level >= SWITCH_PATTERNS && style != CLASSIC) {
            return typeSwitch(context);
        }
        return tests(context, level >= INSTANCEOF_PATTERNS);
    }

    @VisibleForTesting
    CodeBlock typeSwitch(final BranchRenderContext context) {
        final var builder = CodeBlock.builder()
                .add("return switch ($L) {\n", context.source())
                .indent();
        context.branches()
                .forEach(branch -> builder.add(
                        arm(CodeBlock.of("case $T $N", branch.getType(), branch.getVariable()), branch.getBody())));
        context.otherwise().ifPresent(body -> builder.add(arm(CodeBlock.of("default"), body)));
        return builder.unindent().add("};\n").build();
    }

    // A body without local variables is one expression, else a block that yields.
    @VisibleForTesting
    CodeBlock arm(final CodeBlock label, final BranchBody body) {
        if (body.getDeclarations().isEmpty()) {
            return CodeBlock.builder()
                    .addStatement("$L -> $L", label, body.getValue())
                    .build();
        }
        return CodeBlock.builder()
                .add("$L -> {\n", label)
                .indent()
                .add(body.getDeclarations())
                .addStatement("yield $L", body.getValue())
                .unindent()
                .add("}\n")
                .build();
    }

    @VisibleForTesting
    CodeBlock tests(final BranchRenderContext context, final boolean isPattern) {
        final var builder = CodeBlock.builder();
        context.branches().forEach(branch -> builder.add(test(context.source(), branch, isPattern)));
        builder.add(context.otherwise().map(this::returned).orElseGet(this::unknown));
        return builder.build();
    }

    @VisibleForTesting
    CodeBlock test(final CodeBlock source, final Branch branch, final boolean isPattern) {
        final var builder = CodeBlock.builder();
        if (isPattern) {
            builder.add("if ($L instanceof $T $N) {\n", source, branch.getType(), branch.getVariable())
                    .indent();
        } else {
            builder.add("if ($L instanceof $T) {\n", source, branch.getType())
                    .indent()
                    .add(branch.getCast());
        }
        return builder.add(returned(branch.getBody())).unindent().add("}\n").build();
    }

    @VisibleForTesting
    CodeBlock returned(final BranchBody body) {
        return CodeBlock.builder()
                .add(body.getDeclarations())
                .addStatement("return $L", body.getValue())
                .build();
    }

    // Only a subtype that was added to a sealed type after the mapper was compiled arrives here.
    @VisibleForTesting
    CodeBlock unknown() {
        return CodeBlock.builder()
                .addStatement("throw new $T($S)", IllegalStateException.class, "Unexpected subtype")
                .build();
    }
}
