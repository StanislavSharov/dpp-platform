import { z } from 'zod';

const timestamps = { createdAt: z.string(), updatedAt: z.string(), version: z.number() };
export const productSchema = z.object({
  id: z.string(), organizationId: z.string(), categoryId: z.string(), identifier: z.string(),
  name: z.string(), description: z.string().nullable(), ...timestamps,
});
export const categorySchema = z.object({ id: z.string(), code: z.string(), name: z.string(), active: z.boolean(), createdAt: z.string() });
export const batterySchema = z.object({
  id: z.string(), productId: z.string(), chemistry: z.string(),
  nominalVoltage: z.string(), capacityAh: z.string(), energyWh: z.string(), ...timestamps,
});
export const batchSchema = z.object({ id: z.string(), productId: z.string(), batchNumber: z.string(), manufacturedAt: z.string().nullable(), ...timestamps });
export const itemSchema = z.object({ id: z.string(), productId: z.string(), batchId: z.string(), serialNumber: z.string(), ...timestamps });
export type Product = z.infer<typeof productSchema>;
export type Category = z.infer<typeof categorySchema>;
export type BatteryData = z.infer<typeof batterySchema>;
export type ProductBatch = z.infer<typeof batchSchema>;
export type ProductItem = z.infer<typeof itemSchema>;

const required = (max: number) => z.string().trim().min(1, 'This field is required.').max(max);
export const productEditSchema = z.object({ name: required(255), description: z.string() });
export const productCreateSchema = productEditSchema.extend({ identifier: required(100), categoryId: required(100) });
// Keep BigDecimal values as decimal text: converting to Number loses precision at 13+6 digits.
export const positiveDecimal = z.string().trim().regex(/^(?:0|[1-9]\d{0,12})(?:\.\d{1,6})?$/, 'Use up to 13 integer and 6 fractional digits.').refine(value => /[1-9]/.test(value), 'Enter a positive value.');
export const batteryFormSchema = z.object({ chemistry: required(255), nominalVoltage: positiveDecimal, capacityAh: positiveDecimal, energyWh: positiveDecimal });
export const batchFormSchema = z.object({ batchNumber: required(255), manufacturedAt: z.union([z.literal(''), z.iso.date()]) });
export const itemFormSchema = z.object({ serialNumber: required(255) });
export type ProductCreate = z.infer<typeof productCreateSchema>;
export type ProductEdit = z.infer<typeof productEditSchema>;
export type BatteryEdit = z.infer<typeof batteryFormSchema>;
export type BatchEdit = z.infer<typeof batchFormSchema>;
export type ItemEdit = z.infer<typeof itemFormSchema>;

export function parseBatteryJson(text: string): unknown {
  const decimalFields = new Set(['nominalVoltage', 'capacityAh', 'energyWh']);
  let key = '';
  // Tokenize strings first so text inside chemistry is never mistaken for a JSON field.
  const preserved = text.replace(/"(?:\\.|[^"\\])*"|-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?/g, token => {
    if (token.startsWith('"')) { key = JSON.parse(token) as string; return token; }
    return decimalFields.has(key) ? JSON.stringify(token) : token;
  });
  return JSON.parse(preserved);
}
