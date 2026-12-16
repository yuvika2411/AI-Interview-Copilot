import { useEffect, useState } from 'react'
import { api } from '../studentApi.js'
import { Button, Card, Notice, PageHeader } from '../components/ui.jsx'
import ConfirmedProfile from '../ConfirmedProfile.jsx'

async function profilePhoto(file) {
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 5 * 1024 * 1024) {
    throw new Error('Choose a JPEG, PNG, or WebP image under 5 MB.')
  }
  const bitmap = await createImageBitmap(file)
  try {
    const canvas = document.createElement('canvas')
    const ratio = Math.min(1, 320 / Math.max(bitmap.width, bitmap.height))
    canvas.width = Math.max(1, Math.round(bitmap.width * ratio))
    canvas.height = Math.max(1, Math.round(bitmap.height * ratio))
    canvas.getContext('2d').drawImage(bitmap, 0, 0, canvas.width, canvas.height)
    return canvas.toDataURL('image/jpeg', .84)
  } finally {
    bitmap.close()
  }
}

export function ProfilePage({ profile, token, onSaved, headingRef }) {
  const [photo, setPhoto] = useState(undefined)
  const [resumeProfile, setResumeProfile] = useState(null)
  const [editing, setEditing] = useState(false)
  useEffect(() => {
    if (!profile?.resumeUrl) return
    const controller = new AbortController()
    api('/resume/profile', token, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setResumeProfile(result) })
      .catch(error => {
        if (!controller.signal.aborted && error.status !== 404) setNotice({ text: error.message, tone: 'error' })
      })
    return () => controller.abort()
  }, [token, profile?.resumeUrl])
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState(null)
  const avatar = photo ?? profile?.photo
  const extracted = resumeProfile?.confirmed ?? resumeProfile?.original
  async function save(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const { name, headline, location, summary, skills } = Object.fromEntries(form)
    setBusy(true)
    setNotice(null)
    try {
      onSaved(await api('/profile', token, { method: 'PUT', data: {
        name, headline, location, summary, skills: skills.split(',').map(value => value.trim()).filter(Boolean), photo,
      } }))
      setPhoto(undefined)
      setNotice({ text: 'Profile saved.', tone: 'success' })
    } catch (err) {
      setNotice({ text: err.message, tone: 'error' })
    } finally {
      setBusy(false)
    }
  }
  return <div className="career-stack">
    <PageHeader title="Profile" headingRef={headingRef} />
    {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
    {profile && <>
      <Card className="profile-overview">
        <div className="profile-identity-copy">
          {avatar ? <img className="prototype-avatar profile-overview-avatar" src={avatar} alt="Profile photo" /> :
            <span className="prototype-avatar profile-overview-avatar" aria-hidden="true">{profile.name?.slice(0, 1)?.toUpperCase()}</span>}
        </div>
        <div className="profile-identity-copy">
          <h2 className="section-heading">{profile.name}</h2>
          <p className="section-copy">{profile.email}</p>
          {profile.headline && <p>{profile.headline}</p>}
          {profile.location && <p className="section-copy">{profile.location}</p>}
        </div>
        <Button type="button" variant="secondary" disabled={busy} aria-expanded={editing} aria-controls="profile-edit"
          onClick={() => { setEditing(value => !value); setPhoto(undefined) }}>
          {editing ? 'Done editing' : 'Edit details'}
        </Button>
      </Card>
      <Card className="profile-resume-strip">
        <div>
          <h2 className="section-heading">{profile.resumeUrl ? 'Resume uploaded' : 'Upload your resume'}</h2>
          <p className="section-copy">{profile.resumeUrl ? extracted ? 'Extracted details are shown below.' : 'PDF saved.' : 'Add a PDF to fill in your resume details.'}</p>
        </div>
        <div className="flex flex-wrap gap-2">
          {profile.resumeUrl?.startsWith('https://') && <a className="btn-base btn-secondary" rel="noreferrer" target="_blank" href={profile.resumeUrl}>View PDF</a>}
          <a className={profile.resumeUrl ? 'btn-base btn-secondary' : 'btn-base btn-primary'} href="#/resume">
            {profile.resumeUrl ? 'Manage resume' : 'Upload resume'}
          </a>
        </div>
      </Card>
      {editing && <div id="profile-edit" className="career-stack">
        <Card as="form" className="career-stack" onSubmit={save}>
          <h2 className="section-heading">Personal details</h2>
          <div className="flex flex-wrap items-center gap-2">
            <label className="profile-photo-picker btn-base btn-secondary btn-sm">Change photo<input className="sr-only" type="file"
              accept="image/jpeg,image/png,image/webp" disabled={busy} onChange={async event => {
                const file = event.target.files[0]
                if (!file) return
                setBusy(true)
                try { setPhoto(await profilePhoto(file)) }
                catch (err) { setNotice({ text: err.message, tone: 'error' }) }
                finally { setBusy(false) }
              }} /></label>
            {avatar && <Button type="button" size="sm" variant="ghost" disabled={busy} onClick={() => setPhoto('')}>Remove photo</Button>}
          </div>
          <div className="career-grid-2">
            <label className="field-group">Full name<input className="ws-input" name="name" defaultValue={profile.name} maxLength={100} required /></label>
            <label className="field-group">Headline<input className="ws-input" name="headline" defaultValue={profile.headline} maxLength={120} /></label>
            <label className="field-group">Location<input className="ws-input" name="location" defaultValue={profile.location} maxLength={100} /></label>
            <label className="field-group">Personal skills<input className="ws-input" name="skills" defaultValue={profile.skills?.join(', ')}
              placeholder="Separate skills with commas" maxLength={1830} /></label>
          </div>
          <label className="field-group">Summary<textarea className="ws-textarea" name="summary" defaultValue={profile.summary} maxLength={2000} rows={4} /></label>
          <div><Button type="submit" disabled={busy}>{busy ? 'Saving…' : 'Save personal details'}</Button></div>
        </Card>
        {resumeProfile && <ConfirmedProfile key={resumeProfile.sourceFingerprint} token={token}
          resumeProfile={resumeProfile} onSaved={setResumeProfile} />}
      </div>}
      {!editing && (profile.summary || profile.skills?.length > 0) && <Card className="career-stack-sm">
        {profile.summary && <><h2 className="section-heading">Summary</h2><p>{profile.summary}</p></>}
        {profile.skills?.length > 0 && <><h2 className="section-heading">Personal skills</h2>
          <ul className="chip-list">{profile.skills.map((skill, index) => <li className="chip-item" key={index}>{skill}</li>)}</ul></>}
      </Card>}
      {!editing && extracted && <ExtractedDetails details={extracted} targetRole={resumeProfile.targetRole} />}
    </>}
  </div>
}

