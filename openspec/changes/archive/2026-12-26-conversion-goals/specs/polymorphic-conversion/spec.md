# Spec Delta

## REMOVED Requirements

### Requirement: A port type may carry a type variable
**Reason**: A strategy knows the source and writes concrete types, so there are no type variables.
**Migration**: A strategy reads the element type from the source of the goal, see `expansion-strategy-spi`.

### Requirement: Type-variable ports are sourced by grounding-by-match, never by abstract demand
**Reason**: A strategy knows the source and writes concrete types, so there are no type variables.
**Migration**: A strategy reads the element type from the source of the goal, see `expansion-strategy-spi`.

### Requirement: Grounding-by-match is a type-system mechanic, agnostic of any SPI
**Reason**: A strategy knows the source and writes concrete types, so there are no type variables.
**Migration**: A strategy reads the element type from the source of the goal, see `expansion-strategy-spi`.

### Requirement: Element mapping is a functor lift over an author-declared intermediate
**Reason**: A strategy knows the source and writes concrete types, so there are no type variables.
**Migration**: A strategy reads the element type from the source of the goal, see `expansion-strategy-spi`.

### Requirement: The engine invents no bridges
**Reason**: A strategy knows the source and writes concrete types, so there are no type variables.
**Migration**: A strategy reads the element type from the source of the goal, see `expansion-strategy-spi`.

### Requirement: Type-variable instantiation terminates
**Reason**: A strategy knows the source and writes concrete types, so there are no type variables.
**Migration**: A strategy reads the element type from the source of the goal, see `expansion-strategy-spi`.

### Requirement: A type variable takes the nullness of its match
**Reason**: A strategy knows the source and writes concrete types, so there are no type variables.
**Migration**: A strategy reads the element type from the source of the goal, see `expansion-strategy-spi`.

### Requirement: A template matches the supertype of a source
**Reason**: A strategy knows the source and writes concrete types, so there are no type variables.
**Migration**: A strategy reads the element type from the source of the goal, see `expansion-strategy-spi`.
