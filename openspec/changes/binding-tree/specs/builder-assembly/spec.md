# Spec Delta

## REMOVED Requirements

### Requirement: Builder assembly gates on a subset of declared children
**Reason**: The class decides how it is built.
**Migration**: See `target-construction`. A property without a supply needs `@Unset`.

### Requirement: Assembly forms are arbitrated by a ranked, priced preference
**Reason**: The class decides how it is built.
**Migration**: See `target-construction`.

### Requirement: Each builder convention has a rank
**Reason**: The order of the conventions is fixed and has no weight.
**Migration**: See `target-construction`.


### Requirement: Builder assembly is documented with a worked example
**Reason**: The page describes the preference and the subset rule.
**Migration**: See `user-manual`, "The manual shows how a target is built".
