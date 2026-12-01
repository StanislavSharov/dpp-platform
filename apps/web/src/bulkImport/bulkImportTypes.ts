import { z } from 'zod';
import { isObject } from '../shared/json';
import type { JsonObject } from '../shared/json';

const count = z.number().int().nonnegative().max(Number.MAX_SAFE_INTEGER);
export const csvErrorSchema = z.object({ code: z.string(), column: count.nullable(), message: z.string() });
export const csvHeaderSchema = z.object({ headers: z.array(z.string()), errors: z.array(csvErrorSchema) });
export const csvRowSchema = z.object({ rowNumber: count, values: z.array(z.string()), errors: z.array(csvErrorSchema) });
export const csvReadSchema = z.object({ header: csvHeaderSchema, rows: z.array(csvRowSchema), errors: z.array(csvErrorSchema) });
export const aiRequestSchema = z.object({ organizationId: z.string().min(1), categoryId: z.string().min(1), schemaVersionId: z.string().min(1), columns: z.record(z.string().min(1), z.array(z.string()).max(10)).refine(value => Object.keys(value).length > 0 && Object.keys(value).length <= 100) });
export const aiResponseSchema = z.object({ suggestions: z.array(z.object({ source: z.string(), target: z.string() })), unmappedHeaders: z.array(z.string()) });
export const importJobSchema = z.object({ id: z.string(), status: z.enum(['QUEUED', 'RUNNING', 'COMPLETED', 'FAILED']), totalRows: count.nullable(), processedRows: count, errorCode: z.string().nullable(), createdAt: z.string(), startedAt: z.string().nullable(), completedAt: z.string().nullable() });
export type CsvHeaderResult = z.infer<typeof csvHeaderSchema>;
export type CsvReadResult = z.infer<typeof csvReadSchema>;
export type CsvRowResult = z.infer<typeof csvRowSchema>;
export type CsvError = z.infer<typeof csvErrorSchema>;
export type AiMappingRequest = z.infer<typeof aiRequestSchema>;
export type AiMappingResponse = z.infer<typeof aiResponseSchema>;
export type BulkImportJob = z.infer<typeof importJobSchema>;
export type MappingRow = { source: string; target: string };
export type MappingTarget = { value: string; type: string; label?: string };
export function mappingLabel(value: string, targets: MappingTarget[]): string {
  return targets.find(target => target.value === value)?.label ?? value;
}
function fieldLabel(name: string): string {
  const words = name.replace(/([a-z0-9])([A-Z])/g, '$1 $2').replace(/[_-]+/g, ' ');
  return words.charAt(0).toUpperCase() + words.slice(1);
}
export function mappingTargets(definition: JsonObject): MappingTarget[] {
  const properties = isObject(definition.properties) ? definition.properties : {};
  return [{ value: 'product.identifier', label: 'Product identifier / SKU (required)', type: 'string (required)' }, { value: 'product.name', label: 'Product name (required)', type: 'string (required)' },
    ...Object.entries(properties).flatMap(([name, property]) => isObject(property) && typeof property.type === 'string' && ['string', 'number', 'integer', 'boolean'].includes(property.type) ? [{ value: `passport.${name}`, label: `${typeof property.title === 'string' && property.title.trim() ? property.title : fieldLabel(name)} (passport)`, type: property.type }] : [])];
}
export function mappingProblems(rows: MappingRow[], headers: string[], targets: MappingTarget[]): string[] {
  const errors: string[] = []; const sources = new Set<string>(); const used = new Set<string>(); const jsonKeys = new Set<string>();
  for (const row of rows) {
    if (!headers.includes(row.source) || sources.has(row.source)) errors.push(`Unknown or repeated source: ${row.source}`);
    sources.add(row.source);
    if (row.target) {
      if (!targets.some(target => target.value === row.target)) errors.push(`Unsupported target: ${row.target}`);
      if (used.has(row.target)) errors.push(`Multiple source columns map to ${row.target}.`);
      used.add(row.target);
    }
    if (row.target !== 'product.identifier' && row.target !== 'product.name') {
      const key = row.target ? row.target.slice('passport.'.length) : row.source;
      if (jsonKeys.has(key)) errors.push(`Multiple columns produce passport field "${key}". Unmapped columns also retain their original names.`);
      jsonKeys.add(key);
    }
  }
  if (sources.size !== headers.length) errors.push('Mapping must account for every CSV header.');
  for (const target of ['product.identifier', 'product.name']) if (!used.has(target)) errors.push(`Select a source column for ${target}.`);
  return errors;
}
export function mappingFormSchema(headers: string[], targets: MappingTarget[]) {
  return z.object({ rows: z.array(z.object({ source: z.string(), target: z.string() })), confirmed: z.boolean() }).superRefine((values, context) => {
    for (const message of mappingProblems(values.rows, headers, targets)) context.addIssue({ code: 'custom', path: ['rows'], message });
    if (!values.confirmed) context.addIssue({ code: 'custom', path: ['confirmed'], message: 'Review and confirm the mapping before submitting.' });
  });
}
export function sampleColumns(preview: CsvReadResult): Record<string, string[]> {
  return Object.fromEntries(preview.header.headers.map((header, index) => [header, preview.rows.filter(row => !row.errors.length && index < row.values.length).slice(0, 10).map(row => row.values[index])]));
}
export function fileProblem(file: File): string | null {
  if (!file.name.toLowerCase().endsWith('.csv')) return 'Choose a .csv file encoded as UTF-8.';
  if (!file.size) return 'The selected CSV file is empty.';
  return null;
}
