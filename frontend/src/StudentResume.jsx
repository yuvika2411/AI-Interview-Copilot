import { useEffect, useState } from 'react'
import { DrillPanel } from './StudentPractice.jsx'
import { api } from './studentApi.js'
import { Button, Card, EmptyState, Icon, Notice, PageHeader, StatusBadge } from './components/ui.jsx'

const resumeTabs = [['overview', 'Overview'], ['feedback', 'Feedback'], ['bullets', 'Bullets'], ['job', 'Job match']]

const supportMeta = {
  SUPPORTED: { label: 'Supported', tone: 'supported' },
  WEAK: { label: 'Weak evidence', tone: 'weak' },
  MISSING: { label: 'No resume evidence', tone: 'missing' },
}

export default function StudentResume({ token, profile, onUpload, headingRef, onPractice }) {
  const [tab, setTab] = useState('overview')
  const [analysis, setAnalysis] = useState(null)
  const [ready, setReady] = useState(false)
  const [fetchAttempt, retryFetch] = useState(0)
  const [feedback, setFeedback] = useState(null)
  const [match, setMatch] = useState(null)
  const [jobRole, setJobRole] = useState('')
  const [review, setReview] = useState(null)
  const [jobText, setJobText] = useState('')
  const [drill, setDrill] = useState(null)
  const [busy, setBusy] = useState('')
  const [notice, setNotice] = useState(null)
  const [uploadedFile, setUploadedFile] = useState(null)
  const [selectedFile, setSelectedFile] = useState(null)

  useEffect(() => {
    const controller = new AbortController()
    api('/resume/analysis', token, { signal: controller.signal })
      .then(setAnalysis)
      .catch((err) => {
        if (!controller.signal.aborted && err.status !== 404) {
          setNotice({ error: true, text: err.message })
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setReady(true)
      })
    return () => controller.abort()
  }, [token, fetchAttempt])

  async function perform(action, task) {
    setBusy(action)
    setNotice(null)
    try {
      await task()
    } catch (err) {
      setNotice({ error: true, text: err.message })
    } finally {
      setBusy('')
    }
  }

  async function analyze(file) {
    const data = new FormData()
    data.append('file', file)
    setAnalysis(await api('/resume/analyze', token, { method: 'POST', data }))
    setFeedback(null)
    setMatch(null)
    setUploadedFile(null)
    setTab('overview')
    setNotice({
      error: false,
      text: 'Analysis saved. Review your extracted sections or choose a bullet to practice.',
    })
  }

  function upload(event) {
    event.preventDefault()
    const file = new FormData(event.currentTarget).get('file')
    if (!file || !file.size) return
    perform('upload', async () => {
      const data = new FormData()
      data.append('file', file)
      await api('/resume', token, { method: 'POST', data })
      setAnalysis(null)
      setFeedback(null)
      setMatch(null)
      setReview(null)
      setUploadedFile(file)
      onUpload()
      await analyze(file)
    })
  }

  function removeResume() {
    if (!window.confirm('Delete the current PDF and its resume analysis?')) return
    perform('delete', async () => {
      await api('/resume', token, { method: 'DELETE' })
      setAnalysis(null)
      setFeedback(null)
      setMatch(null)
      setReview(null)
      setUploadedFile(null)
      setNotice({ error: false, text: 'Resume deleted.' })
      onUpload()
    })
  }

  function start(section, item, bullet) {
    perform('drill', async () =>
      setDrill(await api('/practice/drills', token, { method: 'POST', data: { section, item, bullet } }))
    )
  }

  if (drill) {
    return (
      <div className="career-stack">
        <div>
          <Button variant="secondary" size="sm" onClick={() => setDrill(null)}>
            <Icon name="arrowLeft" />
            Back to resume
          </Button>
        </div>
        <DrillPanel token={token} initial={drill} />
      </div>
    )
  }

  const presentSections = analysis ? [
    ['Skills', analysis.skills?.some(skill => skill?.trim())],
    ['Education', analysis.education?.length],
    ['Projects', analysis.projects?.length],
    ['Experience', analysis.experience?.length],
  ].filter(([, present]) => present).map(([section]) => section) : []
  const hasPdf = Boolean(profile?.resumeUrl?.startsWith('https://'))

  return (
    <div className="career-stack">
      <PageHeader
        title="Resume analysis"
        subtitle="See how your resume reads, fix weak bullets, and check how well it matches a job."
        headingRef={headingRef}
      />

      {/* Uploaded file & analysis status first */}
      <Card as="form" className="career-stack" onSubmit={upload}>
        <div className="resume-file-status">
          <div className="flex items-center gap-3">
            <span className="resume-pdf-icon" aria-hidden="true">PDF</span>
            <div>
              <h2 className="section-heading">{hasPdf ? 'Saved resume' : 'Upload your resume'}</h2>
              <p className="section-copy">{analysis ? 'Analysis saved' : hasPdf ? 'PDF saved · analysis pending' : 'Text-based PDF, up to 10 MB'}</p>
            </div>
          </div>
          {hasPdf && <div className="flex flex-wrap gap-2">
            <a className="btn-base btn-secondary btn-sm" href={profile.resumeUrl} target="_blank" rel="noreferrer">Open PDF</a>
            <Button type="button" variant="danger" size="sm" disabled={Boolean(busy)} onClick={removeResume}>Delete resume</Button>
          </div>}
        </div>
        <details key={String(hasPdf)} open={!hasPdf || undefined} className="resume-replace">
          <summary>{hasPdf ? 'Replace resume' : 'Choose a PDF'}</summary>
          <div className="career-stack-sm">
        <div className="file-dropzone">
          <div className="field-label-row">
            <label htmlFor="resume-file" className="field-label">
              PDF resume
            </label>
            {selectedFile && (
              <span className="field-hint">
                Selected: {selectedFile.name} ({Math.max(1, Math.round(selectedFile.size / 1024))} KB)
              </span>
            )}
          </div>
          <input
            id="resume-file"
            type="file"
            name="file"
            accept=".pdf,application/pdf"
            required
            disabled={Boolean(busy)}
            onChange={(event) => setSelectedFile(event.target.files?.[0] ?? null)}
          />
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <Button type="submit" variant="primary" loading={busy === 'upload'} disabled={Boolean(busy)}>
            <Icon name="upload" />
            {busy === 'upload' ? 'Uploading and analyzing…' : 'Upload and analyze'}
          </Button>
          {uploadedFile && (
            <Button
              variant="secondary"
              size="sm"
              disabled={Boolean(busy)}
              onClick={() => perform('upload', () => analyze(uploadedFile))}
            >
              <Icon name="refresh" />
              Retry analysis of uploaded PDF
            </Button>
          )}
        </div>
          </div>
        </details>
      </Card>

      {notice && (
        <Notice
          tone={notice.error ? 'error' : 'success'}
          action={
            ready && !analysis && notice.error ? (
              <Button
                variant="secondary"
                size="sm"
                onClick={() => {
                  setReady(false)
                  setNotice(null)
                  retryFetch((n) => n + 1)
                }}
              >
                Retry saved analysis
              </Button>
            ) : null
          }
        >
          {notice.text}
        </Notice>
      )}

      {!ready && (
        <Card>
          <p role="status" className="section-copy">
            Loading saved resume analysis…
          </p>
        </Card>
      )}

      {ready && !analysis && !notice?.error && (
        <EmptyState
          icon="resume"
          title="No resume analysis saved yet"
          description="Upload a text-based PDF above to extract your skills, education, projects, and experience bullets for interview practice."
        />
      )}

      {analysis && busy !== 'upload' && (
        <div className="career-stack resume-reference">
          <div className="resume-tabs" role="tablist" aria-label="Resume analysis sections">
            {resumeTabs.map(([id, label], index) => <button key={id} type="button" role="tab" id={'resume-tab-' + id}
              aria-controls={'resume-panel-' + id} aria-selected={id === tab} tabIndex={id === tab ? 0 : -1}
              onClick={() => setTab(id)}
              onKeyDown={event => {
                const next = { ArrowLeft: (index + 3) % 4, ArrowRight: (index + 1) % 4, Home: 0, End: 3 }[event.key]
                if (next === undefined) return
                event.preventDefault()
                const nextId = resumeTabs[next][0]
                setTab(nextId)
                document.getElementById('resume-tab-' + nextId)?.focus()
              }}>{label}</button>)}
          </div>
          <div className="career-grid-2" role="tabpanel" id="resume-panel-overview" aria-labelledby="resume-tab-overview" hidden={tab !== 'overview'}>
            <Card className="career-stack-sm">
              <h2 className="section-heading">Sections found</h2>
              <p className="section-copy">Coverage checks which sections were found in your PDF.</p>
              <ul className="resume-section-checks">
                {['Skills', 'Education', 'Projects', 'Experience'].map(section => {
                  const found = presentSections.includes(section)
                  return <li key={section} data-found={found}><span aria-hidden="true">{found ? '✓' : '○'}</span> {section}
                    <span className="sr-only">{found ? ' found' : ' missing'}</span></li>
                })}
              </ul>
              <p className="section-copy">{presentSections.length} of 4 sections found · {presentSections.length * 25}% coverage.</p>
              <a href="#/profile" className="inline-link">View extracted details in Profile</a>
            </Card>
            <Card className="career-stack-sm">
              <h2 className="section-heading">Do this next</h2>
              <ol className="list-decimal pl-5 space-y-2">
                {feedback?.suggestions?.length ? feedback.suggestions.slice(0, 3).map((item, index) => <li key={index}>{item}</li>) : <>
                  <li>Generate feedback on your saved resume.</li>
                  <li>Pick a bullet to compare the original wording with a suggested replacement.</li>
                  <li>Paste a job description to check which requirements your resume supports.</li>
                </>}
              </ol>
              <div className="flex flex-wrap gap-2">
                <Button size="sm" onClick={() => setTab('feedback')}>Read feedback</Button>
                <Button size="sm" variant="secondary" onClick={() => setTab('job')}>Check job match</Button>
              </div>
            </Card>
          </div>
          <div role="tabpanel" id="resume-panel-feedback" aria-labelledby="resume-tab-feedback" hidden={tab !== 'feedback'}>
            <Card className="career-stack">
              <div>
                <h2 className="section-heading">Suggested improvements</h2>
                <p className="section-copy">
                  See what works and what to improve first.
                </p>
              </div>
              <div>
                <Button
                  variant="secondary"
                  loading={busy === 'feedback'}
                  disabled={Boolean(busy)}
                  onClick={() =>
                    perform('feedback', async () => setFeedback(await api('/resume/feedback', token)))
                  }
                >
                  <Icon name="sparkles" />
                  {busy === 'feedback' ? 'Reviewing…' : feedback ? 'Regenerate feedback' : 'Get resume feedback'}
                </Button>
              </div>

              {feedback && (
                <div className="career-stack-sm pt-3 border-t border-[#e5ede7]">
                  {[
                    ['Strengths', feedback.strengths],
                    ['Areas to improve', feedback.weaknesses],
                    ['Suggestions', feedback.suggestions],
                    ['Skill gaps', feedback.skillGaps],
                  ].map(
                    ([title, items]) =>
                      items?.length > 0 && (
                        <div className="surface-subcard career-stack-sm" key={title}>
                          <h3 className="font-semibold text-sm">{title}</h3>
                          <ul className="list-disc pl-5 space-y-1 text-sm leading-relaxed">
                            {items.slice(0, title === 'Strengths' ? 3 : 2).map((item, index) => (
                              <li key={index}>{item}</li>
                            ))}
                          </ul>
                        </div>
                      )
                  )}
                </div>
              )}
            </Card>

          </div>
          <div role="tabpanel" id="resume-panel-bullets" aria-labelledby="resume-tab-bullets" hidden={tab !== 'bullets'}>
          <Card className="career-stack resume-evidence">
            <h2 className="section-heading">Improve or practise individual bullets</h2>
            <div className="pb-3 border-b border-[#e3ece6]">
              <div>
                <p className="section-copy">
                  Pick a bullet to improve its wording or practise explaining it.
                </p>
              </div>
            </div>

            {[
              ['PROJECT', 'Projects', analysis.projects],
              ['EXPERIENCE', 'Experience', analysis.experience],
            ].map(([section, title, rows]) => (
              <section className="career-stack-sm pt-4 border-t border-[#e5ede7]" key={section}>
                <h3 className="font-semibold text-sm uppercase tracking-wide text-ink-muted">{title}</h3>
                {!rows?.length ? (
                  <p className="section-copy">No {title.toLowerCase()} extracted.</p>
                ) : (
                  <div className="career-stack">
                    {rows.map((item, index) => (
                      <article className="surface-subcard career-stack-sm" key={index}>
                        <div className="flex flex-wrap items-baseline justify-between gap-2">
                          <div>
                            <h4 className="font-semibold text-base">{item.name || item.title}</h4>
                            {(item.company || item.years) && (
                              <p className="section-copy">
                                {[item.company, item.years].filter(Boolean).join(' · ')}
                              </p>
                            )}
                          </div>
                        </div>

                        {item.technologies?.length > 0 && (
                          <ul className="chip-list" aria-label="Technologies">
                            {item.technologies.map((tech, techIndex) => (
                              <li className="chip-item" key={techIndex}>
                                {tech}
                              </li>
                            ))}
                          </ul>
                        )}

                        {item.description?.length > 0 && (
                          <div className="career-stack-sm">
                            {item.description.map((bullet, position) => (
                              <div className="bullet-row" key={position}>
                                <p className="bullet-text">{bullet}</p>
                                {bullet.trim() && (
                                  <div className="flex flex-wrap gap-2">
                                  <Button
                                    variant="secondary"
                                    size="sm"
                                    disabled={Boolean(busy)}
                                    loading={busy === 'drill'}
                                    aria-label={'Practice explaining this: ' + bullet}
                                    onClick={() => start(section, index, position)}
                                  >
                                    <Icon name="target" />
                                    Practice explaining this
                                  </Button>
                                  <Button variant="secondary" size="sm" disabled={Boolean(busy)} onClick={() =>
                                    perform('improve', async () => {
                                      const result = await api('/practice/resume-improvement', token,
                                        { method: 'POST', data: { section, item: index, bullet: position } })
                                      setReview({ ...result, section, index, position })
                                    })}>Improve wording</Button>
                                  </div>
                                )}
                                {review?.section === section && review.index === index && review.position === position && (
                                  <section className="resume-wording career-stack-sm" aria-label="Bullet improvement" aria-live="polite">
                                    <div className="career-stack-sm">
                                      <p className="field-label">Original line</p>
                                      <blockquote className="quote-box">{review.original}</blockquote>
                                    </div>
                                    <label className="field-group">
                                      <span className="field-label">Suggested replacement</span>
                                      <textarea className="ws-textarea" rows={3} value={review.suggestion.rewrite}
                                        onChange={event => setReview({ ...review, suggestion: { ...review.suggestion, rewrite: event.target.value } })} />
                                    </label>
                                    <p className="section-copy">{review.suggestion.feedback}</p>
                                    {review.suggestion.missingDetail && <p className="section-copy">{review.suggestion.missingDetail}</p>}
                                    <div><Button variant="secondary" size="sm" onClick={() => setReview(null)}>Close suggestion</Button></div>
                                  </section>
                                )}
                              </div>
                            ))}
                          </div>
                        )}
                      </article>
                    ))}
                  </div>
                )}
              </section>
            ))}

          </Card>

          </div>
          <div role="tabpanel" id="resume-panel-job" aria-labelledby="resume-tab-job" hidden={tab !== 'job'}>
            <Card
              as="form"
              className="career-stack"
              onSubmit={(event) => {
                event.preventDefault()
                if (!jobText.trim()) return
                perform('match', async () =>
                  setMatch(
                    await api('/practice/job-match', token, {
                      method: 'POST',
                      data: { description: jobText },
                    })
                  )
                )
              }}
            >
              <div>
                <h2 className="section-heading">Compare with a job description</h2>
                <p className="section-copy">
                  Paste one job description to compare requirements against evidence in your saved resume.
                </p>
              </div>

              <label className="field-group">Target role for interview practice<input className="ws-input" value={jobRole} maxLength={120} onChange={event => setJobRole(event.target.value)} /></label>
              <div className="field-group">
                <div className="field-label-row">
                  <label htmlFor="jd-input" className="field-label">
                    Job description
                  </label>
                  <span className="field-hint">{jobText.length} / 4,000</span>
                </div>
                <textarea
                  id="jd-input"
                  name="description"
                  className="ws-textarea"
                  maxLength={4000}
                  required
                  rows={5}
                  disabled={Boolean(busy)}
                  placeholder="Paste the role requirements or job description here…"
                  value={jobText}
                  onChange={(event) => setJobText(event.target.value)}
                />
              </div>

              <div>
                <Button type="submit" variant="primary" loading={busy === 'match'} disabled={Boolean(busy) || !jobText.trim()}>
                  {busy === 'match' ? 'Comparing…' : 'Compare with my resume'}
                </Button>
              </div>

              {match && (
                <div className="career-stack-sm pt-3 border-t border-[#e5ede7]" aria-label="Requirement comparison results">
                  {match.length > 0 && <div className="surface-subcard career-stack-sm">
                    <h3 className="font-semibold">Requirement coverage</h3>
                    <p>{Math.round(100 * match.filter(item => item.support === 'SUPPORTED').length / match.length)}% supported</p>
                    <p className="section-copy">{match.filter(item => item.support === 'SUPPORTED').length} supported · {match.filter(item => item.support === 'WEAK').length} partial · {match.filter(item => item.support !== 'SUPPORTED' && item.support !== 'WEAK').length} missing</p>
                  </div>}
                  {match.map((item, index) => {
                    const meta = supportMeta[item.support] ?? supportMeta.MISSING
                    return (
                      <article className="surface-subcard career-stack-sm" key={index}>
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <StatusBadge tone={meta.tone}>{meta.label}</StatusBadge>
                        </div>
                        <h3 className="font-semibold text-base">{item.requirement}</h3>
                        <div className="career-stack-sm">
                          <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">
                            Resume evidence
                          </p>
                          {item.evidence ? (
                            <blockquote className="quote-box">{item.evidence}</blockquote>
                          ) : (
                            <p className="quote-box quote-box-muted">
                              No matching evidence found in your saved resume.
                            </p>
                          )}
                        </div>
                        <div className="career-stack-sm">
                          <p className="text-xs font-semibold uppercase tracking-wide text-ink-muted">
                            Grounded suggestion
                          </p>
                          <p className="text-sm leading-relaxed">{item.suggestion}</p>
                          {onPractice && <Button type="button" variant="secondary" size="sm" onClick={() => onPractice({
                            role:jobRole.trim(), description:jobRole.trim() ? jobText : '', focus:item.requirement.slice(0,500),
                          })}>Practice this requirement</Button>}
                        </div>
                      </article>
                    )
                  })}
                </div>
              )}
            </Card>
          </div>
        </div>
      )}
    </div>
  )
}
