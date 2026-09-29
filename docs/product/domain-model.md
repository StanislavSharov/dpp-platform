# Domain Model v1

```mermaid```
erDiagram

    USER ||--o{ MEMBERSHIP : has
    ORGANIZATION ||--o{ MEMBERSHIP : has

    ORGANIZATION ||--o{ PRODUCT : owns
    PRODUCT_CATEGORY ||--o{ PRODUCT : classifies

    PRODUCT ||--o| BATTERY_PRODUCT_DATA : has

    PRODUCT ||--o{ PRODUCT_BATCH : has
    PRODUCT_BATCH ||--o{ PRODUCT_ITEM : contains

    PRODUCT ||--o| PASSPORT : may_have
    PRODUCT_BATCH ||--o| PASSPORT : may_have
    PRODUCT_ITEM ||--o| PASSPORT : may_have

    PASSPORT ||--o{ PASSPORT_VERSION : has

    PRODUCT_CATEGORY ||--o{ PASSPORT_SCHEMA : has
    PASSPORT_SCHEMA ||--o{ PASSPORT_SCHEMA_VERSION : has
    PASSPORT_SCHEMA_VERSION ||--o{ PASSPORT_VERSION : validates