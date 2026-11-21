import { z } from 'zod';

export const emailSchema = z.string().trim().min(1, 'Enter your email.').email('Enter a valid email.').max(254);
const passwordInput = z.string().refine(value => value.trim().length > 0, 'Enter your password.')
  .max(72).refine(value => new TextEncoder().encode(value).length <= 72, 'Use at most 72 UTF-8 bytes.');
const commonPasswords = new Set(['123456789012345', '1234567890123456', '12345678901234567890', 'passwordpassword', 'password123456789', 'qwertyuiopasdfgh', 'qwertyuiopasdfghjkl']);
export const strongPasswordSchema = passwordInput
  .refine(value => [...value].length >= 10, 'Use at least 10 characters.')
  .refine(value => new Set([...value]).size > 1 && !commonPasswords.has(value.toLowerCase()), 'Choose a less common password.');
export const loginSchema = z.object({ email: emailSchema, password: passwordInput });
export const registerSchema = z.object({ email: emailSchema, password: strongPasswordSchema });
export const resendSchema = z.object({ email: emailSchema, password: z.string() });
export const verificationSchema = z.object({ token: z.string().trim().min(1, 'Enter the token from your verification email.').max(254) });
export const organizationSchema = z.object({
  name: z.string().trim().min(1, 'Enter an organization name.').max(255),
  slug: z.string().trim().min(1, 'Enter an organization slug.').max(100),
});
