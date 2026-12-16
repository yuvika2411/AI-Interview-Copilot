import { useEffect, useRef, useState } from 'react'
import { Button, Notice } from './components/ui.jsx'

export const signalLabels = {
  TAB_HIDDEN: 'The interview tab was hidden. Your timer continued running.',
  FULLSCREEN_EXIT: 'Fullscreen was exited.',
  CAMERA_STOPPED: 'The camera stopped.',
  MICROPHONE_STOPPED: 'The microphone stopped.',
}

export function DeviceChecklist({ camera, microphone, fullscreen, quiet }) {
  return <ul className="device-checklist" aria-label="Interview readiness" aria-live="polite">
    {[['Camera', camera], ['Microphone', microphone], ['Fullscreen', fullscreen], ...(quiet === undefined ? [] : [['Quiet environment', quiet]])].map(([label, ready]) =>
      <li key={label} data-ready={ready}>
        <span className="device-check-icon" aria-hidden="true">{ready ? '✓' : '○'}</span>
        <span>{label}</span><span className="device-check-status">{ready ? 'Ready' : 'Pending'}</span>
      </li>
    )}
  </ul>
}

export function DevicePreview({ stream, onLevel }) {
  const video = useRef(null)
  const [level, setLevel] = useState(0)

  useEffect(() => {
    if (!stream) return
    if (video.current) video.current.srcObject = stream
    const Audio = window.AudioContext || window.webkitAudioContext
    if (!Audio || !stream.getAudioTracks().length) return
    const audio = new Audio()
    const analyser = audio.createAnalyser()
    analyser.fftSize = 256
    const source = audio.createMediaStreamSource(stream)
    source.connect(analyser)
    const buffer = new Uint8Array(analyser.fftSize)
    const ticker = setInterval(() => {
      analyser.getByteTimeDomainData(buffer)
      const peak = buffer.reduce((max, value) => Math.max(max, Math.abs(value - 128)), 0)
      const percent = Math.min(100, Math.round(peak / 128 * 100))
      setLevel(percent)
      onLevel?.(percent)
    }, 180)
    return () => {
      clearInterval(ticker)
      source.disconnect()
      audio.close().catch(() => {})
    }
  }, [stream, onLevel])

  if (!stream) return null
  return <div className="device-preview">
    <video ref={video} autoPlay muted playsInline aria-label="Local camera preview" />
    <label>Microphone level <meter min="0" max="100" value={level} aria-label="Local microphone level" /></label>
  </div>
}

export default function ProctoredRoom({ stream, monitor, sendEvent }) {
  const [activeStream, setActiveStream] = useState(stream)
  const [deviceError, setDeviceError] = useState('')
  const [notice, setNotice] = useState([])
  const [camera, setCamera] = useState(Boolean(stream?.getVideoTracks().some(track => track.readyState === 'live')))
  const [connecting, setConnecting] = useState(false)
  const active = useRef(false)
  const video = useRef(null)
  useEffect(() => {
    active.current = true
    return () => { active.current = false }
  }, [])
  useEffect(() => {
    if (video.current) video.current.srcObject = activeStream
  }, [activeStream, camera])
  const sendRef = useRef(sendEvent)
  sendRef.current = sendEvent

  useEffect(() => {
    if (!activeStream) return
    const signals = new Set()
    let timer
    const tracks = activeStream.getTracks()
    function flush() {
      if (!signals.size) return
      const event = {id:crypto.randomUUID(), signals:[...signals]}
      signals.clear()
      setNotice(event.signals)
      sendRef.current(event)
    }
    function record(signal) {
      if (!monitor) return
      signals.add(signal)
      clearTimeout(timer)
      timer = setTimeout(flush, 700)
    }
    function visibility() {
      if (document.hidden) record('TAB_HIDDEN')
    }
    function full() {
      if (!document.fullscreenElement) record('FULLSCREEN_EXIT')
    }
    function ended(event) {
      const video = event.target.kind === 'video'
      if (video) setCamera(false)
      record(video ? 'CAMERA_STOPPED' : 'MICROPHONE_STOPPED')
    }
    document.addEventListener('visibilitychange', visibility)
    document.addEventListener('fullscreenchange', full)
    tracks.forEach(track => track.addEventListener('ended', ended))
    return () => {
      clearTimeout(timer)
      document.removeEventListener('visibilitychange', visibility)
      document.removeEventListener('fullscreenchange', full)
      tracks.forEach(track => {track.removeEventListener('ended', ended); track.stop()})
    }
  }, [activeStream, monitor])

  async function connectCamera() {
    setDeviceError('')
    setConnecting(true)
    try {
      const media = await navigator.mediaDevices.getUserMedia({ video: true, audio: monitor })
      if (!active.current) {
        media.getTracks().forEach(track => track.stop())
        return
      }
      setActiveStream(media)
      setCamera(true)
    } catch {
      if (active.current) setDeviceError('Camera access is unavailable. Check browser permissions and try again.')
    } finally {
      if (active.current) setConnecting(false)
    }
  }

  return <aside className="live-camera-tile" aria-label="Camera preview">
    {camera ? <>
      <video ref={video} autoPlay muted playsInline aria-label="Local camera preview" />
      <span className="live-camera-label">Camera on</span>
    </> : <div className="live-camera-empty">
      <span>Camera off</span>
      <Button variant="secondary" size="sm" disabled={connecting} onClick={connectCamera}>
        {connecting ? 'Connecting…' : 'Use my camera'}
      </Button>
    </div>}
    {deviceError && <p className="live-camera-message" role="alert">{deviceError}</p>}
    {notice.length > 0 && <Notice tone="warning" title="Browser interruption">
      {notice.map(signal => signalLabels[signal]).join(' ')}
    </Notice>}
  </aside>
}