function ExtractedDetails({ details, targetRole }) {
  const lists = [
    ['Skills', details.skills],
    ['Certifications', details.certifications],
    ['Achievements', details.achievements],
    ['Professional links', details.professionalLinks],
  ]
  const groups = [['Education', details.education], ['Projects', details.projects], ['Experience', details.experience]]
  return <Card className="career-stack">
    <h2 className="section-heading">Extracted details</h2>
    {targetRole && <p className="section-copy">Target role · {targetRole}</p>}
    {lists.filter(([, items]) => items?.some(Boolean)).map(([title, items]) => <section className="career-stack-sm" key={title}>
      <h3 className="font-semibold">{title}</h3>
      <ul className={title === 'Skills' ? 'chip-list' : 'list-disc pl-5'}>
        {items.filter(Boolean).map((item, index) => <li key={index} className={title === 'Skills' ? 'chip-item' : 'break-words'}>{item}</li>)}
      </ul>
    </section>)}
    {groups.filter(([, items]) => items?.length).map(([title, items]) => <section className="career-stack-sm" key={title}>
      <h3 className="font-semibold">{title}</h3>
      {items.map((item, index) => <article className="surface-subcard career-stack-sm" key={index}>
        <h4 className="font-semibold">{item.degree || item.name || item.title || item.institution || item.company}</h4>
        <p className="section-copy">{[item.degree ? item.institution : null, item.title ? item.company : null, item.years].filter(Boolean).join(' · ')}</p>
        {item.details && <p>{item.details}</p>}
        {item.technologies?.length > 0 && <p className="section-copy">{item.technologies.join(' · ')}</p>}
        {item.description?.some(Boolean) && <ul className="list-disc pl-5">{item.description.filter(Boolean).map((bullet, position) =>
          <li key={position}>{bullet}</li>)}</ul>}
      </article>)}
    </section>)}
  </Card>
}

export function SettingsPage({ profile, token, onSignOut, headingRef }) {
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState(null)
  async function changePassword(event) {
    event.preventDefault()
    const form = event.currentTarget
    const data = Object.fromEntries(new FormData(form))
    setBusy(true)
    setNotice(null)
    try {
      await api('/profile/password', token, { method: 'PUT', data })
      form.reset()
      setNotice({ tone: 'success', text: 'Password changed.' })
    } catch (err) {
      setNotice({ tone: 'error', text: err.status === 403 ? 'Current password is incorrect.' : err.message })
    } finally { setBusy(false) }
  }
  return <div className="career-stack">
    <PageHeader title="Settings" subtitle="Manage your account." headingRef={headingRef} />
    <Card className="career-stack max-w-xl">
      <p>{profile?.email}</p>
      {profile?.passwordLogin && <form className="career-stack" onSubmit={changePassword}>
        <label className="field-group">Current password<input className="ws-input" name="current" type="password" autoComplete="current-password" required maxLength={72} /></label>
        <label className="field-group">New password<input className="ws-input" name="replacement" type="password" autoComplete="new-password" required minLength={6} maxLength={72} /></label>
        <Button type="submit" disabled={busy}>Save password</Button>
      </form>}
      {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
      <div className="flex flex-wrap gap-3">
        <Button type="button" variant="secondary" onClick={onSignOut}>Sign out</Button>
        <Button type="button" variant="danger" disabled={busy} onClick={async () => {
          if (!window.confirm('Permanently delete this account and its saved interview practice?')) return
          setBusy(true)
          try {
            await api('/profile', token, { method: 'DELETE' })
            onSignOut()
          } catch (err) {
            setNotice({ tone: 'error', text: err.message })
            setBusy(false)
          }
        }}>Delete account</Button>
      </div>
    </Card>
  </div>
}
