import { describe, it, expect } from 'vitest';
import { registerSchema, loginSchema, organizationSchema, verificationSchema } from '../src/shared/forms/schemas';

describe('Backend validation contracts', () => {
  it('accepts existing short login passwords but requires strong registration passwords', () => {
    expect(loginSchema.safeParse({ email: 'a@example.com', password: 'old' }).success).toBe(true);
    expect(registerSchema.safeParse({ email: 'a@example.com', password: 'old' }).success).toBe(false);
  });
  it('enforces UTF-8 byte limits, code-point length, and common/repeated password rejection', () => {
    for (const password of ['passwordpassword', 'aaaaaaaaaa', '🔐'.repeat(19)]) {
      expect(registerSchema.safeParse({ email: 'a@example.com', password }).success).toBe(false);
    }
    expect(registerSchema.safeParse({ email: 'a@example.com', password: 'A good passphrase 123' }).success).toBe(true);
  });
  it('trims organization fields without inventing slug restrictions', () => {
    expect(organizationSchema.parse({ name: ' Acme ', slug: ' acme ' })).toEqual({ name: 'Acme', slug: 'acme' });
    expect(organizationSchema.safeParse({ name: ' ', slug: 'x' }).success).toBe(false);
    expect(organizationSchema.safeParse({ name: 'x', slug: 'x'.repeat(101) }).success).toBe(false);
  });
  it('rejects missing and oversized verification tokens', () => {
    expect(verificationSchema.safeParse({ token: '' }).success).toBe(false);
    expect(verificationSchema.safeParse({ token: 'x'.repeat(255) }).success).toBe(false);
  });
});
