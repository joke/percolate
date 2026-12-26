package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.spi.ResolveCtx;
import java.util.function.Predicate;
import javax.lang.model.element.Element;

// A ResolveCtx that can show members that the generated class cannot use. Only the text of an error asks for this: if a
// name exists only as such a member, the error says so.
public interface RevealingResolveCtx extends ResolveCtx {

    // The same context, which also gives each unusable member whose declaration revealed accepts.
    ResolveCtx revealing(Predicate<Element> revealed);

    // Why the member cannot be used.
    String reason(Element member);
}
