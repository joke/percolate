# Spec Delta

## MODIFIED Requirements

### Requirement: Two forms for one type are an error

If more than one form is for the type of a mapping, and no other route exists, the compilation SHALL fail, and the error SHALL name the forms. The order of the processor path SHALL have no effect. Percolate SHALL NOT read the text as a different type and convert the result to this type. A strategy SHALL need no code for two forms. A type that no mapper uses SHALL cause no error.

#### Scenario: A second form for a built-in type
- **WHEN** a module has a form for `Locale`, and a `String` feeds a `Locale`
- **THEN** the compilation fails, and the error names both forms

#### Scenario: A narrower number
- **WHEN** two forms are for `int`, and a `String` feeds an `int`
- **THEN** the compilation fails, and the generated code does not parse a `byte`

#### Scenario: A constant
- **WHEN** two forms are for `Locale`, and a `constant` feeds a `Locale`
- **THEN** the compilation fails, and the error names both forms and does not call the text wrong

#### Scenario: A method beside two forms
- **WHEN** the same mapper has the method `Locale parse(String tag)`
- **THEN** the mapper compiles and calls `parse`

## REMOVED Requirements

### Requirement: A method for the pair is not replaced

**Reason**: The rule applies to each conversion now.

**Migration**: See "A method for the pair excludes each conversion" in `mapping-structure`.
