import { parse, stringify, LosslessNumber, isLosslessNumber, compareNumber, toSafeNumberOrThrow } from 'lossless-json';
import { z } from 'zod';

export { LosslessNumber, isLosslessNumber };
export type JsonValue = null | boolean | string | number | LosslessNumber | JsonValue[] | { [key: string]: JsonValue };
export type JsonObject = { [key: string]: JsonValue };
export const jsonValue: z.ZodType<JsonValue> = z.lazy(() => z.union([
  z.null(), z.boolean(), z.string(), z.number().finite(), z.instanceof(LosslessNumber), z.array(jsonValue), z.record(z.string(), jsonValue),
]));
export const jsonObject = z.record(z.string(), jsonValue);
export function parseJson(text: string): JsonValue { return parse(text) as JsonValue; }
export function stringifyJson(value: unknown, space?: number): string {
  const text = stringify(value, undefined, space);
  if (text === undefined) throw new Error('Value is not JSON.');
  return text;
}
export function isObject(value: unknown): value is JsonObject {
  return value !== null && typeof value === 'object' && !Array.isArray(value) && !isLosslessNumber(value);
}
// Only DTO counters become JS numbers. User data and schema numeric bounds stay exact.
export const safeCounter = z.preprocess(value => {
  if (!isLosslessNumber(value)) return value;
  try { return toSafeNumberOrThrow(value.value); } catch { return NaN; }
}, z.number().int().nonnegative().max(Number.MAX_SAFE_INTEGER));

/** Detect server-side numeric changes too; never silently replace the user's exact input. */
export function changedNumbers(before: JsonValue, after: JsonValue | undefined, path = ''): string[] {
  if (isLosslessNumber(before) || typeof before === 'number') {
    const returned = isLosslessNumber(after) ? after.value : typeof after === 'number' ? String(after) : null;
    return returned !== null && compareNumber(String(before), returned) === 0 ? [] : [path || '/'];
  }
  if (Array.isArray(before)) return before.flatMap((value, index) => changedNumbers(value, Array.isArray(after) ? after[index] : undefined, `${path}/${index}`));
  if (isObject(before)) return Object.entries(before).flatMap(([key, value]) => changedNumbers(value, isObject(after) && Object.hasOwn(after, key) ? after[key] : undefined, `${path}/${key.replace(/~/g, '~0').replace(/\//g, '~1')}`));
  return [];
}

export function equalJson(left: JsonValue, right: JsonValue): boolean {
  const numericLeft = isLosslessNumber(left) || typeof left === 'number';
  const numericRight = isLosslessNumber(right) || typeof right === 'number';
  if (numericLeft || numericRight) return numericLeft && numericRight && compareNumber(String(left), String(right)) === 0;
  if (Array.isArray(left) && Array.isArray(right)) return left.length === right.length && left.every((value, index) => equalJson(value, right[index]));
  if (isObject(left) && isObject(right)) return Object.keys(left).length === Object.keys(right).length && Object.entries(left).every(([key, value]) => Object.hasOwn(right, key) && equalJson(value, right[key]));
  return left === right;
}
