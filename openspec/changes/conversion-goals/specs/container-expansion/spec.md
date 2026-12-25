# Spec Delta

## REMOVED Requirements

### Requirement: Containers helper
**Reason**: No module uses it.
**Migration**: Use the methods of `ResolveCtx`.

### Requirement: Element mapping is a functor lift grounded by matching
**Reason**: There are no type variables.
**Migration**: A container states a function for each element, see `expansion-strategy-spi`.

### Requirement: Scope-ownership invariant for containers
**Reason**: There are no scopes.
**Migration**: None.
