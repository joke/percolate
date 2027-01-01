package io.github.joke.percolate.builtins.roles;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.accessor.Accessor;
import io.github.joke.percolate.spi.accessor.Read;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.construction.Construction;
import io.github.joke.percolate.spi.construction.Shape;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.conversion.Answer;
import io.github.joke.percolate.spi.conversion.Conversion;
import io.github.joke.percolate.spi.conversion.ConversionAnswer;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;

/**
 * Has each role that can be combined, so a method or a nested type that two roles share stops the compilation of the
 * tests. It is registered nowhere. A presence type is the one role that is not here, because it excludes a sequence.
 */
public final class EveryRoleFixture
        implements Conversion, Construction, Accessor, Sequence, TextForm, DirectiveReader, RuleStrategy {

    @Override
    public Stream<ConversionAnswer> conversions(final Goal goal, final ResolveCtx ctx) {
        return Stream.empty();
    }

    @Override
    public Stream<Shape> constructions(final TypeUse target, final ResolveCtx ctx) {
        return Stream.empty();
    }

    @Override
    public Stream<Read> accessors(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        return Stream.empty();
    }

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        return Stream.empty();
    }

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {}

    @Override
    public String typeName() {
        return "test.Nothing";
    }

    @Override
    public String intermediate() {
        return "stream";
    }

    @Override
    public Optional<Codegen> close(final String intermediate, final TypeUse target, final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    public Codegen wrap(final TypeUse target, final ResolveCtx ctx) {
        return CodeContext::value;
    }

    @Override
    public boolean matches(final TypeUse type, final ResolveCtx ctx) {
        return false;
    }

    @Override
    public Optional<CodeBlock> literal(final String text, final TypeUse type, final ResolveCtx ctx) {
        return Optional.empty();
    }
}
