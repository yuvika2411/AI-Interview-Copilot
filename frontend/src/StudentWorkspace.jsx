import { ProfilePage, SettingsPage } from './pages/WorkspaceAccount.jsx'
import { BrandLogo } from './assets/illustrations/BrandLogo.jsx'
import { ClimbArt } from './assets/illustrations/ClimbArt.jsx'
import { useEffect, useState } from 'react'
import InterviewSetup from './InterviewSetup.jsx'
import StudentHistory from './StudentHistory.jsx'
import StudentResume from './StudentResume.jsx'
import { api, apiBase } from './studentApi.js'
import {
  Button,
  Card,
  Icon,
  Notice,
  PageHeader,
  StatusBadge,
  formatDateTime,
  formatRole,
  formatScore,
} from './components/ui.jsx'
import './student.css'

const pages = [
  ['dashboard', 'Dashboard', 'dashboard'],
  ['resume', 'Resume analysis', 'resume'],
  ['mock-interview', 'Mock Interview', 'interview'],
  ['history', 'Interview analysis', 'history'],
  ['profile', 'Profile', 'user'],
  ['settings', 'Settings', 'settings'],
]

const currentPage = () => pages.find(([slug]) => location.hash === '#/' + slug)?.[0] ?? 'dashboard'

function focusHeading(element) {
  element?.focus()
}

function initialsFrom(name, email) {
  const source = (name || email || 'S').trim()
  const parts = source.split(/\s+/).filter(Boolean)
  if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase()
  return source.slice(0, 2).toUpperCase()
}

