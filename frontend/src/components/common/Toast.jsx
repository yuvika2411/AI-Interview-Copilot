export function Toast({ message }) {
  return (
    <div className={`toast ${message ? 'on' : ''}`} role="status" aria-live="polite">
      {message}
    </div>
  )
}
