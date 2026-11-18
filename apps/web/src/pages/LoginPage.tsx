import { Link } from 'react-router'

export function LoginPage() {
  return (
    <main className="public-page">
      <section className="page-card">
        <p className="eyebrow">Digital Product Passport</p>
        <h1>Sign in</h1>
        <p>Welcome to DPP Platform.</p>
        <Link className="text-link" to="/dashboard">Continue to dashboard</Link>
      </section>
    </main>
  )
}
