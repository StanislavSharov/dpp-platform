import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useAuth } from '../../auth/hooks/useAuth';
import { authApi } from '../../auth/api/authApi';
import { loginSchema, registerSchema, resendSchema } from '../shared/forms/schemas';
import { ConsoleIcon } from '../shared/ConsoleChrome';
import { ErrorNotice } from '../shared/Feedback';
import { useRetryDelay } from '../shared/useRetryDelay';

type Mode = 'login' | 'register' | 'resend';
export function AuthFormPage({ mode }: { mode: Mode }) {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [success, setSuccess] = useState(false);
  const retryDelay = useRetryDelay(error);
  const title = { login: 'Sign in', register: 'Create account', resend: 'Resend verification' }[mode];
  const schema = { login: loginSchema, register: registerSchema, resend: resendSchema }[mode];
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm({
    resolver: zodResolver(schema),
    defaultValues: { email: typeof location.state?.email === 'string' ? location.state.email : '', password: '' },
  });
  const submit = handleSubmit(async values => {
    if (retryDelay) return;
    setError(null);
    try {
      if (mode === 'login') {
        await login(values);
        const from = location.state?.from;
        navigate(typeof from === 'string' && /^\/(dashboard|organizations|products)(\/|$|\?)/.test(from) ? from : '/dashboard', { replace: true });
      } else if (mode === 'register') {
        await authApi.register(values);
        setSuccess(true);
      } else {
        await authApi.resendVerification(values.email);
        setSuccess(true);
      }
    } catch (cause) { setError(cause); }
  });
  return <main className="public-page"><section className="page-card login-card" aria-labelledby="auth-title">
    <div className="login-brand"><ConsoleIcon />DPP Platform</div>
    <h1 id="auth-title">{title}</h1>
    <p>{mode === 'login' ? 'Access your organization workspace.' : mode === 'register' ? 'Register, then confirm your email to activate your account.' : 'Request a new link to confirm your email address.'}</p>
    {success ? <div role="status" className="success-notice">
      {mode === 'register' ? 'Account created. Check your inbox for a verification link before signing in.' : 'If your account needs verification, an email will be sent. Check your inbox and spam folder.'}
    </div> : <form onSubmit={submit} noValidate aria-busy={isSubmitting}>
      <ErrorNotice error={error} />
      <div className="form-field"><label htmlFor="email">Email</label>
        <input id="email" type="email" autoComplete="username" {...register('email')} aria-invalid={!!errors.email} aria-describedby={errors.email ? 'email-error' : undefined} disabled={isSubmitting} />
        {errors.email && <p id="email-error" className="field-error">{String(errors.email.message)}</p>}
      </div>
      {mode !== 'resend' && <div className="form-field"><label htmlFor="password">Password</label>
        <div className="password-field">
          <input id="password" type={showPassword ? 'text' : 'password'} autoComplete={mode === 'register' ? 'new-password' : 'current-password'} {...register('password')} aria-invalid={!!errors.password} aria-describedby="password-help" disabled={isSubmitting} />
          <button type="button" aria-controls="password" aria-label={showPassword ? 'Hide password' : 'Show password'} aria-pressed={showPassword} onClick={() => setShowPassword(!showPassword)}>{showPassword ? 'Hide' : 'Show'}</button>
        </div>
        <p id="password-help" className={errors.password ? 'field-error' : 'field-help'}>{errors.password ? String(errors.password.message) : mode === 'register' ? 'At least 10 characters, at most 72 UTF-8 bytes. Avoid common or repeated passwords.' : ''}</p>
      </div>}
      <button className="primary-button" disabled={isSubmitting || retryDelay > 0}>{retryDelay ? `Try again in ${retryDelay}s` : isSubmitting ? 'Please wait…' : title}</button>
    </form>}
    <nav className="auth-links" aria-label="Account navigation">
      {mode !== 'login' && <Link to="/login">Sign in</Link>}
      {mode === 'login' && <Link to="/register">Create account</Link>}
      {mode !== 'resend' && <Link to="/resend-verification">Resend verification email</Link>}
      <Link to="/verify-email">Verify email</Link>
    </nav>
  </section></main>;
}
