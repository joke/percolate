package io.github.joke.percolate.spi.builtins.roles;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Accessor;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.CodeContext;
import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.Construction;
import io.github.joke.percolate.spi.Conversion;
import io.github.joke.percolate.spi.ConversionAnswer;
import io.github.joke.percolate.spi.DirectiveReader;
import io.github.joke.percolate.spi.DirectiveSink;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Read;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.RuleStrategy;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.Shape;
import io.github.joke.percolate.spi.TextForm;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.type.TypeMirror;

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
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return false;
    }

    @Override
    public Optional<CodeBlock> literal(final String text, final TypeMirror type, final ResolveCtx ctx) {
        return Optional.empty();
    }
}
