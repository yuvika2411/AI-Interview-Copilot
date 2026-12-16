import { useEffect, useState } from 'react'
import { signalLabels } from './ProctoredRoom.jsx'
import { CodingVerdict } from './CodingWorkspace.jsx'
import { ReplayForm } from './StudentPractice.jsx'
import {
  Button,
  Card,
  Notice,
  PageHeader,
  RubricGrid,
  StatusBadge,
  formatRole,
  formatDateTime,
  formatScore,
} from './components/ui.jsx'

function answerCount(count) {
  return Number.isInteger(count) ? `${count} ${count === 1 ? 'answer' : 'answers'}` : 'Answer count unavailable'
}

const reportTabs = [['summary', 'Performance summary'], ['review', 'Question-by-question review']]

function SavedResults({ results, token }) {
  const [tab, setTab] = useState('summary')
  const { overallScore, questions = [], answers = [], performanceSummary, role, answeredQuestions, totalQuestions } = results
  const scored = answers.filter(answer => Number.isFinite(answer.score))
  const codingScores = scored.filter(item => item.codingResult)
  const fundamentalsScores = scored.filter(item => !item.codingResult)
  const average = items => items.length ? items.reduce((total, item) => total + item.score, 0) / items.length : null
  const endedEarly = results.status === 'ABANDONED'
  const displayScore = scored.length ? endedEarly ? average(scored) : overallScore : null
  const strengths = [...new Set(scored.flatMap(answer => answer.strengths ?? []))]
  const improvements = [...new Set(scored.flatMap(answer => answer.weaknesses ?? []))].slice(0, 2)
  const rubric = performanceSummary?.rubricAverages
  const topics = performanceSummary?.topics ?? []
  const answersByQuestion = new Map(answers.map((answer) => [answer.questionId, answer]))

  return (
    <div className="career-stack interview-report">
      <div className="resume-tabs" role="tablist" aria-label="Interview report sections">
        {reportTabs.map(([id, label], index) => <button key={id} type="button" role="tab" id={'report-tab-' + id}
          aria-controls={'report-panel-' + id} aria-selected={tab === id} tabIndex={tab === id ? 0 : -1}
          onClick={() => setTab(id)} onKeyDown={event => {
            const next = { ArrowLeft: 1 - index, ArrowRight: 1 - index, Home: 0, End: 1 }[event.key]
            if (next === undefined) return
            event.preventDefault()
            const nextId = reportTabs[next][0]
            setTab(nextId)
            document.getElementById('report-tab-' + nextId)?.focus()
          }}>{label}</button>)}
      </div>
      <div role="tabpanel" id="report-panel-summary" aria-labelledby="report-tab-summary" hidden={tab !== 'summary'} className="career-stack">
      {/* Summary Scores Group */}
      <Card className="career-stack" aria-labelledby="summary-scores-heading">
        <div className="flex flex-wrap items-start justify-between gap-3 pb-3 border-b border-[#e3ece6]">
          <div>
            <h2 id="summary-scores-heading" className="section-heading">
              Performance summary
            </h2>
            <p className="section-copy">
              {formatRole(role)} · {results.round?.replaceAll('_', ' ').toLowerCase() ?? 'General practice'} · {answeredQuestions} of {totalQuestions} questions answered
              {results.completedAt && <> · {formatDateTime(results.completedAt)}</>}
            </p>
          </div>
          <div className="text-left sm:text-right">
            <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">{endedEarly ? 'Partial score' : 'Overall score'}</p>
            <p className="room-score-ring" style={{ "--score-angle": (Number.isFinite(displayScore) ? Math.max(0, Math.min(10, displayScore)) * 36 : 0) + "deg" }}>{formatScore(displayScore)}</p>
          </div>
        </div>

        <p className="section-copy">{endedEarly
          ? 'This interview ended early. The partial score averages the evaluated answers saved so far.'
          : 'The overall score averages the saved answer scores.'}</p>
        {codingScores.length > 0 && <dl className="career-grid-2">
          <div><dt>Fundamentals</dt><dd>{formatScore(average(fundamentalsScores))} · {answerCount(fundamentalsScores.length)}</dd></div>
          <div><dt>Coding</dt><dd>{formatScore(average(codingScores))} · {answerCount(codingScores.length)}</dd></div>
        </dl>}
        {strengths.length > 0 && <p><strong>What went well:</strong> {strengths[0]}</p>}
        {improvements.length > 0 && <div><strong>Improve next</strong><ul className="list-disc pl-5">{improvements.map(item => <li key={item}>{item}</li>)}</ul></div>}
        <div className="career-stack">
          <section className="career-stack-sm" aria-labelledby="rubric-title">
            <div className="flex flex-wrap items-baseline justify-between gap-2">
              <h3 id="rubric-title" className="font-semibold">
                Rubric averages
              </h3>
              {(rubric || Number.isInteger(performanceSummary?.rubricAnswerCount)) && (
                <span className="text-xs text-ink-muted">
                  Based on {answerCount(performanceSummary?.rubricAnswerCount)}
                </span>
              )}
            </div>
            {rubric ? (
              <RubricGrid rubricScores={rubric} />
            ) : (
              <p className="section-copy">Rubric scores are unavailable for this interview.</p>
            )}
          </section>

          <section className="career-stack-sm" aria-labelledby="topics-title">
            <h3 id="topics-title" className="font-semibold">
              Topic averages
            </h3>
            {topics.length ? (
              <dl className="career-stack-sm">
                {topics.map(({ topic, averageScore, answerCount: count }) => (
                  <div className="surface-subcard flex flex-wrap items-center justify-between gap-2" key={topic}>
                    <div>
                      <dt className="font-semibold text-sm">{topic.replaceAll('_', ' ')}</dt>
                      <dd className="text-xs text-ink-muted">{answerCount(count)}</dd>
                    </div>
                    <StatusBadge tone="info">{formatScore(averageScore)}</StatusBadge>
                  </div>
                ))}
              </dl>
            ) : (
              <p className="section-copy">Topic averages are unavailable for this interview.</p>
            )}
          </section>
        </div>
      </Card>

      {results.proctoredEvents?.length > 0 && <Card className="career-stack-sm">
        <h2 className="section-heading">Proctored Practice events</h2>
        <ul>{results.proctoredEvents.map(event => <li key={event.id}>
          {formatDateTime(event.recordedAt)} · {event.signals.map(signal => signalLabels[signal]).join(' ')}
        </li>)}</ul>
      </Card>}

      </div>
      <div role="tabpanel" id="report-panel-review" aria-labelledby="report-tab-review" hidden={tab !== 'review'}>
      {/* Question-by-Question Review Group */}
      <Card className="career-stack" aria-labelledby="review-title">
        <div>
          <h2 id="review-title" className="section-heading">
            Question-by-question review
          </h2>
          <p className="section-copy">
            Review each submitted answer and feedback, or retry an eligible question to compare attempts.
          </p>
        </div>

        <ol className="career-stack">
          {questions.map(({ questionId, question, topic, difficulty, followUp }, index) => {
            const saved = answersByQuestion.get(questionId)
            return (
              <li className="surface-subcard career-stack report-question" key={questionId}>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <h3 className="font-semibold">Question {index + 1}</h3>
                    {topic && <StatusBadge tone="info">{topic.replaceAll('_', ' ')}</StatusBadge>}
                    {followUp && <StatusBadge tone="neutral">Follow-up</StatusBadge>}
                    {difficulty && <StatusBadge tone="neutral">{difficulty}</StatusBadge>}
                  </div>
                  <StatusBadge tone={Number.isFinite(saved?.score) ? 'supported' : 'neutral'}>
                    Score: {formatScore(saved?.score)}
                  </StatusBadge>
                </div>

                <p className="font-medium leading-relaxed">{question}</p>

                <details className="report-answer-details"><summary className="inline-link">Review answer and rubric</summary>
                <div className="career-stack-sm">
                <dl className="career-stack-sm pt-2">
                  <div className="career-stack-sm">
                    <dt className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Submitted answer</dt>
                    <dd className="text-sm leading-relaxed">{saved?.answer ?? 'Unavailable'}</dd>
                  </div>
                  {saved?.feedback && (
                    <div className="career-stack-sm">
                      <dt className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Feedback</dt>
                      <dd className="text-sm leading-relaxed text-ink-muted">{saved.feedback}</dd>
                    </div>
                  )}
                </dl>
                {saved?.codingResult && <CodingVerdict result={saved.codingResult} />}
                {saved?.rubricScores && <RubricGrid rubricScores={saved.rubricScores} />}
                {saved?.strengths?.length > 0 && <section className="career-stack-sm"><h4>What worked</h4><ul className="list-disc pl-5">{saved.strengths.map((item, position) => <li key={position}>{item}</li>)}</ul></section>}
                {saved?.weaknesses?.length > 0 && <section className="career-stack-sm"><h4>What to improve</h4><ul className="list-disc pl-5">{saved.weaknesses.map((item, position) => <li key={position}>{item}</li>)}</ul></section>}
                {saved?.improvedAnswer && <section className="career-stack-sm"><h4>A stronger answer</h4><p>{saved.improvedAnswer}</p></section>}
                </div>
                </details>

                {results.status === 'COMPLETED' && saved?.rubricScores && saved.rubricVersion && (
                  <div className="pt-3 border-t border-[#e1ebe4]">
                    <ReplayForm
                      token={token}
                      source="INTERVIEW"
                      sourceId={results.interviewId}
                      questionId={questionId}
                      question={question}
                    />
                  </div>
                )}
              </li>
            )
          })}
        </ol>
      </Card>
      </div>
    </div>
  )
}

export default function InterviewResults({ apiBase, interviewId, token, headingRef }) {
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
        if (response.status === 409) {
          setError('This interview is still in progress. Go back to Interview analysis and resume it to finish your report.')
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
    <div className="career-stack">
      <PageHeader
        title="Interview results"
        subtitle="Saved rubric summary, topic breakdown, and per-question review."
        headingRef={headingRef}
      />

      {!results && !error && (
        <Card>
          <p role="status" className="section-copy">
            Loading saved results…
          </p>
        </Card>
      )}

      {error && (
        <Notice
          tone="error"
          title="Could not load interview results"
          action={
            <Button
              variant="secondary"
              size="sm"
              onClick={() => {
                setError('')
                setAttempt(attempt + 1)
              }}
            >
              Retry results
            </Button>
          }
        >
          {error}
        </Notice>
      )}

      {results && <SavedResults results={results} token={token} />}
    </div>
  )
}
