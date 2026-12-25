# Spec Delta

## REMOVED Requirements

### Requirement: Setter assembly gates on a no-argument constructor and containment
**Reason**: The class decides how it is built.
**Migration**: See `target-construction`. A property without a supply needs `@Unset`.
