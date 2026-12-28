# Spec Delta

## ADDED Requirements

### Requirement: The manual explains how to read an error

The user manual SHALL explain the parts of an error of the search, list each code with its meaning and its usual correction, and describe the notes and the debug dump. Its examples SHALL come from compiled fixtures.

#### Scenario: A code
- **WHEN** an author searches the manual for the code of an error
- **THEN** the manual explains it and shows a correction

#### Scenario: A missing note
- **WHEN** an author reads about notes
- **THEN** the manual says that `-nowarn` and classes from a jar give no note with a location
