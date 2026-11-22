import { z } from 'zod';

export const jsonObject = z.record(z.string(), z.json());
const version = z.number().int().nonnegative().max(Number.MAX_SAFE_INTEGER);
const timestamps = { createdAt: z.string(), updatedAt: z.string(), version };
export const passportSchema = z.object({
  id: z.string(), productId: z.string(), status: z.enum(['DRAFT', 'VALIDATED', 'PUBLISHED']), ...timestamps,
  publishedData: jsonObject.nullable(), publishedSchemaVersionId: z.string().nullable(), publishedAt: z.string().nullable(),
});
export const draftSchema = z.object({
  id: z.string(), passportId: z.string(), schemaVersionId: z.string(), title: z.string(), data: jsonObject,
  ...timestamps, status: z.enum(['DRAFT', 'VALIDATED']), validatedAt: z.string().nullable(),
});
export const schemaSchema = z.object({ id: z.string(), categoryId: z.string(), code: z.string(), name: z.string(), createdAt: z.string() });
export const schemaVersionSchema = z.object({ id: z.string(), schemaId: z.string(), versionNumber: z.number().int().positive(), definition: jsonObject, createdAt: z.string() });
export const createPassportSchema = z.object({ organizationId: z.string().min(1), productId: z.string().min(1) });
const draftFields = { title: z.string().trim().min(1, 'Enter a title.').max(120), data: jsonObject };
export const createDraftSchema = z.object({ ...draftFields, schemaVersionId: z.string().min(1, 'Select a schema version.') });
export const updateDraftSchema = z.object({ ...draftFields, expectedVersion: version });
export const draftEditorSchema = z.object({
  title: draftFields.title,
  json: z.string().superRefine((text, context) => {
    try {
      if (!jsonObject.safeParse(JSON.parse(text)).success) context.addIssue({ code: 'custom', message: 'Data must be a JSON object, not an array, null or a primitive.' });
    } catch { context.addIssue({ code: 'custom', message: 'Invalid JSON. Check quotes, commas and brackets.' }); }
  }),
});
export type Passport = z.infer<typeof passportSchema>;
export type PassportDraft = z.infer<typeof draftSchema>;
export type PassportSchema = z.infer<typeof schemaSchema>;
export type PassportSchemaVersion = z.infer<typeof schemaVersionSchema>;
export type CreatePassport = z.infer<typeof createPassportSchema>;
export type CreateDraft = z.infer<typeof createDraftSchema>;
export type UpdateDraft = z.infer<typeof updateDraftSchema>;
export type DraftEditorValues = z.infer<typeof draftEditorSchema>;
export const MAX_DRAFTS = 10;
