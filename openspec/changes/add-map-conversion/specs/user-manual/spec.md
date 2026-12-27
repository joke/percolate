# Spec Delta

## ADDED Requirements

### Requirement: The manual documents the conversion of a map

The page for collections SHALL show the conversion of a map with a compiled example and its generated output. The table of the containers and the page about the structure SHALL say that a `Map` is mapped entry by entry. It SHALL list the class that percolate creates for each target.

#### Scenario: Keys that become equal
- **WHEN** a reader wants to know what occurs if two keys become equal
- **THEN** the page says that the last entry of the source wins without an error, and that for a source without an order, such as a `HashMap`, it is not defined which entry this is

#### Scenario: The reader needs a check or a merge
- **WHEN** a reader wants a different result for equal keys
- **THEN** the page shows a method for the complete map

#### Scenario: The limits
- **WHEN** a reader looks for a target that is an interface of a third party or a class with a static factory, or for a sorted map with a comparator
- **THEN** the page says that a method is necessary

#### Scenario: A map that refuses null
- **WHEN** a reader uses a map that does not accept `null`
- **THEN** the page lists the classes for which percolate gives a warning, and says that the author is responsible for each other class
