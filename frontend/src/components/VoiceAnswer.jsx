import { useEffect, useRef, useState } from 'react'

const recognitionErrors = {
  'not-allowed': 'Microphone access was blocked. Allow it for this site and try again.',
  'audio-capture': 'No microphone is available. Check your microphone and try again.',
  'no-speech': 'No speech was detected. Check your microphone input and try again.',
  'network': 'The browser could not reach its transcription service. Try another supported browser or use Text.',
  'service-not-allowed': 'This browser has blocked its transcription service. Try another supported browser or use Text.',
  'language-not-supported': 'The browser does not support the selected speech language. Use Text to continue.',
}

export function VoiceAnswer({ disabled, onTranscript }) {
  const recognition = useRef(null)
  const [recording, setRecording] = useState(false)
  const [preview, setPreview] = useState('')
  const [error, setError] = useState('')
  const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition

  useEffect(() => () => {
    const active = recognition.current
    if (active) {
      recognition.current = null
      active.abort()
    }
  }, [])

  function toggle() {
    if (recognition.current) {
      recognition.current.stop()
      return
    }
    setError('')
    setPreview('')
    const active = new Recognition()
    active.lang = navigator.language || 'en-IN'
    active.continuous = true
    active.interimResults = true
    let nextFinal = 0
    active.onresult = event => {
      if (recognition.current !== active) return
      const results = Array.from(event.results)
      let final = ''
      while (nextFinal < results.length && results[nextFinal].isFinal) {
        final += ' ' + results[nextFinal][0].transcript
        nextFinal++
      }
      if (final.trim()) onTranscript(final.trim())
      setPreview(results.slice(nextFinal).map(result => result[0].transcript.trim()).join(' '))
    }
    active.onerror = event => {
      if (recognition.current === active && event.error !== 'aborted') {
        setError(recognitionErrors[event.error] ?? 'Speech recognition stopped. Try again or use Text.')
      }
    }
    active.onend = () => {
      if (recognition.current !== active) return
      recognition.current = null
      setRecording(false)
      setPreview('')
    }
    try {
      recognition.current = active
      setRecording(true)
      active.start()
    } catch {
      recognition.current = null
      setRecording(false)
      setError('Dictation could not start. You can keep typing your answer.')
    }
  }

  return <div className="flex flex-wrap items-center gap-3">
    {Recognition && <button type="button" className="btn-base btn-secondary btn-sm" disabled={disabled && !recording}
      aria-pressed={recording} aria-describedby="dictation-privacy" onClick={toggle}>{recording ? 'Stop speaking' : 'Start speaking'}</button>}
    {Recognition && <p id="dictation-privacy" className="field-hint w-full">Your browser may send speech to its transcription provider. Review the text before submitting.</p>}
    {recording && <p role="status" className="field-hint w-full">Listening…</p>}
    {preview && <p className="field-hint w-full">Recognizing: {preview}</p>}
    {error && <p role="alert" className="field-hint">{error}</p>}
  </div>
}
