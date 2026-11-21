import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { authApi } from '../../auth/api/authApi';
import { verificationSchema } from '../shared/forms/schemas';
import { ErrorNotice } from '../shared/Feedback';
import { useRetryDelay } from '../shared/useRetryDelay';

export function VerifyEmailPage() {
  const [params, setParams] = useSearchParams();
  const [success, setSuccess] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const retryDelay = useRetryDelay(error);
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm({
    resolver: zodResolver(verificationSchema), defaultValues: { token: params.get('token') ?? '' },
  });
  const submit = handleSubmit(async ({ token }) => {
    if (retryDelay) return;
    setError(null);
    try {
      await authApi.verifyEmail(token);
      setSuccess(true);
      setParams({}, { replace: true });
    } catch (cause) { setError(cause); }
  });
  return <main className="public-page"><section className="page-card login-card">
    <h1>Verify email</h1>
    {success ? <p className="success-notice" role="status">Your email is verified. You can now sign in.</p> : <>
      <p>Confirm the token from your verification email. Verification links expire after two hours.</p>
      <form onSubmit={submit} noValidate aria-busy={isSubmitting}>
        <ErrorNotice error={error} />
        <div className="form-field"><label htmlFor="token">Verification token</label>
          <input id="token" autoComplete="off" {...register('token')} aria-invalid={!!errors.token} aria-describedby="token-error" disabled={isSubmitting} />
          <p id="token-error" className="field-error">{errors.token?.message}</p>
        </div>
        <button className="primary-button" disabled={isSubmitting || retryDelay > 0}>{retryDelay ? `Try again in ${retryDelay}s` : isSubmitting ? 'Verifying…' : 'Confirm email'}</button>
      </form>
    </>}
    <nav className="auth-links" aria-label="Account navigation"><Link to="/login">Sign in</Link><Link to="/resend-verification">Request a new verification link</Link></nav>
  </section></main>;
}
