package com.stanislavsharov.dpp.common.domain;

public enum BusinessError {
    PRODUCT_NOT_FOUND(404, "Product not found"),
    PRODUCT_BATCH_NOT_FOUND(404, "Product batch not found"),
    PRODUCT_ITEM_NOT_FOUND(404, "Product item not found"),
    BATTERY_DATA_NOT_FOUND(404, "Battery product data not found"),
    BATTERY_DATA_ALREADY_EXISTS(409, "Battery data already exists for this product"),
    BATCH_NUMBER_ALREADY_EXISTS(409, "Batch number already exists for this product"),
    SERIAL_NUMBER_ALREADY_EXISTS(409, "Serial number already exists for this product"),
    BATTERY_PRODUCT_REQUIRED(400, "Battery data requires a BATTERY product"),
    NUMBER_UNCHANGED(400, "Corrected number must differ from the current number"),
    PRODUCTION_DATA_FINALIZED(409, "Production data is already finalized"),
    CONCURRENT_MODIFICATION(409, "Record was changed or deleted by another request");

    private final int status;
    private final String message;
    BusinessError(int status, String message) { this.status = status; this.message = message; }
    public int getStatus() { return status; }
    public String getMessage() { return message; }
}
