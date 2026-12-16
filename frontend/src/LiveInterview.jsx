import { createPortal } from 'react-dom'
import { VoiceAnswer } from './components/VoiceAnswer.jsx'
import { AiInterviewerArt } from './assets/illustrations/AiInterviewerArt.jsx'
import { useEffect, useEffectEvent, useRef, useState } from 'react'
import ProctoredRoom from './ProctoredRoom.jsx'
import CodingWorkspace from './CodingWorkspace.jsx'
import { Button, Card, Icon, Notice, PageHeader, StatusBadge, formatRole } from './components/ui.jsx'

function remainingSeconds(timestamp, now) {
  if (!timestamp || !/(Z|[+-]\d{2}:\d{2})$/.test(timestamp)) return null
  const deadline = Date.parse(timestamp)
  return Number.isFinite(deadline) ? Math.max(0, Math.ceil((deadline - now) / 1000)) : null
}

function formatCountdown(seconds) {
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`
}

export default function LiveInterview({ apiBase, token, initialState, onOpenResults, onRestart, headingRef, mediaStream }) {
  const [live, setLive] = useState(initialState)
  const [answerMode, setAnswerMode] = useState('text')
  const voiceAvailable = Boolean(window.SpeechRecognition || window.webkitSpeechRecognition)
  const [answer, setAnswer] = useState(initialState.nextQuestion?.codingProblem?.starterCode ?? '')
  const [sampleResult, setSampleResult] = useState(null)
  const [testing, setTesting] = useState(false)
  const [busy, setBusy] = useState(false)
  const [needsRefresh, setNeedsRefresh] = useState(false)
  const [error, setError] = useState('')
  const [now, setNow] = useState(Date.now)
  const [tabWarning, setTabWarning] = useState({ count: 0, visible: false })
  const [confirmAbandon, setConfirmAbandon] = useState(false)

  const checkedDeadline = useRef(null)

  const { interviewId, nextQuestion, pendingQuestionId, questionDeadline, retryAvailableAt, status, role } = live
  const inProgress = status === 'IN_PROGRESS'
  useEffect(() => {
    if (!inProgress) return
    return () => {
      if (document.fullscreenElement) document.exitFullscreen().catch(() => {})
    }
  }, [inProgress])
  const activeQuestion = inProgress && nextQuestion && !pendingQuestionId
  const questionSeconds = activeQuestion ? remainingSeconds(questionDeadline, now) : null
  const retrySeconds = pendingQuestionId ? remainingSeconds(retryAvailableAt, now) : null
  const coolingDown = retrySeconds > 0
  const spokenQuestion = activeQuestion && questionSeconds !== 0 ? nextQuestion.question : null
  const spokenQuestionId = spokenQuestion ? nextQuestion.questionId : null
  useEffect(() => {
    if (!spokenQuestionId || !spokenQuestion || !window.speechSynthesis || !window.SpeechSynthesisUtterance) return
    const speech = window.speechSynthesis
    const utterance = new SpeechSynthesisUtterance(spokenQuestion)
    utterance.lang = 'en'
    speech.speak(utterance)
    return () => speech.cancel()
  }, [spokenQuestionId, spokenQuestion])
  const base = `${apiBase}/api/users/interview`
  const sessionPath = `/${encodeURIComponent(interviewId)}`

  useEffect(() => {
    if (!inProgress || live.proctored) return
    let wasHidden = document.visibilityState === 'hidden'

    function trackVisibility() {
      if (document.visibilityState === 'hidden') {
        wasHidden = true
      } else if (document.visibilityState === 'visible' && wasHidden) {
        wasHidden = false
        setTabWarning(({ count }) => ({ count: count + 1, visible: true }))
      }
    }

    document.addEventListener('visibilitychange', trackVisibility)
    return () => document.removeEventListener('visibilitychange', trackVisibility)
  }, [inProgress, live.proctored])

  const questionTicking = questionSeconds > 0
  useEffect(() => {
    if (!questionTicking && !coolingDown) return
    const tick = () => setNow(Date.now())
    const id = setInterval(tick, 250)
    document.addEventListener('visibilitychange', tick)
    return () => {
      clearInterval(id)
      document.removeEventListener('visibilitychange', tick)
    }
  }, [questionTicking, coolingDown])

  const expiryKey = questionSeconds === 0 ? `${nextQuestion.questionId}:${questionDeadline}` : null
  const refreshExpiredQuestion = useEffectEvent(() => checkProgress())
  useEffect(() => {
    if (!expiryKey || busy || needsRefresh || checkedDeadline.current === expiryKey) return
    checkedDeadline.current = expiryKey
    refreshExpiredQuestion()
  }, [expiryKey, busy, needsRefresh])

  function updateLive(state) {
    if (state.interviewId !== interviewId || !state.status) {
      throw new Error('Invalid live interview state')
    }
    if (
      state.status !== 'IN_PROGRESS' ||
      state.pendingQuestionId ||
      state.nextQuestion?.questionId !== nextQuestion?.questionId
    ) {
      setAnswer(state.nextQuestion?.codingProblem?.starterCode ?? '')
      setSampleResult(null)
      setConfirmAbandon(false)
    }
    setNow(Date.now())
    setLive(state)
    setNeedsRefresh(false)
  }

  function request(path, options = {}) {
    return fetch(base + path, {
      ...options,
      headers: { Authorization: `Bearer ${token}`, ...options.headers },
      signal: AbortSignal.timeout(options.method === 'POST' ? 60000 : 10000),
    })
  }

  async function refreshLive(afterAnswer = false) {
    setNeedsRefresh(true)
    try {
      const response = await request(`${sessionPath}/live`)
      if (!response.ok) {
        setError(
          response.status === 401
            ? 'Your session has expired. Sign out and sign in again.'
            : 'Could not check interview progress. Check again before submitting.'
        )
        return
      }
      const state = await response.json()
      updateLive(state)
      if (
        afterAnswer &&
        state.status === 'IN_PROGRESS' &&
        !state.pendingQuestionId &&
        state.nextQuestion?.questionId === nextQuestion?.questionId
      ) {
        setError('The server still shows this question as unanswered. Your draft is preserved below.')
      } else {
        setError('')
      }
    } catch {
      setError('Could not check interview progress. Check again before submitting.')
    }
  }

  async function testSamples() {
    setTesting(true)
    setSampleResult(null)
    setError('')
    try {
      const response = await request(`${sessionPath}/questions/${encodeURIComponent(nextQuestion.questionId)}/samples`, {
        method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({code:answer}),
      })
      if (!response.ok) throw new Error('Sample tests unavailable. Try again.')
      setSampleResult(await response.json())
    } catch (error) { setError(error.message) }
    finally { setTesting(false) }
  }

  async function processAnswer(retry) {
    setBusy(true)
    setError('')
    try {
      const response = retry
        ? await request(`${sessionPath}/questions/${encodeURIComponent(pendingQuestionId)}/retry`, { method: 'POST' })
        : await request('/evaluate', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ interviewId, questionId: nextQuestion.questionId, answer: answer.trim() }),
          })

      if (response.ok) {
        updateLive(await response.json())
      } else if (response.status === 401) {
        setError('Your session has expired. Sign out and sign in again.')
      } else if (response.status === 400) {
        setError('The server could not process this request. Check your answer and try again.')
      } else {
        await refreshLive(true)
      }
    } catch {
      await refreshLive(true)
    } finally {
      setBusy(false)
    }
  }

  async function checkProgress() {
    setBusy(true)
    setError('')
    try {
      await refreshLive()
    } finally {
      setBusy(false)
    }
  }

  async function abandonInterview() {
    setBusy(true)
    setError('')
    try {
      const response = await request(`${sessionPath}/abandon`, { method: 'POST' })
      if (response.ok) {
        updateLive(await response.json())
      } else {
        await refreshLive()
      }
    } catch {
      setError('Could not end the interview cleanly. Check interview progress.')
    } finally {
      setBusy(false)
      setConfirmAbandon(false)
    }
  }

  const openCompletedResults = useEffectEvent(() => onOpenResults(interviewId))
  useEffect(() => {
    if (status === 'COMPLETED') openCompletedResults()
  }, [status, interviewId])
  if (status === 'COMPLETED') return <p role="status">Opening interview results…</p>

  const total = Math.max(1, live.totalQuestions || 1)
  const progressPct = Math.min(100, Math.round((live.answeredQuestions / total) * 100))

  return createPortal(
    <div className="career-layout live-room-shell">
      <header className="live-room-bar">
        <h1 ref={headingRef} tabIndex={-1}>{status === 'ABANDONED' ? 'Interview ended' : nextQuestion?.codingProblem ? 'Coding interview' : 'Live interview'}</h1>
        <div className="live-room-progress">
          <span>{formatRole(role)} · {live.answeredQuestions} / {live.totalQuestions} accepted</span>
          <div className="progress-track" aria-hidden="true"><div className="progress-fill" style={{ width: progressPct + '%' }} /></div>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {questionSeconds !== null && <span role="timer" className="timer-pill"><Icon name="clock" />{formatCountdown(questionSeconds)}</span>}
          {inProgress && document.fullscreenEnabled && <Button variant="secondary" size="sm" onClick={() => {
            const operation = document.fullscreenElement ? document.exitFullscreen() : document.documentElement.requestFullscreen()
            operation.catch(() => setError('Could not change fullscreen mode.'))
          }}>Fullscreen</Button>}
          {inProgress && <Button variant="danger" size="sm" onClick={() => setConfirmAbandon(true)}>End interview early</Button>}
        </div>
      </header>
      <Card className="career-stack live-room-content">
        {inProgress && confirmAbandon && <Notice tone="warning" title="End this interview?"
          action={<div className="flex flex-wrap gap-2">
            <Button variant="danger" disabled={busy} onClick={abandonInterview}>Confirm end</Button>
            <Button variant="secondary" onClick={() => setConfirmAbandon(false)}>Keep going</Button>
          </div>}>Your saved answers stay in your history.</Notice>}
        {inProgress && tabWarning.visible && (
          <Notice
            tone="warning"
            title="Tab focus reminder"
            action={
              <Button
                variant="secondary"
                size="sm"
                onClick={() => setTabWarning((warning) => ({ ...warning, visible: false }))}
              >
                Dismiss warning
              </Button>
            }
          >
            The interview tab was hidden. Please stay on this tab while the timer is running. Tab returns after hiding: {tabWarning.count}.
          </Notice>
        )}

        {status === 'ABANDONED' && (
          <div className="career-stack">
            <Notice tone="warning" title="Session ended">
              {live.abandonReason === 'QUESTION_EXPIRED'
                ? 'Question time expired before an answer was submitted, so this interview has ended.'
                : 'This interview ended before all questions were answered.'}
            </Notice>
            <div className="flex flex-wrap gap-3">
              <Button variant="primary" onClick={() => onOpenResults(interviewId)}>
                View saved results
              </Button>
              {onRestart && (
                <Button variant="secondary" onClick={onRestart}>
                  Start another interview
                </Button>
              )}
            </div>
          </div>
        )}

        {status === 'IN_PROGRESS' && pendingQuestionId && (
          <div className="career-stack">
            <Notice tone="warning" title="Answer saved — processing interrupted">
              Your answer is saved. Evaluation or next-question generation did not finish. Retry processing the same answer, or end this session from the top bar.
            </Notice>
            <div className="flex flex-wrap items-center gap-3">
              <Button
                variant="primary"
                loading={busy}
                disabled={busy || needsRefresh || coolingDown}
                onClick={() => processAnswer(true)}
              >
                <Icon name="refresh" />
                {busy ? 'Retrying processing…' : 'Retry processing'}
              </Button>
              {coolingDown && (
                <span role="timer" className="text-sm font-medium text-ink-muted tabular-nums">
                  Retry available in {formatCountdown(retrySeconds)}
                </span>
              )}
            </div>
          </div>
        )}

        <div className="live-room-stage" data-layout={activeQuestion && !nextQuestion.codingProblem ? 'conversation' : nextQuestion?.codingProblem ? 'coding' : 'pending'}>
        {inProgress && <ProctoredRoom stream={mediaStream} monitor={live.proctored} sendEvent={event =>
          request(`${sessionPath}/events`, {method:'POST', headers:{'Content-Type':'application/json'},body:JSON.stringify(event)})
            .catch(() => setError('Could not save the browser event.'))} />}
        {activeQuestion && (
          <form
            className={nextQuestion.codingProblem ? "career-stack live-code-layout" : "live-question-layout"}
            onSubmit={(event) => {
              event.preventDefault()
              if (!busy && !testing && !needsRefresh && answer.trim()) processAnswer(false)
            }}
          >
            <div className="question-stage prototype-interviewer career-stack-sm">
              {!nextQuestion.codingProblem && <div className="prototype-interviewer-face"><AiInterviewerArt /></div>}
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs font-semibold uppercase tracking-wide text-ink-muted tabular-nums">
                  Question {live.answeredQuestions + 1} of {live.totalQuestions}
                </span>
                <div className="flex flex-wrap items-center gap-2">
                  {nextQuestion.topic && (
                    <StatusBadge tone="info">{nextQuestion.topic.replaceAll('_', ' ')}</StatusBadge>
                  )}
                  {nextQuestion.kind && <StatusBadge tone="info">{nextQuestion.kind === 'CODING' ? 'Coding' : 'Fundamentals'}</StatusBadge>}
                  {nextQuestion.followUp && <StatusBadge tone="neutral">Follow-up</StatusBadge>}
                  {nextQuestion.difficulty && (
                    <StatusBadge tone="neutral">{nextQuestion.difficulty}</StatusBadge>
                  )}
                </div>
              </div>
              <p className="question-stage-text">{nextQuestion.question}</p>
            </div>
            <div className="live-answer-column career-stack-sm">
            {nextQuestion.codingProblem ? <>
              <CodingWorkspace key={nextQuestion.questionId} problem={nextQuestion.codingProblem} code={answer}
                setCode={setAnswer} disabled={busy || testing || needsRefresh} onSamples={testSamples}
                submit={<Button type="submit" variant="primary" loading={busy}
                  disabled={busy || testing || needsRefresh || !answer.trim()}>{busy ? 'Submitting…' : 'Submit solution'}</Button>} />
              {testing && <p role="status">Running sample tests…</p>}
              {sampleResult && <p role="status">Sample run finished. Review your solution before submitting.</p>}
            </> : <div className="field-group">
              {voiceAvailable && <div className="live-answer-mode" role="group" aria-label="Answer mode">
                <Button variant="secondary" size="sm" aria-pressed={answerMode === 'voice'} onClick={() => setAnswerMode('voice')}>Voice</Button>
                <Button variant="secondary" size="sm" aria-pressed={answerMode === 'text'} onClick={() => setAnswerMode('text')}>Text</Button>
              </div>}
              <div className="field-label-row">
                <label htmlFor="interview-answer" className="field-label">
                  Your answer
                </label>
                <span className="field-hint">{answer.length} / 8,000</span>
              </div>
              <textarea
                id="interview-answer"
                className="ws-textarea"
                rows={6}
                maxLength={8000}
                required
                disabled={busy || needsRefresh}
                placeholder="Write a clear, structured answer…"
                value={answer}
                onChange={(event) => setAnswer(event.target.value)}
              />
              {answerMode === 'voice' && <VoiceAnswer key={nextQuestion.questionId} disabled={busy || needsRefresh}
                onTranscript={transcript => setAnswer(current => [current, transcript].filter(Boolean).join(' ').slice(0, 8000))} />}
            </div>}

            {!nextQuestion.codingProblem && <div className="flex flex-wrap items-center justify-between gap-3">
              <Button
                type="submit"
                variant="primary"
                loading={busy}
                disabled={busy || testing || needsRefresh || !answer.trim()}
              >
                {busy ? 'Submitting…' : 'Submit answer'}
              </Button>
            </div>}
            </div>
          </form>
        )}

        </div>

        {needsRefresh && (
          <div>
            <Button variant="secondary" disabled={busy} onClick={checkProgress}>
              <Icon name="refresh" />
              Check interview progress
            </Button>
          </div>
        )}

        <p role="status" className="sr-only">
          {busy ? 'Checking interview progress' : ''}
        </p>

        {error && <Notice tone="error">{error}</Notice>}
      </Card>
    </div>, document.body
  )
}
