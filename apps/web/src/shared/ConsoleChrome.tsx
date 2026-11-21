import { Link } from 'react-router'
import type { ReactNode } from 'react'

export function ConsoleIcon({ kind = 'box' }: { kind?: 'box' | 'home' | 'document' | 'menu' }) {
  const paths = {
    box: 'm12 3 9 5v8l-9 5-9-5V8l9-5Zm0 9 9-4M12 12 3 8m9 4v9M7.5 5.5l9 5',
    home: 'm3 10 9-7 9 7M5 9v12h14V9M9 21v-8h6v8',
    document: 'M14 3H5v18h14V8l-5-5Zm0 0v5h5M8 12h8M8 16h8',
    menu: 'M4 6h16M4 12h16M4 18h16',
  }
  return <svg className="console-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={paths[kind]} /></svg>
}
export function ConsoleHeader({ children }: { children?: ReactNode }) {
  return <header className="console-header"><Link className="brand" to="/dashboard"><ConsoleIcon />DPP Platform</Link><span className="header-context">Digital Product Passport</span><div className="header-actions">{children}</div></header>
}
const currentYear = new Date().getFullYear()
export function ConsoleFooter() {
  return <footer className="console-footer"><span>© {currentYear} DPP Platform</span><span>Digital Product Passport</span></footer>
}
