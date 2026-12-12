import { useState } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'

const apiBase = (import.meta.env.VITE_API_BASE_URL || '').trim().replace(/\/+$/, '')
const inputClass = 'mt-2 w-full rounded-xl border border-stone-400 bg-white px-4 py-3 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-teal-800'
const buttonClass = 'w-full rounded-xl bg-teal-800 px-4 py-3 font-semibold text-white hover:bg-teal-900 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-teal-800 disabled:cursor-wait disabled:opacity-70'

function App() {
  const [session, setSession] = useState(null)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')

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
      setSession({ email, token })
    } catch {
      setError('Could not complete sign-in. Check your connection and try again.')
    } finally {
      setPending(false)
    }
  }

  return (
    <main className="grid min-h-screen bg-stone-50 text-stone-950 md:grid-cols-[2fr_3fr]">
      <header className="relative flex items-end overflow-hidden bg-teal-950 px-8 py-10 text-teal-50 md:px-12 md:py-16">
        <div aria-hidden="true" className="pointer-events-none absolute -right-32 -top-24 hidden size-96 rounded-full border border-teal-700 ring-[52px] ring-teal-900 md:block" />
        <p className="relative max-w-xs text-2xl font-semibold tracking-tight md:text-4xl">AI Interview Copilot</p>
      </header>
      <section className="flex items-center justify-center px-6 py-12 sm:px-12" aria-labelledby="screen-title">
        <div className="w-full max-w-sm">
          {session ? (
            <>
              <h1 id="screen-title" tabIndex={-1} ref={(node) => node?.focus()} className="text-4xl font-semibold tracking-tight">Signed in</h1>
              <p className="mt-3 mb-8 break-all text-stone-700">{session.email}</p>
              <button type="button" className={buttonClass} onClick={() => setSession(null)}>Sign out</button>
            </>
          ) : (
            <>
              <h1 id="screen-title" className="text-4xl font-semibold tracking-tight">Sign in</h1>
              <form onSubmit={signIn} className="mt-8 space-y-5">
                <fieldset disabled={pending} className="space-y-5">
                  <div>
                    <label htmlFor="email" className="text-sm font-semibold">Email address</label>
                    <input id="email" name="email" type="email" autoComplete="username" required maxLength={254} className={inputClass} />
                  </div>
                  <div>
                    <label htmlFor="password" className="text-sm font-semibold">Password</label>
                    <input id="password" name="password" type="password" autoComplete="current-password" required maxLength={72} className={inputClass} />
                  </div>
                  <button type="submit" className={buttonClass}>{pending ? 'Signing in...' : 'Sign in'}</button>
                </fieldset>
                <p role="status" className="sr-only">{pending ? 'Signing in' : ''}</p>
                {error && <p role="alert" className="rounded-xl bg-red-50 px-4 py-3 text-sm text-red-900">{error}</p>}
              </form>
            </>
          )}
        </div>
      </section>
    </main>
  )
}

createRoot(document.getElementById('root')).render(<App />)
