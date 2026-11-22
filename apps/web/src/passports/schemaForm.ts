import { compareNumber } from 'lossless-json';
import { isObject, isLosslessNumber, stringifyJson, LosslessNumber } from '../shared/json';
import type { JsonObject, JsonValue } from '../shared/json';

export type Schema = JsonObject | boolean;
const supported = new Set(['$schema', '$id', '$comment', 'title', 'description', 'type', 'properties', 'required', 'additionalProperties', 'items', 'enum', 'const', 'default', 'examples', 'minimum', 'maximum', 'exclusiveMinimum', 'exclusiveMaximum', 'multipleOf', 'minLength', 'maxLength', 'pattern', 'format', 'minItems', 'maxItems', 'uniqueItems', 'minProperties', 'maxProperties', 'readOnly', 'writeOnly', 'deprecated', '$defs']);
export function unsupported(schema: JsonObject) { return Object.keys(schema).filter(key => !supported.has(key)); }
export function schemaType(schema: JsonObject): string | undefined {
  if (typeof schema.type === 'string') return schema.type;
  // Union types need an explicit raw JSON choice, rather than an inferred conversion.
  if (schema.type !== undefined) return undefined;
  if (isObject(schema.properties)) return 'object';
  if (schema.items !== undefined) return 'array';
  return undefined;
}
export function schemaOf(value: JsonValue | undefined): Schema { return typeof value === 'boolean' || isObject(value) ? value : true; }
export function numberText(value: JsonValue | undefined): string | undefined { return isLosslessNumber(value) ? value.value : typeof value === 'number' ? String(value) : undefined; }
export function countLimit(value: JsonValue | undefined): number | undefined {
  const text = numberText(value); if (text === undefined) return undefined;
  const count = Number(text); return Number.isSafeInteger(count) && count >= 0 ? count : undefined;
}
export function pointer(path: string, key: string | number) { return `${path}/${String(key).replace(/~/g, '~0').replace(/\//g, '~1')}`; }
export function fieldId(path: string) { return `schema-field-${encodeURIComponent(path || '/')}`; }
export function initialValue(schema: Schema): JsonValue {
  if (typeof schema === 'boolean') return null;
  if (schema.const !== undefined) return schema.const;
  if (Array.isArray(schema.enum) && schema.enum.length) return schema.enum[0];
  switch (schemaType(schema)) { case 'object': return {}; case 'array': return []; case 'boolean': return false; case 'number': case 'integer': return new LosslessNumber('0'); case 'string': return ''; default: return null; }
}
export function numericHints(schema: JsonObject): string[] {
  return ['minimum', 'maximum', 'exclusiveMinimum', 'exclusiveMaximum', 'multipleOf'].flatMap(key => schema[key] !== undefined ? [`${key}: ${stringifyJson(schema[key])}`] : []);
}
export function localHints(schema: JsonObject, value: JsonValue | undefined): string[] {
  const errors: string[] = [];
  if (typeof value === 'string') {
    const length = Array.from(value).length;
    const min = countLimit(schema.minLength); const max = countLimit(schema.maxLength);
    if (min !== undefined && length < min) errors.push(`Use at least ${min} characters.`);
    if (max !== undefined && length > max) errors.push(`Use no more than ${max} characters.`);
  }
  const text = numberText(value);
  if (text !== undefined) {
    for (const key of ['minimum', 'maximum', 'exclusiveMinimum', 'exclusiveMaximum']) {
      const bound = numberText(schema[key]); if (bound === undefined) continue;
      const result = compareNumber(text, bound);
      if ((key === 'minimum' && result < 0) || (key === 'maximum' && result > 0) || (key === 'exclusiveMinimum' && result <= 0) || (key === 'exclusiveMaximum' && result >= 0)) errors.push(`${key}: ${bound}`);
    }
    if (schema.type === 'integer') {
      const match = /^-?\d+(?:\.(\d+))?(?:[eE]([+-]?\d+))?$/.exec(text);
      if (match) {
        const fraction = match[1] ?? ''; const exponent = BigInt(match[2] ?? '0');
        const digits = text.split(/[eE]/)[0].replace(/[-.]/g, '');
        const trailing = digits.length - digits.replace(/0+$/, '').length;
        if (/[1-9]/.test(digits) && exponent + BigInt(trailing) < BigInt(fraction.length)) errors.push('An integer is required.');
      }
    }
  }
  return errors;
}
/** Map unambiguous instance locations; unfamiliar JSONPath syntax stays in the summary. */
export function errorPointer(path: string): string | null {
  if (path === '$' || path === '' || path === '#') return '';
  if (path.startsWith('/')) return path;
  if (path.startsWith('#/')) { try { return decodeURIComponent(path.slice(1)); } catch { return null; } }
  if (!path.startsWith('$')) return null;
  let rest = path.slice(1); let result = '';
  while (rest) {
    const match = /^(?:\.([A-Za-z_$][\w$]*)|\[(\d+)\]|\['([^'\\]*)'\])/.exec(rest);
    if (!match) return null;
    result = pointer(result, match[1] ?? match[2] ?? match[3]); rest = rest.slice(match[0].length);
  }
  return result;
}
