import { useState } from 'react'
import { api } from './studentApi.js'
import { Button, Card, Icon, Notice, RubricGrid, StatusBadge, formatScore } from './components/ui.jsx'

export function DrillPanel({ initial, token }) {
  const [drill, setDrill] = useState(initial)
  const [answer, setAnswer] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const turn = drill.answers.length
  const path = '/practice/drills/' + encodeURIComponent(drill.id)

  async function submit(event) {
    event.preventDefault()
    if (!answer.trim() || busy) return
    setBusy(true)
    setError('')
    try {
      setDrill(
        await api(path + '/answers?turn=' + turn, token, {
          method: 'POST',
          data: { answer: answer.trim() },
        })
      )
      setAnswer('')
    } catch (err) {
      if (err.status === 409) {
        try {
          const saved = await api(path, token)
          setDrill(saved)
          if (saved.answers.length > turn) setAnswer('')
        } catch (refreshError) {
          setError(refreshError.message)
        }
      } else {
        setError(err.message)
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="career-stack">
      <Card className="career-stack">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="section-heading">Defend Your Resume</h2>
            <p className="section-copy">
              Explain your contribution, trade-offs, and evidence for this resume bullet.
            </p>
          </div>
          <StatusBadge tone={turn >= 2 ? 'supported' : 'info'}>
            {turn === 0 ? 'Initial question' : turn === 1 ? 'Follow-up turn' : 'Drill complete'}
          </StatusBadge>
        </div>

        <div className="career-stack-sm">
          <h3 className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Original bullet</h3>
          <blockquote className="quote-box">{drill.bullet}</blockquote>
        </div>

        <div className="question-stage career-stack-sm">
          <h3 className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Original question</h3>
          <p className="question-stage-text">{drill.question}</p>
        </div>

        {drill.answers[0] && (
          <div className="surface-subcard career-stack-sm">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="font-semibold">First answer feedback</h3>
              <StatusBadge tone="info">Score: {formatScore(drill.answers[0].score)}</StatusBadge>
            </div>
            {drill.answers[0].answer && (
              <p className="text-sm text-ink-muted whitespace-pre-wrap">{drill.answers[0].answer}</p>
            )}
            <p className="text-sm leading-relaxed">{drill.answers[0].feedback}</p>
            <RubricGrid rubricScores={drill.answers[0].rubricScores} />
          </div>
        )}

        {drill.followUp && (
          <div className="question-stage career-stack-sm">
            <h3 className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Follow-up question</h3>
            <p className="question-stage-text">{drill.followUp}</p>
          </div>
        )}

        {turn < 2 ? (
          <form className="career-stack" onSubmit={submit}>
            <div className="field-group">
              <div className="field-label-row">
                <label htmlFor="drill-answer" className="field-label">
                  {turn ? 'Your follow-up answer' : 'Your drill answer'}
                </label>
                <span className="field-hint">{answer.length} / 8,000</span>
              </div>
              <textarea
                id="drill-answer"
                className="ws-textarea"
                rows={5}
                value={answer}
                maxLength={8000}
                required
                disabled={busy}
                placeholder="Describe what you built, why you made that choice, and how you verified it…"
                onChange={(event) => setAnswer(event.target.value)}
              />
            </div>
            <div>
              <Button type="submit" variant="primary" loading={busy} disabled={busy || !answer.trim()}>
                {busy ? 'Evaluating…' : turn ? 'Submit follow-up answer' : 'Submit drill answer'}
              </Button>
            </div>
          </form>
        ) : (
          <div className="surface-subcard career-stack-sm">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="font-semibold">Follow-up answer feedback</h3>
              <StatusBadge tone="supported">Score: {formatScore(drill.answers[1].score)}</StatusBadge>
            </div>
            {drill.answers[1].answer && (
              <p className="text-sm text-ink-muted whitespace-pre-wrap">{drill.answers[1].answer}</p>
            )}
            <p className="text-sm leading-relaxed">{drill.answers[1].feedback}</p>
            <RubricGrid rubricScores={drill.answers[1].rubricScores} />
          </div>
        )}

        {error && <Notice tone="error">{error}</Notice>}
      </Card>

    </div>
  )
}

export function ReplayForm({ token, source, sourceId, questionId, question }) {
  const [open, setOpen] = useState(false)
  const [draft, setDraft] = useState('')
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const [replay, setReplay] = useState(null)

  async function submit(event) {
    event.preventDefault()
    if (!draft.trim() || pending) return
    setPending(true)
    setError('')
    try {
      setReplay(
        await api('/practice/replays', token, {
          method: 'POST',
          data: { source, sourceId, questionId, answer: draft.trim() },
        })
      )
    } catch (err) {
      setError(
        err.status === 409
          ? 'This answer uses a rubric version that is unavailable for another attempt.'
          : err.message
      )
    } finally {
      setPending(false)
    }
  }

  if (replay) return <ReplayComparison replay={replay} />

  if (!open) {
    return (
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h3 className="font-semibold">Improve your original answer</h3>
          <p className="section-copy">
            Try the original question again and compare your first and second attempts side by side.
          </p>
        </div>
        <Button variant="secondary" onClick={() => setOpen(true)}>
          <Icon name="refresh" />
          Improve Your Answer
        </Button>
      </div>
    )
  }

  return (
    <form className="career-stack" onSubmit={submit}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="section-heading">Improve Your Answer</h3>
        <Button variant="ghost" size="sm" disabled={pending} onClick={() => setOpen(false)}>
          Cancel
        </Button>
      </div>

      <div className="question-stage career-stack-sm">
        <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">
          Exact original question you are improving
        </p>
        <p className="question-stage-text">{question}</p>
      </div>

      <div className="field-group">
        <div className="field-label-row">
          <label htmlFor={`replay-draft-${sourceId}-${questionId || 'drill'}`} className="field-label">
            New attempt
          </label>
          <span className="field-hint">{draft.length} / 8,000</span>
        </div>
        <textarea
          id={`replay-draft-${sourceId}-${questionId || 'drill'}`}
          className="ws-textarea"
          rows={5}
          required
          maxLength={8000}
          disabled={pending}
          value={draft}
          placeholder="Write a stronger answer to the original question above…"
          onChange={(event) => setDraft(event.target.value)}
        />
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <Button type="submit" variant="primary" loading={pending} disabled={pending || !draft.trim()}>
          {pending ? 'Comparing attempts…' : 'Evaluate new attempt'}
        </Button>
      </div>

      {error && <Notice tone="error">{error}</Notice>}
    </form>
  )
}

function AttemptCard({ title, tone, attempt }) {
  return (
    <article className="surface-subcard career-stack">
      <div className="flex flex-wrap items-center justify-between gap-2 pb-2 border-b border-[#dfeae3]">
        <h3 className="font-semibold text-base">{title}</h3>
        <StatusBadge tone={tone}>{formatScore(attempt?.score)}</StatusBadge>
      </div>

      <div className="career-stack-sm">
        <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Submitted answer</p>
        <p className="text-sm leading-relaxed whitespace-pre-wrap">{attempt?.answer || 'Unavailable'}</p>
      </div>

      <div className="career-stack-sm">
        <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Evaluation feedback</p>
        <p className="text-sm leading-relaxed text-ink-muted">{attempt?.feedback || 'Feedback unavailable.'}</p>
      </div>

      {attempt?.rubricScores && (
        <div className="career-stack-sm">
          <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Rubric breakdown</p>
          <RubricGrid rubricScores={attempt.rubricScores} />
        </div>
      )}
    </article>
  )
}

export function ReplayComparison({ replay }) {
  const { comparison, before, after } = replay
  const hasBothScores = Number.isFinite(before?.score) && Number.isFinite(after?.score)
  const delta = hasBothScores ? Number((after.score - before.score).toFixed(2)) : null

  return (
    <Card className="career-stack" aria-label="Improve Your Answer">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="section-heading">Improve Your Answer</h2>
          <p className="section-copy">
            First attempt is preserved alongside your second attempt under the same rubric.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {before?.rubricVersion && (
            <StatusBadge tone="neutral">Rubric {before.rubricVersion}</StatusBadge>
          )}
          {delta !== null && (
            <StatusBadge tone={delta > 0 ? 'supported' : delta === 0 ? 'info' : 'weak'}>
              {delta > 0 ? `+${delta}` : delta} pts ({formatScore(before.score)} → {formatScore(after.score)})
            </StatusBadge>
          )}
        </div>
      </div>

      <div className="question-stage career-stack-sm">
        <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Original question</p>
        <p className="question-stage-text">{replay.question}</p>
      </div>

      {/* Side-by-side on desktop, stacked on mobile */}
      <div className="career-grid-2">
        <AttemptCard title="First attempt" tone="neutral" attempt={before} />
        <AttemptCard title="Second attempt" tone="supported" attempt={after} />
      </div>

      <div className="career-grid-2">
        <section className="surface-subcard career-stack-sm">
          <div className="flex items-center gap-2">
            <StatusBadge tone="supported">Concrete improvement</StatusBadge>
          </div>
          <p className="text-sm leading-relaxed">{comparison?.improvement}</p>
          <div className="career-stack-sm pt-1">
            <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">First attempt excerpt</p>
            <blockquote className="quote-box quote-box-muted">&ldquo;{comparison?.beforeExcerpt}&rdquo;</blockquote>
          </div>
          <div className="career-stack-sm">
            <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Second attempt excerpt</p>
            <blockquote className="quote-box">&ldquo;{comparison?.afterExcerpt}&rdquo;</blockquote>
          </div>
        </section>

        <section className="surface-subcard career-stack-sm">
          <div className="flex items-center gap-2">
            <StatusBadge tone="weak">Remaining gap</StatusBadge>
          </div>
          <p className="text-sm leading-relaxed">{comparison?.remainingGap}</p>
          <div className="career-stack-sm pt-1">
            <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">Supporting excerpt</p>
            <blockquote className="quote-box quote-box-muted">&ldquo;{comparison?.gapExcerpt}&rdquo;</blockquote>
          </div>
        </section>
      </div>
    </Card>
  )
}
