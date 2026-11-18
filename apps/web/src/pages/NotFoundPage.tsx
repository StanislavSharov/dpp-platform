import { Link } from 'react-router'

export function NotFoundPage() {
  return (
    <main className="not-found-page">
      <p className="eyebrow">404</p>
      <h1>Page not found</h1>
      <p>The page you requested does not exist.</p>
      <Link className="text-link" to="/login">Go to sign in</Link>
    </main>
  )
}
