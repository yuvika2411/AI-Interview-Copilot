import { useEffect, useState } from 'react'

const dimensions = [
  ['correctness', 'Correctness'],
  ['relevance', 'Relevance'],
  ['clarity', 'Clarity'],
  ['completeness', 'Completeness'],
]

function scoreText(score) {
  return Number.isFinite(score) ? `${score} / 10` : 'Unavailable'
}

function answerCount(count) {
  return Number.isInteger(count) ? `${count} ${count === 1 ? 'answer' : 'answers'}` : 'Answer count unavailable'
}

function focusHeading(node) {
  node?.focus()
}

function SavedResults({ results }) {
  const { overallScore, questions = [], answers = [], performanceSummary } = results
  const rubric = performanceSummary?.rubricAverages
  const topics = performanceSummary?.topics ?? []
  const answersByQuestion = new Map(answers.map((answer) => [answer.questionId, answer]))

  return (
    <div className="auth-actions space-y-6">
      <section className="field-control" aria-labelledby="overall-title">
        <h2 id="overall-title" className="auth-label">Overall score</h2>
        <p className="font-display text-2xl font-semibold">{scoreText(overallScore)}</p>
      </section>

      <section aria-labelledby="rubric-title">
        <h2 id="rubric-title" className="font-display text-xl font-semibold">Rubric averages</h2>
        {(rubric || Number.isInteger(performanceSummary?.rubricAnswerCount)) && (
          <p className="text-sm text-ink-muted">Based on {answerCount(performanceSummary?.rubricAnswerCount)}</p>
        )}
        {rubric ? (
          <dl className="field-control mt-2 grid grid-cols-2 gap-3">
            {dimensions.map(([key, label]) => (
              <div key={key}>
                <dt className="auth-label">{label}</dt>
                <dd>{scoreText(rubric[key])}</dd>
              </div>
            ))}
          </dl>
        ) : <p className="mt-2 text-sm text-ink-muted">Rubric scores are unavailable for this interview.</p>}
      </section>

      <section aria-labelledby="topics-title">
        <h2 id="topics-title" className="font-display text-xl font-semibold">Topic averages</h2>
        {topics.length ? (
          <dl className="field-control mt-2 space-y-3">
            {topics.map(({ topic, averageScore, answerCount: count }) => (
              <div key={topic}>
                <dt className="auth-label">{topic.replaceAll('_', ' ')}</dt>
                <dd>{scoreText(averageScore)} <span className="text-sm text-ink-muted">({answerCount(count)})</span></dd>
              </div>
            ))}
          </dl>
        ) : <p className="mt-2 text-sm text-ink-muted">Topic averages are unavailable for this interview.</p>}
      </section>

      <section aria-labelledby="review-title">
        <h2 id="review-title" className="font-display text-xl font-semibold">Question review</h2>
        <ol className="mt-2 space-y-3">
          {questions.map(({ questionId, question }, index) => {
            const saved = answersByQuestion.get(questionId)
            return (
              <li className="field-control space-y-3 whitespace-pre-wrap break-words" key={questionId}>
                <h3 className="font-semibold">Question {index + 1}</h3>
                <p>{question}</p>
                <dl className="space-y-3">
                  <div>
                    <dt className="auth-label">Submitted answer</dt>
                    <dd>{saved?.answer ?? 'Unavailable'}</dd>
                  </div>
                  <div>
                    <dt className="auth-label">Score</dt>
                    <dd>{scoreText(saved?.score)}</dd>
                  </div>
                  {saved?.feedback && (
                    <div>
                      <dt className="auth-label">Feedback</dt>
                      <dd>{saved.feedback}</dd>
                    </div>
                  )}
                </dl>
              </li>
            )
          })}
        </ol>
      </section>
    </div>
  )
}

export default function InterviewResults({ apiBase, interviewId, token, onSignOut }) {
  const [attempt, setAttempt] = useState(0)
  const [results, setResults] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    const controller = new AbortController()

    async function loadResults() {
      try {
        const response = await fetch(`${apiBase}/api/users/interview/${encodeURIComponent(interviewId)}/results`, {
          headers: { Authorization: `Bearer ${token}` },
          signal: AbortSignal.any([controller.signal, AbortSignal.timeout(10000)]),
        })
        if (response.status === 401) {
          setError('Your session has expired. Sign out and sign in again.')
          return
        }
        if (!response.ok) throw new Error('Results request failed')
        const saved = await response.json()
        if (saved.interviewId !== interviewId || !Array.isArray(saved.questions) || !Array.isArray(saved.answers)) {
          throw new Error('Invalid interview results')
        }
        setResults(saved)
      } catch {
        if (!controller.signal.aborted) setError('Could not load your results. Please try again.')
      }
    }

    loadResults()
    return () => controller.abort()
  }, [apiBase, interviewId, token, attempt])

  return (
    <>
      <h1 id="screen-title" tabIndex={-1} ref={focusHeading} className="auth-title">Interview results</h1>
      {!results && !error && <p role="status" className="auth-intro">Loading saved results…</p>}
      {error && (
        <div className="auth-actions space-y-3">
          <p role="alert" className="auth-error">{error}</p>
          <button type="button" className="action-button" onClick={() => {
            setError('')
            setAttempt(attempt + 1)
          }}>Retry results</button>
        </div>
      )}
      {results && <SavedResults results={results} />}
      <button type="button" className="mt-5 min-h-11 rounded-sm text-sm font-semibold underline underline-offset-4"
        onClick={onSignOut}>Sign out</button>
    </>
  )
}
