import { z } from 'zod';

export const authUserSchema = z.object({
  id: z.string(), email: z.string(), firstName: z.string().nullable(), lastName: z.string().nullable(),
});
export const authResponseSchema = z.object({
  accessToken: z.string().min(1), tokenType: z.literal('Bearer'), expiresIn: z.number().positive(), user: authUserSchema,
});
// POST /api/auth/register returns the full Spring UserResponse, not AuthResponse.user.
export const userResponseSchema = authUserSchema.extend({
  createdAt: z.string(), updatedAt: z.string(),
});
export type LoginRequest = { email: string; password: string };
export type AuthUser = z.infer<typeof authUserSchema>;
export type AuthResponse = z.infer<typeof authResponseSchema>;
export type UserResponse = z.infer<typeof userResponseSchema>;
