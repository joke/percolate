# Design

## Context

The discovery reads the annotations of the abstract methods only. The processor itself knows no mapping annotation: each `DirectiveReader` translates its own annotations into calls on a `DirectiveSink`. The methods with a body are already indexed as conversion methods.

## Goals / Non-Goals

**Goals:**

- Each ignored mapping annotation on a method of the mapper is one clear error.
- The rule also applies to annotations of third-party readers.

**Non-Goals:**

- The methods of a type in `uses` are not checked. Such a type is not the mapper that percolate generates.
- Annotations on fields, constructors or types are not checked. The compiler refuses them already.

## Decisions

### D1: The readers decide what is a declaration

A new stage gives each method with a body to all readers and looks at the sink. The method is refused if the sink has a binding, an input, a named method, an unset name, a branch or a rejection. A scope input alone is allowed. Thus the processor still names no annotation. This is no shift in the architecture.

```mermaid
flowchart LR
    M[Methods of the mapper] --> B{Has a body?}
    B -- no --> G[Discovery as before]
    B -- yes --> R[All readers fill a sink]
    R --> S{More than scope inputs?}
    S -- no --> C[Conversion method as before]
    S -- yes --> E[Error at the method]
```

Alternative: a list of annotation names in the processor. Rejected, because it breaks the rule that only readers know annotations, and it would not see annotations of other libraries.

### D2: One error for each method

The error has the position of the method and names all its mapping annotations together. A rejection of a reader on such a method is not reported on its own: if the author corrects the annotation, it still has no effect.

### D3: The error belongs to the method

The errors of the other methods of the mapper are still reported. The error is permanent, because a later round cannot change it.

### D4: Inherited methods are checked

An abstract method that the mapper inherits is read with its annotations, so an inherited method with a body follows the same rule. A method that is overridden is not a method of the mapper, so its annotations are no error.

## Risks / Trade-offs

- [An inherited method comes from a library that the author cannot change] → The author overrides the method in the mapper.
- [A third-party reader rejects a method for a reason that only concerns a parameter] → The error text is then not exact. No built-in reader does this.
