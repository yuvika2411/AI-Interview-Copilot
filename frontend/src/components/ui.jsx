import { forwardRef } from 'react'

export const rubricDimensions = [
  ['correctness', 'Correctness'],
  ['relevance', 'Relevance'],
  ['clarity', 'Clarity'],
  ['completeness', 'Completeness'],
]

export function formatScore(value) {
  if (typeof value !== 'number' || !Number.isFinite(value)) return 'Unavailable'
  const rounded = Number.isInteger(value) ? value : Number(value.toFixed(2))
  return `${rounded}/10`
}

export function formatDateTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return new Intl.DateTimeFormat(undefined, {
    month: 'short',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(date)
}

export function formatRole(role) {
  if (!role) return 'General practice'
  return role === 'JAVA_BACKEND_DEVELOPER' ? 'Java Backend Developer' : role
}

export function Icon({ name, className = 'w-4 h-4' }) {
  const paths = {
    dashboard: 'M3 10h7V3H3v7Zm11 0h7V3h-7v7ZM3 21h7v-7H3v7Zm11 0h7v-7h-7v7Z',
    resume: 'M6 3h8l4 4v14H6zM14 3v5h4M9 12h6m-6 4h6',
    interview: 'M4 5h16v11H9l-5 4V5Zm4 4h8m-8 3h5',
    history: 'M12 7v5l3 2M4 12a8 8 0 1 0 2-5M4 5v4h4',
    upload: 'M12 16V4m0 0-4 4m4-4 4 4M4 16v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2',
    check: 'm5 13 4 4L19 7',
    alert: 'M12 9v4m0 4h.01M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0Z',
    clock: 'M12 6v6l4 2m6-2a10 10 0 1 1-20 0 10 10 0 0 1 20 0Z',
    arrowRight: 'M5 12h14m-6-6 6 6-6 6',
    arrowLeft: 'M19 12H5m6-6-6 6 6 6',
    logout: 'M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4m7 14 5-5-5-5m5 5H9',
    target: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20Zm0-6a4 4 0 1 0 0-8 4 4 0 0 0 0 8Zm0-4h.01',
    sparkles: 'M12 3l1.8 4.8L18.5 9.5l-4.7 1.7L12 16l-1.8-4.8L5.5 9.5l4.7-1.7L12 3Zm6 12 .9 2.1L21 18l-2.1.9L18 21l-.9-2.1L15 18l2.1-.9L18 15Z',
    external: 'M14 3h7v7m-11 4L21 3m-4 11v5a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h5',
    refresh: 'M3 12a9 9 0 0 1 15.36-6.36L21 8M21 3v5h-5M21 12a9 9 0 0 1-15.36 6.36L3 16m0 5v-5h5',
    settings: 'M4 7h16M4 17h16M9 4v6m6 4v6',
    user: 'M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2m8-10a4 4 0 1 0 0-8 4 4 0 0 0 0 8Z',
  }
  return (
    <svg
      className={className}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.75"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d={paths[name] || paths.dashboard} />
    </svg>
  )
}

export const Button = forwardRef(function Button(
  { variant = 'primary', size = 'md', loading = false, className = '', children, type = 'button', disabled, ...props },
  ref
) {
  const variantClass = {
    primary: 'btn-primary',
    secondary: 'btn-secondary',
    ghost: 'btn-ghost',
    danger: 'btn-danger',
  }[variant] || 'btn-primary'

  const sizeClass = size === 'sm' ? 'btn-sm' : ''

  return (
    <button
      ref={ref}
      type={type}
      disabled={disabled || loading}
      className={`btn-base ${variantClass} ${sizeClass} ${className}`.trim()}
      {...props}
    >
      {children}
    </button>
  )
})

export function StatusBadge({ tone = 'neutral', children, className = '' }) {
  const toneClass = {
    supported: 'badge-supported',
    weak: 'badge-weak',
    missing: 'badge-missing',
    active: 'badge-active',
    info: 'badge-info',
    neutral: 'badge-neutral',
  }[tone] || 'badge-neutral'

  return <span className={`status-badge ${toneClass} ${className}`.trim()}>{children}</span>
}

export function Notice({ tone = 'info', title, children, action, className = '' }) {
  const role = tone === 'error' ? 'alert' : 'status'
  const toneClass = {
    error: 'notice-error',
    success: 'notice-success',
    warning: 'notice-warning',
    info: 'notice-info',
  }[tone] || 'notice-info'

  return (
    <div role={role} className={`notice-banner ${toneClass} ${className}`.trim()}>
      <div className="notice-body">
        {title && <p className="notice-title">{title}</p>}
        <div className="notice-text">{children}</div>
      </div>
      {action && <div className="notice-action">{action}</div>}
    </div>
  )
}

export function PageHeader({ title, subtitle, badge, action, headingRef }) {
  return (
    <header className="page-header">
      <div className="page-header-copy">
        <div className="page-header-title-row">
          <h1 tabIndex={-1} ref={headingRef} className="page-title">
            {title}
          </h1>
          {badge}
        </div>
        {subtitle && <p className="page-subtitle">{subtitle}</p>}
      </div>
      {action && <div className="page-header-action">{action}</div>}
    </header>
  )
}

export function Card({ children, className = '', as: Component = 'section', ...props }) {
  return (
    <Component className={`surface-card ${className}`.trim()} {...props}>
      {children}
    </Component>
  )
}

export function RubricGrid({ rubricScores }) {
  if (!rubricScores) return null
  return (
    <dl className="rubric-grid">
      {rubricDimensions.map(([key, label]) => {
        const raw = rubricScores[key]
        const numeric = typeof raw === 'number' && Number.isFinite(raw) ? raw : null
        const pct = numeric === null ? 0 : Math.max(0, Math.min(100, (numeric / 10) * 100))
        return (
          <div className="rubric-item" key={key}>
            <div className="rubric-item-header">
              <dt className="rubric-label">{label}</dt>
              <dd className="rubric-value tabular-nums">{formatScore(raw)}</dd>
            </div>
            <div className="rubric-track" aria-hidden="true">
              <div className="rubric-fill" style={{ width: `${pct}%` }} />
            </div>
          </div>
        )
      })}
    </dl>
  )
}

export function EmptyState({ icon = 'sparkles', title, description, action }) {
  return (
    <div className="empty-state">
      <div className="empty-state-icon" aria-hidden="true">
        <Icon name={icon} className="w-5 h-5" />
      </div>
      <h3 className="empty-state-title">{title}</h3>
      {description && <p className="empty-state-copy">{description}</p>}
      {action && <div className="empty-state-action">{action}</div>}
    </div>
  )
}
