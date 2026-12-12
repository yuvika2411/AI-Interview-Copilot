import { useEffect, useState } from 'react'
import InterviewResults from './InterviewResults.jsx'

function focusHeading(node) {
  node?.focus()
}

export default function LiveInterview({ apiBase, token, initialState, onSignOut }) {
  const [showResults, setShowResults] = useState(false)
  const [live, setLive] = useState(initialState)
  const [answer, setAnswer] = useState('')
  const [busy, setBusy] = useState(false)
  const [needsRefresh, setNeedsRefresh] = useState(false)
  const [error, setError] = useState('')
  const [now, setNow] = useState(Date.now)

  const { interviewId, nextQuestion, pendingQuestionId, retryAvailableAt, status } = live
  const retryTime = retryAvailableAt ? Date.parse(retryAvailableAt) : 0
  const coolingDown = Boolean(pendingQuestionId && retryTime > now)
  const base = `${apiBase}/api/users/interview`
  const sessionPath = `/${encodeURIComponent(interviewId)}`

  useEffect(() => {
    if (!coolingDown) return
    const id = setTimeout(() => setNow(Date.now()), Math.max(0, retryTime - Date.now()))
    return () => clearTimeout(id)
  }, [coolingDown, retryTime])

  function updateLive(state) {
    if (state.interviewId !== interviewId || !state.status) {
      throw new Error('Invalid live interview state')
    }
    if (state.status !== 'IN_PROGRESS' || state.pendingQuestionId ||
        state.nextQuestion?.questionId !== nextQuestion?.questionId) {
      setAnswer('')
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

  async function refreshLive() {
    setNeedsRefresh(true)
    try {
      const response = await request(`${sessionPath}/live`)
      if (!response.ok) {
        setError(response.status === 401
          ? 'Your session has expired. Sign out and sign in again.'
          : 'Could not check interview progress. Check again before submitting.')
        return
      }
      const state = await response.json()
      updateLive(state)
      if (state.status === 'IN_PROGRESS' && !state.pendingQuestionId &&
          state.nextQuestion?.questionId === nextQuestion?.questionId) {
        setError('The server still shows this question as unanswered. Your draft is here.')
      } else {
        setError('')
      }
    } catch {
      setError('Could not check interview progress. Check again before submitting.')
    }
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
        await refreshLive()
      }
    } catch {
      await refreshLive()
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

  if (showResults) {
    return <InterviewResults apiBase={apiBase} interviewId={interviewId} token={token} onSignOut={onSignOut} />
  }

  return (
    <>
      <h1 key={status} id="screen-title" tabIndex={-1} ref={focusHeading} className="auth-title">
        {status === 'COMPLETED' ? 'Interview complete' : 'Live interview'}
      </h1>
      <p className="auth-intro">{live.answeredQuestions} of {live.totalQuestions} answers accepted</p>
      {status === 'COMPLETED' && (
        <div className="auth-actions space-y-4">
          <p>You’ve answered all the questions.</p>
          <button type="button" className="action-button" onClick={() => setShowResults(true)}>View results</button>
        </div>
      )}
      {status === 'ABANDONED' && <p className="auth-actions">This interview has ended.</p>}
      {status === 'IN_PROGRESS' && pendingQuestionId && (
        <div className="auth-actions space-y-4">
          <p>Your answer was saved. Processing needs to finish before you can continue.</p>
          <button type="button" className="action-button" disabled={busy || needsRefresh || coolingDown}
            onClick={() => processAnswer(true)}>Retry processing</button>
          {coolingDown && <p className="text-sm text-ink-muted">Retry is temporarily unavailable.</p>}
        </div>
      )}
      {status === 'IN_PROGRESS' && nextQuestion && !pendingQuestionId && (
        <form className="auth-actions auth-fields" onSubmit={(event) => {
          event.preventDefault()
          if (!busy && !needsRefresh && answer.trim()) processAnswer(false)
        }}>
          <p className="field-control whitespace-pre-wrap break-words">{nextQuestion.question}</p>
          <div>
            <label htmlFor="interview-answer" className="auth-label">Your answer</label>
            <textarea id="interview-answer" className="field-control resize-y" rows={5} maxLength={8000}
              required disabled={busy || needsRefresh} value={answer} onChange={(event) => setAnswer(event.target.value)} />
          </div>
          <button className="action-button" type="submit" disabled={busy || needsRefresh || !answer.trim()}>
            {busy ? 'Submitting…' : 'Submit answer'}
          </button>
        </form>
      )}
      {needsRefresh && (
        <button type="button" className="action-button auth-actions" disabled={busy} onClick={checkProgress}>
          Check interview progress
        </button>
      )}
      <p role="status" className="sr-only">{busy ? 'Checking interview progress' : ''}</p>
      {error && <p role="alert" className="auth-error mt-3">{error}</p>}
      <button type="button" className="mt-5 min-h-11 rounded-sm text-sm font-semibold underline underline-offset-4"
        disabled={busy} onClick={onSignOut}>Sign out</button>
    </>
  )
}
