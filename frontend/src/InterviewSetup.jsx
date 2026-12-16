import { useCallback, useEffect, useRef, useState } from 'react'
import { DeviceChecklist, DevicePreview } from './ProctoredRoom.jsx'
import LiveInterview from './LiveInterview.jsx'
import { Button, Card, Icon, Notice, PageHeader } from './components/ui.jsx'

const javaRole = 'JAVA_BACKEND_DEVELOPER'
const javaPresetLabel = 'Java Backend Developer'
const rounds = {
  TECHNICAL: ['Technical', 'Debugging, implementation and technical trade-offs.'],
  MANAGERIAL: ['Managerial', 'Priorities, ownership and communication.'],
  BEHAVIORAL: ['Behavioral', 'Specific examples from your experience.'],
  ROLE_SPECIFIC: ['Role-specific', 'Day-to-day responsibilities and realistic work scenarios.'],
  PRESENTATION: ['Presentation', 'Typed explanations of a project or technical decision.'],
  HR: ['HR', 'Motivation, goals, strengths and learning areas.'],
}
const interviewTypes = [
  ['TECHNICAL','Technical','Concepts and projects','⌘'],
  ['CODING','Coding','Java problems and editor','‹/›'],
  ['BEHAVIORAL','Behavioural','Experience and examples','◎'],
  ['HR','HR','Motivation and fit','◇'],
  ['RESUME','Resume-based','Questions about your work','▤'],
  ['ROLE_SPECIFIC','Role-play','Workplace scenarios','◈'],
  ['MANAGERIAL','Managerial','Priorities and ownership','↗'],
  ['PRESENTATION','Presentation','Explain a project or decision','▣'],
  ['','General','Balanced practice','＋'],
]
const rolePresets = ['', javaPresetLabel, 'Frontend Developer', 'Full Stack Developer', 'Data Analyst', 'Software Engineer']
const questionCounts = Array.from({ length: 20 }, (_, index) => index + 1)

