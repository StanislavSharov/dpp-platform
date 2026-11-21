import { useState } from 'react'
import type { FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { useAuth } from '../../auth/hooks/useAuth'
import { ApiError } from '../shared/api/apiClient'
import { ConsoleIcon } from '../shared/ConsoleChrome'

export function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const [showPassword, setShowPassword] = useState(false)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending) return
    const data = new FormData(event.currentTarget)
    setError('')
    setPending(true)
    try {
      await login({ email: String(data.get('email')).trim(), password: String(data.get('password')) })
      navigate('/dashboard', { replace: true })
    } catch (cause) {
      setError(cause instanceof ApiError && (cause.status === 401 || cause.status === 403)
        ? 'The email or password you entered is incorrect. Please try again.'
        : 'Unable to sign in. Please try again in a moment.')
    } finally {
      setPending(false)
    }
  }

  return (
    <main className="public-page">
      <section className="page-card login-card" aria-labelledby="login-title">
        <div className="login-brand"><ConsoleIcon />DPP Platform</div>
        <h1 id="login-title">Sign in</h1>
        <p>Access your organization's digital product passport workspace.</p>
        {error && <div className="form-error" role="alert">{error}</div>}
        <form onSubmit={handleSubmit} aria-busy={pending}>
          <div className="form-field">
            <label htmlFor="email">Email</label>
            <input id="email" name="email" type="email" autoComplete="username" placeholder="name@company.com" required disabled={pending} />
          </div>
          <div className="form-field">
            <label htmlFor="password">Password</label>
            <div className="password-field">
              <input id="password" name="password" type={showPassword ? 'text' : 'password'} autoComplete="current-password" required disabled={pending} />
              <button type="button" aria-controls="password" aria-label={showPassword ? 'Hide password' : 'Show password'} aria-pressed={showPassword} onClick={() => setShowPassword(!showPassword)}>{showPassword ? 'Hide' : 'Show'}</button>
            </div>
          </div>
          <button className="primary-button" type="submit" disabled={pending}>{pending ? 'Signing in…' : 'Sign in'}</button>
        </form>
        <p className="login-help">Need access? Contact your administrator.</p>
      </section>
    </main>
  )
}
