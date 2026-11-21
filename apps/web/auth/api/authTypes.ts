import { z } from 'zod';

export const authUserSchema = z.object({
  id: z.string(), email: z.string(), firstName: z.string().nullable(), lastName: z.string().nullable(),
});
export const authResponseSchema = z.object({
  accessToken: z.string().min(1), tokenType: z.literal('Bearer'), expiresIn: z.number().positive(), user: authUserSchema,
});
export type LoginRequest = { email: string; password: string };
export type AuthUser = z.infer<typeof authUserSchema>;
export type AuthResponse = z.infer<typeof authResponseSchema>;
