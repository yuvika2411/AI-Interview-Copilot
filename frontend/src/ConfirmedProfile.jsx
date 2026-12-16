import { useState } from 'react'
import { api } from './studentApi.js'
import { Button, Card } from './components/ui.jsx'

const sections = {
  education: {label:'Education', fields:{institution:'Institution', degree:'Degree', years:'Dates', details:'Grades and details'}},
  projects: {label:'Projects', fields:{name:'Project title', years:'Dates', technologies:'Technologies', description:'Bullets'}},
  experience: {label:'Experience', fields:{company:'Company', title:'Role', years:'Duration', description:'Bullets'}},
}
const listFields = ['technologies','description']

export default function ConfirmedProfile({ token, resumeProfile, onSaved }) {
  const [draft, setDraft] = useState(resumeProfile.confirmed ?? resumeProfile.original)
  const [role, setRole] = useState(resumeProfile.targetRole ?? '')
  const [notice, setNotice] = useState('')
  const [saving, setSaving] = useState(false)

  function updateItem(section, index, field, value) {
    setDraft(previous => ({ ...previous, [section]: previous[section].map((item, position) =>
      position === index ? {...item, [field]:value} : item) }))
  }

  async function confirm(event) {
    event.preventDefault()
    setSaving(true)
    setNotice('')
    try {
      const profile = await api('/resume/profile', token, {method:'PUT', data:{
        sourceFingerprint:resumeProfile.sourceFingerprint, profile:draft, targetRole:role.trim(),
      }})
      onSaved(profile)
      setNotice('Profile saved.')
    } catch (error) {
      setNotice(error.message)
    } finally {
      setSaving(false)
    }
  }

  return (
    <Card className="career-stack" aria-labelledby="confirmed-profile-title">
      <h2 className="section-heading" id="confirmed-profile-title">Resume details</h2>
      <p className="section-copy">Edit the details used for interview practice.</p>
      {notice && <p role={notice === 'Profile saved.' ? 'status' : 'alert'}>{notice}</p>}
      {!draft && !notice && <p role="status">Loading resume profileâ€¦</p>}
      {draft && (
        <form onSubmit={confirm}>
          <fieldset className="career-stack" disabled={saving}>
            <div className="career-grid-2">
              <label className="field-group">Name<input className="ws-input" value={draft.name} maxLength={100}
                onChange={event => setDraft({...draft,name:event.target.value})} /></label>
              <label className="field-group">Target role (optional)<input className="ws-input" value={role} maxLength={120}
                onChange={event => setRole(event.target.value)} /></label>
            </div>
            <details>
              <summary className="inline-link">Edit skills, education, projects and experience</summary>
              <div className="career-stack mt-4">
                {['skills','certifications','achievements','professionalLinks'].map(field => (
                  <label className="field-group capitalize" key={field}>{field === 'professionalLinks' ? 'Professional links' : field} (one per line)
                    <textarea className="ws-textarea" rows={3} value={(draft[field] ?? []).join('\n')}
                      onChange={event => setDraft({...draft,[field]:event.target.value.split('\n')})} />
                  </label>
                ))}
                {Object.entries(sections).map(([section, spec]) => (
                  <section className="career-stack-sm" key={section}>
                    <h3 className="font-semibold">{spec.label}</h3>
                    {!draft[section]?.length && <p className="section-copy">No items extracted.</p>}
                    {draft[section]?.map((item, index) => (
                      <fieldset className="surface-subcard career-grid-2" key={index}>
                        <legend>{spec.label} {index + 1}</legend>
                        {Object.entries(spec.fields).map(([field, label]) => (
                          <label className="field-group" key={field}>{label}
                            {listFields.includes(field)
                              ? <textarea className="ws-textarea" rows={3} value={(item[field] ?? []).join('\n')}
                                onChange={event => updateItem(section,index,field,event.target.value.split('\n'))} />
                              : <input className="ws-input" value={item[field]}
                                onChange={event => updateItem(section,index,field,event.target.value)} />}
                          </label>
                        ))}
                      </fieldset>
                    ))}
                  </section>
                ))}
              </div>
            </details>
            <div><Button type="submit" variant="primary" loading={saving}>{'Save resume details'}</Button></div>
          </fieldset>
        </form>
      )}
    </Card>
  )
}
