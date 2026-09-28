# ADR-001: Hybrid relational and JSONB data model

## Status

Accepted

## Context

The DPP Platform supports multiple product categories.

Different product categories contain different stable product
attributes and different regulatory passport fields.

Regulatory schemas can evolve independently over time.

## Decision

The platform will use a hybrid PostgreSQL data model.

Stable product and business data will be stored relationally.

Category-specific stable attributes will use dedicated tables,
such as BatteryProductData.

Version-specific regulatory passport data will be stored
as JSONB inside PassportVersion.

Passport data will always be validated against a specific
PassportSchemaVersion.

## Consequences

Advantages:
- strong relational constraints for important business data
- flexible regulatory schemas
- passport versioning
- easier support for new product categories
- historical passport versions remain reproducible

Trade-offs:
- validation is split between PostgreSQL and application layer
- JSONB data requires explicit schema validation
- architecture is more complex than a purely relational model
- 