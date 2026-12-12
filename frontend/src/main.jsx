import { useState } from 'react'
import { createRoot } from 'react-dom/client'
import '@fontsource/inter/latin-400.css'
import '@fontsource/inter/latin-500.css'
import '@fontsource/inter/latin-600.css'
import '@fontsource/inter/latin-700.css'
import '@fontsource/space-grotesk/latin-600.css'
import '@fontsource/space-grotesk/latin-700.css'
import './index.css'

const apiBase = (import.meta.env.VITE_API_BASE_URL || '').trim().replace(/\/+$/, '')

function InterviewPreview() {
  return (
    <aside className="studio-story" aria-labelledby="preview-title">
      <div className="story-inner">
        <p className="studio-headline">Practice for the questions <span>that come next.</span></p>
        <div className="preview-card">
          <h2 id="preview-title" className="preview-label">Mock interview preview</h2>
          <div className="preview-meta">
            <p className="preview-role">Java Backend Developer</p>
            <p className="preview-count">Question 2 of 5</p>
          </div>
          <p className="preview-question">
            How would you use EXPLAIN ANALYZE to check whether a PostgreSQL index helps a query?
          </p>
          <dl className="preview-feedback">
            <dt>Example feedback</dt>
            <dd>Check that PostgreSQL uses the index, then compare actual execution times before and after.</dd>
          </dl>
        </div>
      </div>
    </aside>
  )
}

function App() {
  const [session, setSession] = useState(null)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const [showPassword, setShowPassword] = useState(false)

  async function signIn(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const email = form.get('email').trim()
    setPending(true)
    setError('')

    try {
      const response = await fetch(`${apiBase}/api/users/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password: form.get('password') }),
        signal: AbortSignal.timeout(15000),
      })

      if (response.status === 401) {
        setError('Email or password is incorrect.')
        return
      }
      if (response.status === 400) {
        setError('Enter a valid email address and password.')
        return
      }
      if (!response.ok) {
        setError('Sign-in is temporarily unavailable. Try again in a moment.')
        return
      }

      const { token } = await response.json()
      if (typeof token !== 'string' || !token.trim()) {
        throw new Error('Missing sign-in token')
      }
      setShowPassword(false)
      setSession({ email, token })
    } catch {
      setError('Could not complete sign-in. Check your connection and try again.')
    } finally {
      setPending(false)
    }
  }

  return (
    <div className="studio">
      <header className="studio-brand">
        <span className="brand-mark" aria-hidden="true">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
            <path d="M4 5h16v11H9l-5 4V5Z" />
            <path d="m8 9 2 2-2 2m5 0h3" />
          </svg>
        </span>
        AI Interview Copilot
      </header>
      <main className="studio-form" aria-labelledby="screen-title">
        <div className="auth-shell">
          {session ? (
            <>
              <h1 id="screen-title" tabIndex={-1} ref={(node) => node?.focus()} className="auth-title">Signed in</h1>
              <p className="auth-intro">{session.email}</p>
              <button type="button" className="action-button auth-actions" onClick={() => setSession(null)}>Sign out</button>
            </>
          ) : (
            <>
              <h1 id="screen-title" className="auth-title">Sign in</h1>
              <p className="auth-intro">Access your interview practice account.</p>
              <form onSubmit={signIn} className="auth-actions">
                <fieldset disabled={pending} className="auth-fields">
                  <div>
                    <label htmlFor="email" className="auth-label">Email address</label>
                    <input id="email" name="email" type="email" autoComplete="username" required maxLength={254} className="field-control" />
                  </div>
                  <div>
                    <label htmlFor="password" className="auth-label">Password</label>
                    <div className="password-field">
                      <input id="password" name="password" type={showPassword ? 'text' : 'password'} autoComplete="current-password" required maxLength={72} className="field-control" />
                      <button type="button" className="password-toggle" aria-controls="password" aria-label={showPassword ? 'Hide password' : 'Show password'} onClick={() => setShowPassword(!showPassword)}>
                        {showPassword ? 'Hide' : 'Show'}
                      </button>
                    </div>
                  </div>
                  <button type="submit" className="action-button">{pending ? 'Signing in…' : 'Sign in'}</button>
                </fieldset>
                <p role="status" className="sr-only">{pending ? 'Signing in' : ''}</p>
                <div className="auth-feedback">
                  {error && <p role="alert" className="auth-error">{error}</p>}
                </div>
              </form>
            </>
          )}
        </div>
      </main>
      <InterviewPreview />
    </div>
  )
}

createRoot(document.getElementById('root')).render(<App />)
