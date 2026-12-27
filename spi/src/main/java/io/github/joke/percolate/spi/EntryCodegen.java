package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;

/**
 * The code of a {@link Rule} that converts two contents of its source, a key and a value, such as the entries of a map.
 * The engine holds no syntax of such a type: this code says how a key and a value are read from an entry, and how the
 * converted ones become the result.
 *
 * <p>The engine asks in this order. It selects a name for the entry that is new in the method, and asks {@link #key} and
 * {@link #value} how the two are read. Then it renders the conversion of each on its own, and calls {@link #weave} with
 * the two bodies.
 *
 * <p>Each name that the code declares comes from the {@link EntryRenderContext}: Java does not permit a lambda parameter
 * with the name of a variable around it.
 */
public interface EntryCodegen extends Codegen {

    /** The key that is read from the variable {@code entry}. It can stand more than one time in the generated code. */
    CodeBlock key(String entry);

    /** The value that is read from the variable {@code entry}. It can stand more than one time in the generated code. */
    CodeBlock value(String entry);

    /**
     * The complete expression of the result. As for a {@link ScopeCodegen}, prefix each leading {@code .} of a chain
     * with JavaPoet's {@code $Z} wrap marker.
     */
    CodeBlock weave(EntryRenderContext context);
}