function Dashboard({ token, session, profile, profileError, onRetryProfile, onProfileUpdated, onOpenHistory, onResumeInterview, headingRef }) {
  const [summary, setSummary] = useState({
    loading: true,
    analysis: null,
    drills: [],
    replays: [],
    interviews: [],
    hasMoreInterviews: false,
  })
  const [nameSaving, setNameSaving] = useState(false)
  const [nameNotice, setNameNotice] = useState(null)

  useEffect(() => {
    const controller = new AbortController()
    const options = { signal: controller.signal }
    Promise.allSettled([
      api('/resume/profile', token, options),
      api('/practice/drills', token, options),
      api('/practice/replays', token, options),
      api('/interview/history?page=0&size=12', token, options),
    ]).then(([analysisRes, drillsRes, replaysRes, interviewsRes]) => {
      if (controller.signal.aborted) return
      setSummary({
        loading: false,
        analysis: analysisRes.status === 'fulfilled' ? analysisRes.value.original : null,
        confirmed: analysisRes.status === 'fulfilled' && Boolean(analysisRes.value.confirmed),
        drills: drillsRes.status === 'fulfilled' && Array.isArray(drillsRes.value) ? drillsRes.value : [],
        replays: replaysRes.status === 'fulfilled' && Array.isArray(replaysRes.value) ? replaysRes.value : [],
        interviews:
          interviewsRes.status === 'fulfilled' && Array.isArray(interviewsRes.value?.interviews)
            ? interviewsRes.value.interviews
            : [],
        hasMoreInterviews:
          interviewsRes.status === 'fulfilled' ? Boolean(interviewsRes.value?.hasNext) : false,
      })
    })
    return () => controller.abort()
  }, [token])

  async function saveName(event) {
    event.preventDefault()
    const name = new FormData(event.currentTarget).get('name').trim()
    if (!name) return
    setNameSaving(true)
    setNameNotice(null)
    try {
      const updated = await api('/profile', token, { method: 'PUT', data: { name } })
      onProfileUpdated(updated)
      setNameNotice({ tone: 'success', text: 'Display name updated.' })
    } catch (err) {
      setNameNotice({ tone: 'error', text: err.message })
    } finally {
      setNameSaving(false)
    }
  }

  const hasResume = Boolean(summary.analysis || profile?.resumeUrl)
  const latestReplay = summary.replays[0] ?? null
  const latestDrill = summary.drills[0] ?? null
  const latestInterview = summary.interviews[0] ?? null
  const completed = summary.interviews.filter(item => item.status === 'COMPLETED')
  const scored = completed.filter(item => Number.isFinite(item.overallScore))
  const average = scored.length ? scored.reduce((sum, item) => sum + item.overallScore, 0) / scored.length : null
  const isReturning = hasResume || summary.drills.length > 0 || summary.replays.length > 0 || summary.interviews.length > 0

  const heroCta = !hasResume
    ? { href: '#/resume', label: 'Upload your resume', icon: 'upload' }
    : !summary.confirmed
      ? { href: '#/resume', label: 'Review your profile', icon: 'target' }
      : { href: '#/mock-interview', label: 'Start a mock interview', icon: 'interview' }

  return (
    <div className="career-stack">
      <PageHeader
        title="Dashboard"
        subtitle="Your career preparation overview across resume analysis, bullet drills, and timed mock interviews."
        headingRef={headingRef}
      />

      <section className="workspace-hero" aria-label="Workspace overview">
        <div className="min-w-0 flex-1">
          <p className="workspace-hero-eyebrow">
            <Icon name="sparkles" className="w-3.5 h-3.5" />
            {isReturning ? 'Active workspace' : 'Get started'}
          </p>
          <h2 className="workspace-hero-title">
            {profile?.name ? `Welcome${isReturning ? ' back' : ''}, ${profile.name}` : 'Your preparation workspace'}
          </h2>
          <p className="workspace-hero-copy">
            {!hasResume
              ? 'Upload a text-based PDF resume first so the workspace can extract your projects and experience for targeted practice.'
              : isReturning
                ? 'Continue defending your resume bullets, start a timed mock interview, or reopen saved feedback from History.'
                : 'Your resume is saved. Pick a project or experience bullet to practice explaining your work.'}
          </p>
        </div>
        {summary.interviews.some(item => item.status === 'IN_PROGRESS') ? <button className="workspace-hero-cta" type="button"
          onClick={() => onResumeInterview(summary.interviews.find(item => item.status === 'IN_PROGRESS').interviewId)}>
          Resume interview
        </button> : <a className="workspace-hero-cta" href={heroCta.href}>
          <Icon name={heroCta.icon} />
          {heroCta.label}
        </a>}
        <ClimbArt />
      </section>

      {profileError && (
        <Notice
          tone="error"
          title="Could not load profile"
          action={
            <Button variant="secondary" size="sm" onClick={onRetryProfile}>
              Retry profile
            </Button>
          }
        >
          {profileError}
        </Notice>
      )}

      {!profile && !profileError && (
        <p role="status" className="section-copy">
          Loading your workspace profile…
        </p>
      )}

      {summary.loading ? (
        <p role="status" className="section-copy">
          Checking your saved resume and practice progress…
        </p>
      ) : (
        <>
          <div className="career-grid-4 prototype-stat-strip" aria-label="Recent workspace statistics">
            <div className="stat-tile"><span className="stat-value">{completed.length}</span><span className="stat-label">Interviews completed</span></div>
            <div className="stat-tile"><span className="stat-value">{formatScore(average)}</span><span className="stat-label">Average score</span></div>
            <div className="stat-tile"><span className="stat-value">{summary.interviews.reduce((sum, item) => sum + item.answeredQuestions, 0)}</span><span className="stat-label">Answers accepted</span></div>
            <div className="stat-tile"><span className="stat-value">{summary.drills.length}</span><span className="stat-label">Saved resume drills</span></div>
          </div>
          {summary.hasMoreInterviews && <p className="section-copy">Interview statistics cover your 12 most recent sessions.</p>}
          {scored.length > 0 && <Card className="career-stack" aria-label="Performance trend">
            <h2 className="section-heading">Performance trend</h2>
            <p className="section-copy">Overall scores from your recent completed interviews, oldest first.</p>
            <ol className="prototype-score-trend">
              {scored.slice().reverse().map(item => <li key={item.interviewId}>
                <span>{formatRole(item.role)}</span><meter aria-label={formatRole(item.role) + ' score'} min={0} max={10} value={item.overallScore} />
                <span>{formatScore(item.overallScore)}</span>
              </li>)}
            </ol>
          </Card>}
        </>
      )}

      {!summary.loading && !isReturning && (
        <Card className="career-stack">
          <div>
            <h2 className="section-heading">How your preparation workflow runs</h2>
            <p className="section-copy">Follow three focused steps from resume upload to timed mock interviews.</p>
          </div>
          <div className="career-grid-3">
            <div className="surface-subcard career-stack-sm">
              <StatusBadge tone="info">Step 1</StatusBadge>
              <h3 className="font-semibold">Upload &amp; review your resume</h3>
              <p className="section-copy">
                Extract skills, education, projects, and experience from a text-based PDF and optionally compare against a job description.
              </p>
            </div>
            <div className="surface-subcard career-stack-sm">
              <StatusBadge tone="info">Step 2</StatusBadge>
              <h3 className="font-semibold">Defend specific bullets</h3>
              <p className="section-copy">
                Practice explaining your own contributions, answer a tailored follow-up, and retry the original question to compare improvements.
              </p>
            </div>
            <div className="surface-subcard career-stack-sm">
              <StatusBadge tone="info">Step 3</StatusBadge>
              <h3 className="font-semibold">Take timed mock interviews</h3>
              <p className="section-copy">
                Run 1–20 timed questions in General or Java Backend Developer mode and review rubric breakdowns afterward.
              </p>
            </div>
          </div>
        </Card>
      )}

      {!summary.loading && isReturning && (
        <Card className="career-stack">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="section-heading">Continue where you left off</h2>
              <p className="section-copy">Reopen recent saved feedback or jump straight into your next session.</p>
            </div>
            <a className="inline-link" href="#/history">
              View all in History
              <Icon name="arrowRight" />
            </a>
          </div>
          <div className="history-list">
            {latestReplay && (
              <div className="history-row">
                <div className="history-row-main">
                  <p className="history-row-title">Answer improvement: {latestReplay.question}</p>
                  <div className="history-row-meta">
                    <StatusBadge tone="supported">
                      {formatScore(latestReplay.before?.score)} → {formatScore(latestReplay.after?.score)}
                    </StatusBadge>
                    {latestReplay.createdAt && <span>{formatDateTime(latestReplay.createdAt)}</span>}
                  </div>
                </div>
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() => onOpenHistory({ type: 'replay', value: latestReplay })}
                >
                  Reopen comparison
                  <Icon name="arrowRight" />
                </Button>
              </div>
            )}

            {latestDrill && (
              <div className="history-row">
                <div className="history-row-main">
                  <p className="history-row-title">Bullet drill: {latestDrill.bullet}</p>
                  <div className="history-row-meta">
                    <StatusBadge tone={(latestDrill.answers?.length ?? 0) >= 2 ? 'supported' : 'info'}>
                      {latestDrill.answers?.length ?? 0}/2 answers
                    </StatusBadge>
                    {latestDrill.createdAt && <span>{formatDateTime(latestDrill.createdAt)}</span>}
                  </div>
                </div>
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() => onOpenHistory({ type: 'drill', value: latestDrill })}
                >
                  Open drill
                  <Icon name="arrowRight" />
                </Button>
              </div>
            )}

            {latestInterview && (
              <div className="history-row">
                <div className="history-row-main">
                  <p className="history-row-title">{formatRole(latestInterview.role)} mock interview</p>
                  <div className="history-row-meta">
                    <StatusBadge tone={latestInterview.status === 'COMPLETED' ? 'supported' : 'info'}>
                      {latestInterview.status.replaceAll('_', ' ').toLowerCase()}
                    </StatusBadge>
                    <span className="tabular-nums">
                      {latestInterview.answeredQuestions}/{latestInterview.totalQuestions} answers
                    </span>
                    {latestInterview.status === 'COMPLETED' && (
                      <span className="tabular-nums">Score: {formatScore(latestInterview.overallScore)}</span>
                    )}
                  </div>
                </div>
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() => latestInterview.status === 'IN_PROGRESS' ? onResumeInterview(latestInterview.interviewId) : onOpenHistory({ type: 'interview', value: latestInterview.interviewId })}
                >
                  {latestInterview.status === 'IN_PROGRESS' ? 'Resume interview' : 'View results'}
                  <Icon name="arrowRight" />
                </Button>
              </div>
            )}

            {!latestReplay && !latestDrill && !latestInterview && (
              <div className="history-row">
                <div className="history-row-main">
                  <p className="history-row-title">Your resume analysis is ready</p>
                  <p className="section-copy">Choose a project or experience bullet to start your first drill.</p>
                </div>
                <a className="btn-base btn-secondary btn-sm" href="#/resume">
                  Open Resume
                  <Icon name="arrowRight" />
                </a>
              </div>
            )}
          </div>
        </Card>
      )}

      <div className="career-grid-2">
        <Card className="career-stack">
          <div>
            <h2 className="section-heading">Quick actions</h2>
            <p className="section-copy">Move directly between your resume workspace, timed interviews, and saved results.</p>
          </div>
          <div className="flex flex-wrap gap-3">
            <a className="btn-base btn-secondary" href="#/resume">
              <Icon name="resume" />
              {summary.analysis ? 'Review resume & bullets' : 'Upload resume'}
            </a>
            <a className="btn-base btn-secondary" href="#/mock-interview">
              <Icon name="interview" />
              Timed mock interview
            </a>
            <a className="btn-base btn-ghost" href="#/history">
              <Icon name="history" />
              Open History
            </a>
          </div>
        </Card>

        {profile && (
          <Card as="form" className="career-stack" onSubmit={saveName}>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="section-heading">Account profile</h2>
                <p className="section-copy">{profile.email || session.email}</p>
              </div>
              <StatusBadge tone="neutral">Student</StatusBadge>
            </div>
            <div className="field-group">
              <label htmlFor="profile-name" className="field-label">
                Display name
              </label>
              <input
                id="profile-name"
                name="name"
                defaultValue={profile.name}
                required
                maxLength={100}
                className="ws-input"
              />
            </div>
            {nameNotice && <Notice tone={nameNotice.tone}>{nameNotice.text}</Notice>}
            <div>
              <Button type="submit" variant="secondary" loading={nameSaving}>
                {nameSaving ? 'Saving…' : 'Update name'}
              </Button>
            </div>
          </Card>
        )}
      </div>
    </div>
  )
}