export default function InterviewSetup({ apiBase, session, onOpenResults, headingRef, prefill }) {
  const [targetRole, setTargetRole] = useState(prefill?.role ?? '')
  const [totalQuestions, setTotalQuestions] = useState(5)
  const [difficulty, setDifficulty] = useState('')
  const [description, setDescription] = useState(prefill?.description ?? '')
  const [focus, setFocus] = useState(prefill?.focus ?? '')
  const [stream, setStream] = useState(null)
  const [deviceError, setDeviceError] = useState('')
  const [quiet, setQuiet] = useState(false)
  const quietSamples = useRef([])
  const observeLevel = useCallback(level => {
    const window = quietSamples.current
    window.push(level)
    if (window.length > 12) window.shift()
    if (window.length === 12) setQuiet(window.every(sample => sample < 20))
  }, [])
  const [checks, setChecks] = useState({ camera: false, microphone: false, fullscreen: false })
  useEffect(() => {
    const tracks = stream?.getTracks() ?? []
    function refresh() {
      setChecks({
        camera: tracks.some(track => track.kind === 'video' && track.readyState === 'live'),
        microphone: tracks.some(track => track.kind === 'audio' && track.readyState === 'live'),
        fullscreen: Boolean(document.fullscreenElement),
      })
    }
    refresh()
    document.addEventListener('fullscreenchange', refresh)
    tracks.forEach(track => track.addEventListener('ended', refresh))
    return () => {
      document.removeEventListener('fullscreenchange', refresh)
      tracks.forEach(track => track.removeEventListener('ended', refresh))
    }
  }, [stream])
  const streamRef = useRef(null)
  const active = useRef(true)
  useEffect(() => {
    active.current = true
    return () => {
      active.current = false
      streamRef.current?.getTracks().forEach(track => track.stop())
      if (streamRef.current && document.fullscreenElement) document.exitFullscreen().catch(() => {})
    }
  }, [])
  async function checkDevices() {
    setDeviceError('')
    try {
      if (!navigator.mediaDevices?.getUserMedia) throw new Error('Camera permission requires HTTPS or localhost.')
      if (!document.fullscreenEnabled) throw new Error('Fullscreen is unavailable in this browser.')
      const media = await navigator.mediaDevices.getUserMedia({video:true,audio:true})
      if (!active.current) { media.getTracks().forEach(track => track.stop()); return }
      streamRef.current?.getTracks().forEach(track => track.stop())
      quietSamples.current = []
      setQuiet(false)
      streamRef.current = media
      setStream(media)
    } catch {
      setDeviceError('Camera or microphone access is unavailable. Check browser permissions, or continue with regular practice.')
    }
  }
  function regularPractice() {
    streamRef.current?.getTracks().forEach(track => track.stop())
    streamRef.current = null
    setStream(null)
    if (document.fullscreenElement) document.exitFullscreen().catch(() => {})
  }
  const [canRunCode, setCanRunCode] = useState(false)
  const [technicalMode, setTechnicalMode] = useState('FUNDAMENTALS_ONLY')
  useEffect(() => {
    const controller = new AbortController()
    fetch(`${apiBase}/api/users/interview/capabilities`, {
      headers: {Authorization: `Bearer ${session.token}`}, signal:controller.signal,
    }).then(response => response.ok ? response.json() : null)
      .then(data => {if (data?.codingAvailable) setCanRunCode(true)}).catch(() => {})
    return () => controller.abort()
  }, [apiBase, session.token])
  const [mode, setMode] = useState(prefill?.focus ? 'ROLE_SPECIFIC' : 'TECHNICAL')
  const [round, setRound] = useState(prefill?.focus ? 'ROLE_SPECIFIC' : 'TECHNICAL')
  const [useResume, setUseResume] = useState(true)
  const [resumeContext, setResumeContext] = useState(null)
  useEffect(() => {
    const controller = new AbortController()
    fetch(`${apiBase}/api/users/resume/profile`, {
      headers: {Authorization: `Bearer ${session.token}`}, signal: controller.signal,
    }).then(response => response.ok ? response.json() : null).then(profile => {
      if (!profile) return
      setResumeContext(profile.confirmed ? 'Confirmed profile' : 'Saved resume analysis')
      if (profile.targetRole) setTargetRole(current => current || profile.targetRole)
    }).catch(() => {})
    return () => controller.abort()
  }, [apiBase, session.token])
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const [interview, setInterview] = useState(null)
  useEffect(() => {
    if (!prefill?.resumeId) return
    const controller = new AbortController()
    fetch(`${apiBase}/api/users/interview/${encodeURIComponent(prefill.resumeId)}/live`, {
      headers: {Authorization: `Bearer ${session.token}`}, signal: controller.signal,
    }).then(response => {if (!response.ok) throw new Error(); return response.json()})
      .then(setInterview).catch(() => {if (!controller.signal.aborted) setError('Could not reopen this interview.')})
    return () => controller.abort()
  }, [apiBase, prefill?.resumeId, session.token])

  const trimmedRole = targetRole.trim()
  const isGeneral = trimmedRole.length === 0
  const isJavaPreset =
    trimmedRole.toLowerCase() === javaPresetLabel.toLowerCase() ||
    trimmedRole.toLowerCase() === javaRole.toLowerCase()

  async function startInterview(event) {
    event.preventDefault()
    const normalizedRole = isGeneral ? null : isJavaPreset ? javaRole : trimmedRole
    const jobDescription = normalizedRole ? description.trim() : ''
    if (mode === 'RESUME' && !resumeContext) { setError('Analyze a PDF before starting a resume-based interview.'); return }
    const chosenMix = round === 'TECHNICAL' ? (canRunCode ? technicalMode : 'FUNDAMENTALS_ONLY') : null
    const proctored = Boolean(document.fullscreenElement && ['audio', 'video'].every(kind =>
      stream?.getTracks().some(track => track.kind === kind && track.readyState === 'live')))
    const context = normalizedRole || round || !useResume || proctored || difficulty
      ? { role: normalizedRole, jobDescription: jobDescription || null, round: round || null, useResume, technicalMode: chosenMix, difficulty: difficulty || null, proctored, focus: focus.trim() || (mode === 'RESUME' ? 'Ask questions about the candidate’s projects and contributions from the saved resume.' : null) }
      : null

    if ((chosenMix === 'MIXED' && (totalQuestions < 2 || totalQuestions > 5)) ||
        (chosenMix === 'CODING_ONLY' && totalQuestions > 2)) {
      setError('Choose a question count supported by the selected mix.')
      return
    }
    setPending(true)
    setError('')

    try {
      const headers = { Authorization: `Bearer ${session.token}` }
      if (context) {
        headers['Content-Type'] = 'application/json'
      }
      const response = await fetch(
        `${apiBase}/api/users/interview/start?totalQuestions=${encodeURIComponent(totalQuestions)}`,
        {
          method: 'POST',
          headers,
          body: context ? JSON.stringify(context) : undefined,
        }
      )

      if (response.status === 401) {
        setError('Your session has expired. Sign out and sign in again.')
        return
      }
      if (response.status === 400) {
        setError('Check your target role and job description, then try again.')
        return
      }
      if (!response.ok) {
        setError('Could not start the interview. Please try again.')
        return
      }

      const state = await response.json()
      const { interviewId, nextQuestion } = state
      if (!interviewId || !nextQuestion?.questionId || !nextQuestion.question?.trim()) {
        throw new Error('Missing first question')
      }
      setInterview(state)
    } catch {
      setError('Could not load the first question. Check your connection and try again.')
    } finally {
      setPending(false)
    }
  }

  if (interview) {
    return (
      <LiveInterview
        apiBase={apiBase}
        token={session.token}
        initialState={interview}
        onOpenResults={onOpenResults}
        onRestart={() => {regularPractice(); setInterview(null)}}
        mediaStream={stream}
        headingRef={headingRef}
      />
    )
  }

  return (
    <div className="career-stack room-setup">
      <PageHeader
        title="Set up your interview"
        subtitle="Choose a format and make it feel like the real thing."
        headingRef={headingRef}
      />

      <form onSubmit={startInterview} className="career-stack">
        <fieldset disabled={pending} className="room-setup-grid">
          <Card className="career-stack">
          <h2 className="section-heading">Interview type</h2>
          <div className="room-type-grid" role="group" aria-label="Interview type">
            {interviewTypes.slice(0, 6).map(([value,label,description,symbol]) => <button key={label} type="button"
              aria-pressed={mode === value} disabled={value === 'CODING' && !canRunCode} className="room-type-option"
              onClick={() => {
                setMode(value)
                setRound(value === 'CODING' ? 'TECHNICAL' : value === 'RESUME' ? 'ROLE_SPECIFIC' : value)
                setTechnicalMode(value === 'CODING' ? 'CODING_ONLY' : 'FUNDAMENTALS_ONLY')
                if (value === 'CODING') setTotalQuestions(count => Math.min(count, 2))
                if (value === 'RESUME') setUseResume(true)
              }}>
                <span aria-hidden="true">{symbol}</span><strong>{label}</strong>
                <small>{value === 'CODING' && !canRunCode ? 'Runner unavailable' : description}</small>
              </button>)}
          </div>
          <details className="room-more-types">
            <summary>More interview types{interviewTypes.slice(6).some(([value]) => value === mode)
              ? ' · ' + interviewTypes.find(([value]) => value === mode)[1] : ''}</summary>
            <div className="flex flex-wrap gap-2">
              {interviewTypes.slice(6).map(([value,label]) => <Button key={label} variant="secondary" size="sm"
                aria-pressed={mode === value} onClick={() => { setMode(value); setRound(value) }}>{label}</Button>)}
            </div>
          </details>
          {round === 'TECHNICAL' && canRunCode && mode !== 'CODING' && <div className="room-question-mix">
            <label htmlFor="technical-mode" className="field-label">Question mix</label>
            <select id="technical-mode" className="ws-select" value={canRunCode ? technicalMode : 'FUNDAMENTALS_ONLY'}
              onChange={event => { const mix = event.target.value; setTechnicalMode(mix); setMode(mix === 'CODING_ONLY' ? 'CODING' : 'TECHNICAL'); setTotalQuestions(count => mix === 'CODING_ONLY' ? Math.min(2, count) : mix === 'MIXED' ? Math.max(2, Math.min(5, count)) : count) }}>
              <option value="MIXED" disabled={!canRunCode}>Mixed</option>
              <option value="FUNDAMENTALS_ONLY">Fundamentals only</option>
              <option value="CODING_ONLY" disabled={!canRunCode}>Coding only</option>
            </select>
            <p className="field-hint">{!canRunCode ? 'The code runner is unavailable. Fundamentals remain available.'
              : technicalMode === 'MIXED' ? `${Math.ceil(totalQuestions / 2)} fundamentals and ${Math.floor(totalQuestions / 2)} coding (2–5 questions).`
                : technicalMode === 'CODING_ONLY' ? 'Choose one or two coding questions.' : 'All questions use typed answers.'}</p>
          </div>}
          <section className="room-device-checks" aria-label="Device checks">
            <DeviceChecklist {...checks} quiet={quiet} />
            <div className="flex flex-wrap gap-2">
              <Button type="button" variant="secondary" size="sm" onClick={checkDevices}>Check devices</Button>
              <Button type="button" variant="secondary" size="sm" disabled={!checks.camera || !checks.microphone || checks.fullscreen}
                onClick={() => document.documentElement.requestFullscreen()
                  .catch(() => setDeviceError('Could not enter fullscreen.'))}>Enter fullscreen</Button>
              {stream && <Button variant="ghost" size="sm" onClick={regularPractice}>Disconnect devices</Button>}
            </div>
            <p className="field-hint">Optional. Checking devices opens a local camera and microphone preview.</p>
            {deviceError && <p role="alert">{deviceError}</p>}
            {stream && <DevicePreview stream={stream} onLevel={observeLevel} />}
          </section>
          </Card>
          <Card className="career-stack">
          <h2 className="section-heading">Session details</h2>
          {(round === 'PRESENTATION' || prefill?.focus) && <label className="field-group">
            {round === 'PRESENTATION' ? 'Presentation topic (optional)' : 'Practice focus'}
            <input className="ws-input" value={focus} maxLength={500} onChange={event => setFocus(event.target.value)} />
          </label>}
          <div className="field-group">
            <div className="field-label-row">
              <label htmlFor="target-role" className="field-label">
                Target role
              </label>
              <span className="field-hint">
                {isGeneral
                  ? 'General practice'
                  : isJavaPreset
                    ? 'Java Backend track'
                    : 'Custom role'}
              </span>
            </div>

            <div className="room-role-presets" role="group" aria-label="Role options">
              {rolePresets.map(preset => <button key={preset} type="button" className="btn-base btn-secondary btn-sm"
                aria-pressed={preset === javaPresetLabel ? isJavaPreset : trimmedRole === preset}
                onClick={() => setTargetRole(preset)}>{preset || 'General'}</button>)}
            </div>

            <input
              id="target-role"
              type="text"
              className="ws-input"
              maxLength={120}
              placeholder="Enter any target role (e.g. Frontend Developer) or choose General practice"
              value={targetRole}
              onChange={(event) => setTargetRole(event.target.value)}
            />

          </div>

          <label className="field-group">Difficulty
            <select className="ws-select" value={difficulty} onChange={event => setDifficulty(event.target.value)}>
              <option value="">Automatic</option><option value="EASY">Easy</option><option value="MEDIUM">Medium</option><option value="HARD">Hard</option>
            </select>
          </label>
          <div className="field-group">
            <label htmlFor="question-count" className="field-label">
              Question count
            </label>
            <input id="question-count" className="room-question-range" type="range" min={round === 'TECHNICAL' && technicalMode === 'MIXED' ? 2 : 1}
              max={round === 'TECHNICAL' && technicalMode === 'CODING_ONLY' ? 2 : round === 'TECHNICAL' && technicalMode === 'MIXED' ? 5 : questionCounts.length}
              value={totalQuestions} onChange={event => setTotalQuestions(Number(event.target.value))} />
            <output htmlFor="question-count">{totalQuestions} questions</output>
          </div>

          {!isGeneral && (
            <div className="field-group">
              <div className="field-label-row">
                <label htmlFor="job-description" className="field-label">
                  Job description (optional)
                </label>
                <span className="field-hint">{description.length} / 4,000</span>
              </div>
              <textarea
                id="job-description"
                className="ws-textarea"
                rows={2}
                maxLength={4000}
                placeholder="Paste a job description to focus questions on relevant technologies and expectations…"
                value={description}
                onChange={(event) => setDescription(event.target.value)}
              />
            </div>
          )}

          {resumeContext && mode !== 'RESUME' && <label className="room-use-resume">
            <input type="checkbox" checked={useResume} onChange={event => setUseResume(event.target.checked)} /> Use resume context
          </label>}
          <div>
            <Button type="submit" variant="primary" className="w-full" loading={pending}>
              <Icon name="interview" />
              {pending ? 'Starting interview…' : 'Enter interview room'}
            </Button>
          </div>
          </Card>
        </fieldset>

        <p role="status" className="sr-only">
          {pending ? 'Starting interview' : ''}
        </p>

        {error && <Notice tone="error">{error}</Notice>}
      </form>
    </div>
  )
}
