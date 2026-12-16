import { useEffect, useState } from 'react'
import { createRoot } from 'react-dom/client'
import '@fontsource-variable/dm-sans'
import '@fontsource/instrument-serif/latin-400.css'
import { AuthPage, OnboardingPage } from './pages/AccountPages.jsx'
import LandingPage from './pages/LandingPage.jsx'
import StudentWorkspace from './StudentWorkspace.jsx'
import { api } from './studentApi.js'
import './index.css'
import './public.css'

function readAuthHash() {
  if (location.hash === '#/signin') return { view: 'auth', register: false }
  if (location.hash === '#/signup') return { view: 'auth', register: true }
  return { view: 'landing', register: false }
}

function App() {
  const initial = readAuthHash()
  const [session, setSession] = useState(null)
  const [view, setView] = useState(initial.view)
  const [register, setRegister] = useState(initial.register)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const [onboarding, setOnboarding] = useState(false)

  useEffect(() => {
    if (session) return
    function syncFromHash() {
      const next = readAuthHash()
      setView(next.view)
      setRegister(next.register)
      setError('')
    }
    window.addEventListener('hashchange', syncFromHash)
    return () => window.removeEventListener('hashchange', syncFromHash)
  }, [session])

  useEffect(() => {
    if (session) return
    if (view === 'landing') {
      document.title = 'AI Interview Copilot | Resume-based interview practice'
    } else {
      document.title = `${register ? 'Create account' : 'Sign in'} | AI Interview Copilot`
    }
  }, [session, view, register])

  useEffect(() => {
    function expireSession() {
      setSession(null)
      setView('auth')
      setRegister(false)
      location.hash = '#/signin'
      setError('Your session expired. Sign in again to continue.')
    }
    window.addEventListener('copilot:session-expired', expireSession)
    return () => window.removeEventListener('copilot:session-expired', expireSession)
  }, [])

  function openAuth(isRegister) {
    setError('')
    setRegister(isRegister)
    setView('auth')
    location.hash = isRegister ? '#/signup' : '#/signin'
  }

  function openLanding() {
    setError('')
    setView('landing')
    if (location.hash === '#/signin' || location.hash === '#/signup') {
      location.hash = '#/'
    }
  }

  async function authenticateGoogle(credential) {
    if (pending || !credential) return
    setPending(true)
    setError('')
    try {
      const { token, email, needsOnboarding } = await api('/login/google', null, { method: 'POST', data: { credential } })
      if (!token) throw new Error()
      location.hash = needsOnboarding ? '#/onboarding' : '#/dashboard'
      setOnboarding(needsOnboarding)
      setSession({ token, email })
    } catch (err) {
      setError(err.status === 409 ? 'An account already uses that email. Sign in with your password.' : 'Google sign-in could not be completed.')
    } finally {
      setPending(false)
    }
  }

  async function authenticate(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const email = form.get('email').trim()
    const password = form.get('password')
    if (register && password !== form.get('confirmation')) {
      setError('Passwords must match.')
      return
    }
    let accountCreated = false
    setPending(true)
    setError('')
    try {
      if (register) {
        await api('/register', null, {
          method: 'POST',
          data: { name: form.get('name').trim(), email, password },
        })
        accountCreated = true
        setRegister(false)
      }
      const { token, needsOnboarding } = await api('/login', null, {
        method: 'POST',
        data: { email, password },
      })
      if (!token) throw new Error()
      if (needsOnboarding || accountCreated) location.hash = '/onboarding'
      else if (location.hash === '#/signin' || location.hash === '#/signup') location.hash = '/dashboard'
      setOnboarding(needsOnboarding || accountCreated)
      setSession({ email, token })
    } catch (err) {
      setError(
        accountCreated
          ? 'Your account was created. Sign in to continue.'
          : err.status === 409
            ? 'An account already uses that email. Sign in instead.'
            : err.status === 401
              ? 'Email or password is incorrect.'
              : err.status === 400
                ? 'Check the fields and try again.'
                : 'Could not connect to your account. Try again.'
      )
    } finally {
      setPending(false)
    }
  }

  if (session && onboarding) {
    return <OnboardingPage token={session.token} onContinue={file => {
      location.hash = file ? '#/resume' : '#/dashboard'
      setOnboarding(false)
    }} />
  }

  if (session) {
    return (
      <StudentWorkspace
        session={session}
        onSignOut={() => {
          setSession(null)
          setView('landing')
          setRegister(false)
          location.hash = '#/'
        }}
      />
    )
  }

  if (view === 'landing') {
    return (
      <LandingPage
        onOpenSignIn={() => openAuth(false)}
        onOpenSignUp={() => openAuth(true)}
      />
    )
  }

  return <AuthPage key={String(register)} register={register} pending={pending} error={error}
    onSubmit={authenticate} onGoogle={authenticateGoogle} onSwitch={() => openAuth(!register)} onHome={openLanding} />
}

createRoot(document.getElementById('root')).render(<App />)
