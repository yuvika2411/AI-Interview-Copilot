import { useEffect, useRef, useState } from 'react'

const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID?.trim()
let scriptLoad

function loadGoogle() {
  if (window.google?.accounts?.id) return Promise.resolve()
  scriptLoad ??= new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = 'https://accounts.google.com/gsi/client'
    script.async = true
    script.onload = resolve
    script.onerror = () => {
      script.remove()
      scriptLoad = undefined
      reject(new Error('Google sign-in could not load.'))
    }
    document.head.append(script)
  })
  return scriptLoad
}

export function GoogleButton({ onCredential }) {
  const buttonRef = useRef(null)
  const callbackRef = useRef(onCredential)
  const [error, setError] = useState(false)
  useEffect(() => { callbackRef.current = onCredential }, [onCredential])
  useEffect(() => {
    if (!clientId) return
    let active = true
    loadGoogle().then(() => {
      if (!active) return
      const identity = window.google.accounts.id
      identity.initialize({
        client_id: clientId,
        callback: response => { if (active) callbackRef.current(response.credential) },
      })
      identity.renderButton(buttonRef.current, { theme: 'filled_black', text: 'continue_with', size: 'large', width: Math.min(400, buttonRef.current.clientWidth) })
    }).catch(() => { if (active) setError(true) })
    return () => { active = false }
  }, [])
  return <>
    {clientId && !error ? <div className="prototype-google" ref={buttonRef} /> : <button type="button"
      className="prototype-button prototype-google" disabled>Continue with Google · unavailable</button>}
    <p className="prototype-divider">or use email</p>
  </>
}
