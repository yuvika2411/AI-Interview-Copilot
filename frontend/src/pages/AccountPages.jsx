import { useState } from 'react'
import { BrandLogo } from '../assets/illustrations/BrandLogo.jsx'
import { DeskArt } from '../assets/illustrations/DeskArt.jsx'
import { api } from '../studentApi.js'
import { GoogleButton } from '../components/common/GoogleButton.jsx'
import '../styles/account.css'

export function AuthPage({ register, pending, error, onSubmit, onSwitch, onHome, onGoogle }) {
  const [show, setShow] = useState(false)
  return <main className="prototype-auth">
    <div className="prototype-auth-left">
      <form className="prototype-auth-form" onSubmit={onSubmit}>
        <button type="button" className="prototype-brand" onClick={onHome}>
          <BrandLogo /><span>Interview Copilot<small>Practise. Defend. Improve.</small></span>
        </button>
        <h1>{register ? 'Create your account' : 'Welcome back'}</h1>
        <p>Your next practice session is waiting.</p>
        <GoogleButton onCredential={onGoogle} />
        <fieldset disabled={pending}>
          {register && <label>Full name<input name="name" placeholder="Your name" autoComplete="name" required maxLength={100} /></label>}
          <label>Email<input name="email" type="email" placeholder="you@example.com" autoComplete="username" required maxLength={254} /></label>
          <label>Password<input name="password" type={show ? 'text' : 'password'} placeholder="••••••••"
            autoComplete={register ? 'new-password' : 'current-password'} required minLength={register ? 6 : undefined} maxLength={72} /></label>
          {register && <label>Confirm password<input name="confirmation" type={show ? 'text' : 'password'} required autoComplete="new-password" maxLength={72} /></label>}
          <label className="prototype-check"><input type="checkbox" checked={show} onChange={event => setShow(event.target.checked)} />Show password</label>
          <button className="prototype-button prototype-primary" type="submit">{pending ? 'Please wait…' : register ? 'Create account' : 'Sign in'}</button>
        </fieldset>
        {error && <p className="prototype-error" role="alert">{error}</p>}
        <p className="prototype-auth-switch">{register ? 'Already registered?' : 'New here?'} <button type="button" disabled={pending} onClick={onSwitch}>{register ? 'Sign in' : 'Create account'}</button></p>
      </form>
    </div>
    <aside className="prototype-auth-art">
      <DeskArt />
      <h2>Make your mistakes here, not in the real interview.</h2>
      <p>Practise as many times as you need.</p>
    </aside>
  </main>
}

export function OnboardingPage({ token, onContinue }) {
  const [file, setFile] = useState(null)
  const [uploaded, setUploaded] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  function selectFile(candidate) {
    setFile(null)
    setError('')
    if (!candidate) return
    if (!/\.pdf$/i.test(candidate.name) || candidate.size > 10 * 1024 * 1024) {
      setError('Choose a PDF up to 10 MB.')
      return
    }
    setFile(candidate)
  }
  async function upload(event) {
    event.preventDefault()
    if (!file || busy) return
    const data = new FormData()
    data.append('file', file)
    setBusy(true)
    setError('')
    try {
      if (uploaded !== file) {
        await api('/resume', token, { method: 'POST', data })
        setUploaded(file)
      }
      await api('/resume/analyze', token, { method: 'POST', data })
      await api('/profile/onboarding', token, { method: 'PUT' })
      onContinue(file)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }
  async function skip() {
    setBusy(true)
    setError('')
    try {
      await api('/profile/onboarding', token, { method: 'PUT' })
      onContinue(null)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }
  return <main className="prototype-onboarding">
    <form onSubmit={upload}>
      <p className="prototype-eyebrow">Welcome aboard</p>
      <h1>Let’s get to know your experience</h1>
      <p>Your resume helps personalise your questions. You can edit everything later.</p>
      <label className="prototype-drop" onDragOver={event => event.preventDefault()} onDrop={event => {
        event.preventDefault()
        if (!busy) selectFile(event.dataTransfer.files[0])
      }}>
        <span aria-hidden="true">↑</span><strong>{file?.name || 'Drop your resume or click to browse'}</strong>
        <small>PDF, up to 10 MB</small>
        <input type="file" className="sr-only" aria-label="Resume PDF" accept=".pdf,application/pdf" disabled={busy}
          onChange={event => selectFile(event.target.files[0])} />
      </label>
      {error && <p className="prototype-error" role="alert">{error}</p>}
      <div className="prototype-onboarding-actions">
        <button className="prototype-button prototype-primary" type="submit" disabled={!file || busy}>{busy ? 'Uploading…' : 'Continue →'}</button>
        <button className="prototype-button" type="button" disabled={busy} onClick={skip}>Skip for now</button>
      </div>
    </form>
  </main>
}
