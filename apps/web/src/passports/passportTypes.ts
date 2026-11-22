import { z } from 'zod';
import { jsonObject, parseJson, safeCounter } from '../shared/json';

export { jsonObject } from '../shared/json';
const version = safeCounter;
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
export const schemaVersionSchema = z.object({ id: z.string(), schemaId: z.string(), versionNumber: safeCounter.refine(value => value > 0), definition: jsonObject, createdAt: z.string() });
export const createPassportSchema = z.object({ organizationId: z.string().min(1), productId: z.string().min(1) });
const draftFields = { title: z.string().trim().min(1, 'Enter a title.').max(120), data: jsonObject };
export const createDraftSchema = z.object({ ...draftFields, schemaVersionId: z.string().min(1, 'Select a schema version.') });
export const updateDraftSchema = z.object({ ...draftFields, expectedVersion: version });
export const draftEditorSchema = z.object({
  title: draftFields.title,
  json: z.string().superRefine((text, context) => {
    try {
      if (!jsonObject.safeParse(parseJson(text)).success) context.addIssue({ code: 'custom', message: 'Data must be a JSON object, not an array, null or a primitive.' });
    } catch (error) { context.addIssue({ code: 'custom', message: error instanceof Error ? error.message : 'Invalid JSON. Check quotes, commas and brackets.' }); }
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
export const validationErrorSchema = z.object({ path: z.string(), keyword: z.string(), message: z.string() });
export const validationResultSchema = z.object({ draftId: z.string(), valid: z.boolean(), errors: z.array(validationErrorSchema), draftStatus: z.enum(['DRAFT', 'VALIDATED']), version });
export type ValidationError = z.infer<typeof validationErrorSchema>;
export type DraftValidationResult = z.infer<typeof validationResultSchema>;
export const publicPassportSchema = z.object({ id: z.string(), productId: z.string(), productIdentifier: z.string(), productName: z.string(), publishedSchemaVersionId: z.string(), publishedData: jsonObject, publishedAt: z.string() });
