import { useEffect, useState } from 'react'
import InterviewResults from './InterviewResults.jsx'
import { DrillPanel, ReplayComparison } from './StudentPractice.jsx'
import { api, apiBase } from './studentApi.js'
import {
  Button,
  Card,
  EmptyState,
  Icon,
  Notice,
  PageHeader,
  StatusBadge,
  formatDateTime,
  formatRole,
  formatScore,
} from './components/ui.jsx'

function interviewStatusTone(status) {
  if (status === 'COMPLETED') return 'supported'
  if (status === 'IN_PROGRESS') return 'info'
  return 'weak'
}

function interviewStatusLabel(status) {
  if (!status) return 'Unknown'
  return status
    .toLowerCase()
    .split('_')
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
    .join(' ')
}

export default function StudentHistory({ token, onSignOut, headingRef, initialOpen, onConsumeInitialOpen, onResumeInterview }) {
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const [attempt, retry] = useState(0)
  const [index, setIndex] = useState(0)
  const [open, setOpen] = useState(initialOpen ?? null)

  useEffect(() => {
    if (initialOpen) {
      setOpen(initialOpen)
      onConsumeInitialOpen?.()
    }
  }, [initialOpen, onConsumeInitialOpen])

  useEffect(() => {
    const controller = new AbortController()
    const options = { signal: controller.signal }
    Promise.all([
      api('/interview/history?page=' + index, token, options),
      api('/practice/drills', token, options),
      api('/practice/replays', token, options),
    ])
      .then(([interviews, drills, replays]) => setData({ interviews, drills, replays }))
      .catch((err) => {
        if (!controller.signal.aborted) setError(err.message)
      })
    return () => controller.abort()
  }, [token, attempt, index])

  if (open) {
    return (
      <div className="career-stack">
        <div>
          <Button
            variant="secondary"
            size="sm"
            onClick={() => {
              setOpen(null)
              retry((n) => n + 1)
            }}
          >
            <Icon name="arrowLeft" />
            Back to history
          </Button>
        </div>
        {open.type === 'interview' ? (
          <InterviewResults apiBase={apiBase} interviewId={open.value} token={token} headingRef={headingRef} />
        ) : open.type === 'drill' ? (
          <DrillPanel initial={open.value} token={token} />
        ) : (
          <ReplayComparison replay={open.value} />
        )}
      </div>
    )
  }

  const allEmpty =
    data &&
    index === 0 &&
    !data.replays.length &&
    !data.drills.length &&
    !data.interviews.interviews.length

  return (
    <div className="career-stack">
      <PageHeader
        title="Interview analysis"
        subtitle="Revisit saved before-and-after answer comparisons, resume bullet drills, and mock interview results."
        headingRef={headingRef}
      />

      {error && (
        <Notice
          tone="error"
          title="Could not load history"
          action={
            <Button
              variant="secondary"
              size="sm"
              onClick={() => {
                setError('')
                retry((n) => n + 1)
              }}
            >
              Retry history
            </Button>
          }
        >
          {error}
        </Notice>
      )}

      {!data && !error && (
        <Card>
          <p role="status" className="section-copy">
            Loading your saved practice history…
          </p>
        </Card>
      )}

      {allEmpty && (
        <EmptyState
          icon="history"
          title="Your practice history is empty"
          description="Upload your resume to practice explaining specific project bullets, or start a timed mock interview to save your first evaluation."
          action={
            <div className="flex flex-wrap justify-center gap-3">
              <a className="btn-base btn-primary" href="#/resume">
                <Icon name="resume" />
                Upload your resume
              </a>
              <a className="btn-base btn-secondary" href="#/mock-interview">
                <Icon name="interview" />
                Start a mock interview
              </a>
            </div>
          }
        />
      )}

      {data && !allEmpty && (
        <div className="career-stack">
          <Card className="career-stack">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="section-heading">Answer improvements</h2>
                <p className="section-copy">Side-by-side comparisons of your original and improved attempts.</p>
              </div>
              <StatusBadge tone="neutral">{data.replays.length} saved</StatusBadge>
            </div>
            {!data.replays.length ? (
              <p className="section-copy">
                No replays yet. After completing a resume drill or mock answer, choose &ldquo;Retry original question&rdquo; to save a comparison.
              </p>
            ) : (
              <div className="history-list">
                {data.replays.map((replay) => (
                  <div className="history-row" key={replay.id}>
                    <div className="history-row-main">
                      <p className="history-row-title">{replay.question}</p>
                      <div className="history-row-meta">
                        <StatusBadge tone="info">
                          {formatScore(replay.before?.score)} → {formatScore(replay.after?.score)}
                        </StatusBadge>
                        {replay.before?.rubricVersion && <span>Rubric {replay.before.rubricVersion}</span>}
                        {replay.createdAt && <span>{formatDateTime(replay.createdAt)}</span>}
                      </div>
                    </div>
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() => setOpen({ type: 'replay', value: replay })}
                    >
                      Open comparison
                      <Icon name="arrowRight" />
                    </Button>
                  </div>
                ))}
              </div>
            )}
          </Card>

          <Card className="career-stack">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="section-heading">Resume drills</h2>
                <p className="section-copy">Focused questions and follow-ups tied to your saved resume bullets.</p>
              </div>
              <StatusBadge tone="neutral">{data.drills.length} saved</StatusBadge>
            </div>
            {!data.drills.length ? (
              <p className="section-copy">
                No drills yet. Open <a className="inline-link" href="#/resume">Resume</a> and pick &ldquo;Practice explaining this&rdquo; beside a bullet.
              </p>
            ) : (
              <div className="history-list">
                {data.drills.map((drill) => {
                  const answeredCount = drill.answers?.length ?? 0
                  const latestScore = answeredCount ? drill.answers[answeredCount - 1]?.score : null
                  return (
                    <div className="history-row" key={drill.id}>
                      <div className="history-row-main">
                        <p className="history-row-title">{drill.bullet}</p>
                        <div className="history-row-meta">
                          <StatusBadge tone={answeredCount >= 2 ? 'supported' : answeredCount === 1 ? 'info' : 'neutral'}>
                            {answeredCount}/2 answers
                          </StatusBadge>
                          {latestScore !== null && latestScore !== undefined && (
                            <span className="tabular-nums">Latest: {formatScore(latestScore)}</span>
                          )}
                          {drill.createdAt && <span>{formatDateTime(drill.createdAt)}</span>}
                        </div>
                      </div>
                      <Button
                        variant="secondary"
                        size="sm"
                        onClick={() => setOpen({ type: 'drill', value: drill })}
                      >
                        Open drill
                        <Icon name="arrowRight" />
                      </Button>
                    </div>
                  )
                })}
              </div>
            )}
          </Card>

          <Card className="career-stack">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="section-heading">Mock interviews</h2>
                <p className="section-copy">Timed General and Java Backend Developer practice sessions.</p>
              </div>
              <StatusBadge tone="neutral">Page {index + 1}</StatusBadge>
            </div>
            {!data.interviews.interviews.length ? (
              <p className="section-copy">No mock interviews on this page.</p>
            ) : (
              <div className="history-list">
                {data.interviews.interviews.map((item) => (
                  <div className="history-row" key={item.interviewId}>
                    <div className="history-row-main">
                      <p className="history-row-title">
                        {formatRole(item.role)} mock interview
                      </p>
                      <div className="history-row-meta">
                        <StatusBadge tone={interviewStatusTone(item.status)}>
                          {interviewStatusLabel(item.status)}
                        </StatusBadge>
                        <span className="tabular-nums">
                          {item.answeredQuestions}/{item.totalQuestions} answers
                        </span>
                        {item.status === 'COMPLETED' && (
                          <span className="tabular-nums">Score: {formatScore(item.overallScore)}</span>
                        )}
                        {item.round && <span>{item.round.replaceAll('_', ' ').toLowerCase()}</span>}
                        {item.startedAt && <span>{formatDateTime(item.startedAt)}</span>}
                      </div>
                    </div>
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() => item.status === 'IN_PROGRESS' ? onResumeInterview(item.interviewId) : setOpen({ type: 'interview', value: item.interviewId })}
                    >
                      {item.status === 'IN_PROGRESS' ? 'Resume interview' : 'View results'}
                      <Icon name="arrowRight" />
                    </Button>
                  </div>
                ))}
              </div>
            )}
            {(index > 0 || data.interviews.hasNext) && (
              <div className="flex flex-wrap gap-3 pt-1">
                <Button
                  variant="secondary"
                  size="sm"
                  disabled={index === 0}
                  onClick={() => {
                    setData(null)
                    setIndex(index - 1)
                  }}
                >
                  <Icon name="arrowLeft" />
                  Previous
                </Button>
                <Button
                  variant="secondary"
                  size="sm"
                  disabled={!data.interviews.hasNext}
                  onClick={() => {
                    setData(null)
                    setIndex(index + 1)
                  }}
                >
                  Next
                  <Icon name="arrowRight" />
                </Button>
              </div>
            )}
          </Card>
        </div>
      )}
    </div>
  )
}
