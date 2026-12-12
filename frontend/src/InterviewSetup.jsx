import { useState } from 'react'

const javaRole = 'JAVA_BACKEND_DEVELOPER'
const questionCounts = Array.from({ length: 20 }, (_, index) => index + 1)

function focusHeading(node) {
  node?.focus()
}

export default function InterviewSetup({ apiBase, session, onSignOut }) {
  const [role, setRole] = useState('')
  const [description, setDescription] = useState('')
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const [interview, setInterview] = useState(null)

  async function startInterview(event) {
    event.preventDefault()
    const { totalQuestions } = Object.fromEntries(new FormData(event.currentTarget))
    const context = role ? { role } : null
    const jobDescription = description.trim()
    if (context && jobDescription) {
      context.jobDescription = jobDescription
    }

    setPending(true)
    setError('')

    try {
      const headers = { Authorization: `Bearer ${session.token}` }
      if (context) {
        headers['Content-Type'] = 'application/json'
      }
      const response = await fetch(`${apiBase}/api/users/interview/start?totalQuestions=${encodeURIComponent(totalQuestions)}`, {
        method: 'POST',
        headers,
        body: context ? JSON.stringify(context) : undefined,
      })

      if (response.status === 401) {
        setError('Your session has expired. Sign out and sign in again.')
        return
      }
      if (response.status === 400) {
        setError('Check your interview options and job description, then try again.')
        return
      }
      if (!response.ok) {
        setError('Could not start the interview. Please try again.')
        return
      }

      const { interviewId, nextQuestion } = await response.json()
      if (!interviewId || !nextQuestion?.questionId || !nextQuestion.question?.trim()) {
        throw new Error('Missing first question')
      }
      setInterview({ interviewId, question: nextQuestion, totalQuestions })
    } catch {
      setError('Could not load the first question. Check your connection and try again.')
    } finally {
      setPending(false)
    }
  }

  return (
    <>
      <h1 key={interview ? 'question' : 'setup'} id="screen-title" tabIndex={-1}
        ref={focusHeading} className="auth-title">
        {interview ? 'First question' : 'Interview setup'}
      </h1>
      <p className="auth-intro">{session.email}</p>
      {interview ? (
        <section className="auth-actions" aria-label="Interview question">
          <p className="auth-label">Question 1 of {interview.totalQuestions}</p>
          <p className="field-control whitespace-pre-wrap break-words">{interview.question.question}</p>
        </section>
      ) : (
        <form onSubmit={startInterview} className="auth-actions">
          <fieldset disabled={pending} className="auth-fields">
            <div>
              <label htmlFor="interview-role" className="auth-label">Interview mode</label>
              <select id="interview-role" className="field-control" value={role} onChange={(event) => setRole(event.target.value)}>
                <option value="">General</option>
                <option value={javaRole}>Java Backend Developer</option>
              </select>
            </div>
            <div>
              <label htmlFor="question-count" className="auth-label">Question count</label>
              <select id="question-count" name="totalQuestions" className="field-control" defaultValue="5">
                {questionCounts.map((count) => <option key={count} value={count}>{count}</option>)}
              </select>
            </div>
            {role === javaRole && (
              <div>
                <label htmlFor="job-description" className="auth-label">Job description (optional)</label>
                <textarea id="job-description" className="field-control resize-y" rows={4} maxLength={4000}
                  aria-describedby="description-limit" value={description} onChange={(event) => setDescription(event.target.value)} />
                <p id="description-limit" className="mt-2 text-sm text-ink-muted">Up to 4,000 characters.</p>
              </div>
            )}
            <button type="submit" className="action-button">{pending ? 'Starting interview…' : 'Start interview'}</button>
          </fieldset>
          <p role="status" className="sr-only">{pending ? 'Starting interview' : ''}</p>
          {error && <p role="alert" className="auth-error mt-3">{error}</p>}
        </form>
      )}
      <button type="button" disabled={pending} className="mt-5 min-h-11 rounded-sm text-sm font-semibold underline underline-offset-4 disabled:opacity-60"
        onClick={onSignOut}>Sign out</button>
    </>
  )
}
