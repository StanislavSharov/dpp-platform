import type { BatteryData, Product } from '../catalog/catalogTypes';
import { isObject, LosslessNumber } from '../shared/json';
import type { JsonObject } from '../shared/json';

/** Explicit same-name mappings only; no guessed manufacturer/model or nested aliases. */
export function productPrefill(schema: JsonObject, product: Product, battery?: BatteryData): JsonObject {
  const properties = isObject(schema.properties) ? schema.properties : {};
  const candidates: JsonObject = { name: product.name, identifier: product.identifier };
  if (product.description !== null) candidates.description = product.description;
  if (battery) {
    candidates.chemistry = battery.chemistry;
    for (const field of ['nominalVoltage', 'capacityAh', 'energyWh'] as const) candidates[field] = new LosslessNumber(battery[field]);
  }
  return Object.fromEntries(Object.entries(candidates).filter(([key, value]) => {
    const field = properties[key];
    return isObject(field) && (typeof value === 'string' ? field.type === 'string' : field.type === 'number');
  }));
}

/** Keep existing values, including null/false/zero and prototype-like JSON keys. */
export function fillMissing(current: JsonObject, incoming: JsonObject): JsonObject {
  return { ...incoming, ...current };
}
