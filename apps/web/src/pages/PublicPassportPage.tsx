import { Link, useParams } from 'react-router'

export function PublicPassportPage() {
  const { passportId } = useParams()

  return (
    <main className="public-page">
      <section className="page-card">
        <p className="eyebrow">Public passport</p>
        <h1>Digital Product Passport</h1>
        <p>Passport ID: <strong>{passportId}</strong></p>
        <Link className="text-link" to="/login">Back to sign in</Link>
      </section>
    </main>
  )
}