export default function StudentWorkspace({ session, onSignOut }) {
  const [page, setPage] = useState(currentPage)
  const [menuOpen, setMenuOpen] = useState(false)
  const [collapsed, setCollapsed] = useState(false)
  const [profile, setProfile] = useState(null)
  const [failure, setFailure] = useState('')
  const [profileAttempt, retryProfile] = useState(0)
  const [interviewSetup, setInterviewSetup] = useState(null)
  function openSetup(options) {
    setInterviewSetup(options)
    location.hash = '#/mock-interview'
  }
  const [pendingHistoryItem, setPendingHistoryItem] = useState(null)

  useEffect(() => {
    function onChange() {
      setPage(currentPage())
      setMenuOpen(false)
    }
    window.addEventListener('hashchange', onChange)
    return () => window.removeEventListener('hashchange', onChange)
  }, [])

  useEffect(() => {
    const label = pages.find(([slug]) => slug === page)?.[1] ?? 'Workspace'
    document.title = `${label} | AI Interview Copilot`
  }, [page])

  useEffect(() => {
    const controller = new AbortController()
    api('/profile', session.token, { signal: controller.signal })
      .then(setProfile)
      .catch((err) => {
        if (!controller.signal.aborted) setFailure(err.message)
      })
    return () => controller.abort()
  }, [session.token, profileAttempt])

  function openHistoryItem(item) {
    setPendingHistoryItem(item)
    location.hash = '#/history'
  }

  return (
    <div className="career-layout prototype-workspace" data-collapsed={collapsed}>
      <a
        className="career-skip"
        href="#workspace-content"
        onClick={(event) => {
          event.preventDefault()
          document.getElementById('workspace-content')?.focus()
        }}
      >
        Skip to workspace
      </a>

      <aside className="career-nav">
        <div className="career-nav-header">
          <a className="career-brand" href="#/dashboard">
            <span className="career-brand-mark" aria-hidden="true">
              <BrandLogo />
            </span>
            <span className="prototype-nav-name">Interview Copilot</span>
          </a>
          <Button
            variant="ghost"
            size="sm"
            className="career-sign-out-mobile"
            onClick={onSignOut}
          >
            <Icon name="logout" />
            Sign out
          </Button>
        </div>

        <Button variant="secondary" size="sm" className="workspace-menu-toggle" aria-expanded={menuOpen}
          aria-controls="workspace-navigation" onClick={() => setMenuOpen(open => !open)}>Workspace menu</Button>
        <nav id="workspace-navigation" className="career-nav-links" data-open={menuOpen} aria-label="Workspace">
          {pages.map(([slug, title, icon]) => (
            <a
              key={slug}
              className="career-nav-link"
              href={'#/' + slug} aria-label={title} title={title}
              aria-current={page === slug ? 'page' : undefined}
            >
              <Icon name={icon} />
              <span className="prototype-nav-name">{title}</span>
            </a>
          ))}
        </nav>

        <div className="career-nav-footer">
          <Button type="button" variant="ghost" className="prototype-collapse" aria-pressed={collapsed}
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'} onClick={() => setCollapsed(value => !value)}>
            <span aria-hidden="true">⇥</span><span className="prototype-nav-name">Collapse</span>
          </Button>
          <div className="career-user-chip">
            <span className="career-user-avatar" aria-hidden="true">
              {profile?.photo ? <img src={profile.photo} alt="" /> : initialsFrom(profile?.name, session.email)}
            </span>
            <div className="career-user-meta">
              <p className="career-user-name">{profile?.name || 'Student'}</p>
              <p className="career-user-email">{profile?.email || session.email}</p>
            </div>
          </div>
          <Button variant="ghost" size="sm" className="career-sign-out-btn" onClick={onSignOut}>
            <Icon name="logout" />
            Sign out
          </Button>
        </div>
      </aside>

      <main className="career-main" id="workspace-content" tabIndex={-1}>
        <div className="prototype-workspace-top"><span>Workspace / <strong>{pages.find(([slug]) => slug === page)?.[1]}</strong></span>
          <details className="prototype-account-menu" onKeyDown={event => {
            if (event.key === 'Escape') { event.currentTarget.open = false; event.currentTarget.querySelector('summary').focus() }
          }}>
            <summary>{profile?.name || session.email}</summary>
            <div onClick={event => { event.currentTarget.parentElement.open = false }}>
              <a href="#/profile">My profile</a><a href="#/settings">Settings</a>
              <button type="button" onClick={onSignOut}>Sign out</button>
            </div>
          </details>
        </div>
        {page === 'profile' && <ProfilePage token={session.token} profile={profile} onSaved={setProfile} headingRef={focusHeading} />}
        {page === 'settings' && <SettingsPage token={session.token} profile={profile} onSignOut={onSignOut} headingRef={focusHeading} />}
        {page === 'dashboard' && (
          <Dashboard
            key={page}
            token={session.token}
            session={session}
            profile={profile}
            profileError={failure}
            onRetryProfile={() => {
              setFailure('')
              retryProfile((n) => n + 1)
            }}
            onProfileUpdated={setProfile}
            onOpenHistory={openHistoryItem}
            onResumeInterview={id => openSetup({resumeId:id})}
            headingRef={focusHeading}
          />
        )}
        {page === 'resume' && (
          <StudentResume
            key={page}
            token={session.token}
            profile={profile}
            onUpload={() => retryProfile((n) => n + 1)}
            onPractice={openSetup}
            headingRef={focusHeading}
          />
        )}
        {page === 'mock-interview' && (
          <div className="interview-room">
            <InterviewSetup
              prefill={interviewSetup}
              apiBase={apiBase}
              session={session}
              onOpenResults={id => {
                setInterviewSetup(null)
                openHistoryItem({ type: 'interview', value: id })
              }}
              headingRef={focusHeading}
            />
          </div>
        )}
        {page === 'history' && (
          <StudentHistory
            key={page}
            token={session.token}
            onSignOut={onSignOut}
            headingRef={focusHeading}
            initialOpen={pendingHistoryItem}
            onResumeInterview={id => openSetup({ resumeId: id })}
            onConsumeInitialOpen={() => setPendingHistoryItem(null)}
          />
        )}
      </main>
    </div>
  )
}
