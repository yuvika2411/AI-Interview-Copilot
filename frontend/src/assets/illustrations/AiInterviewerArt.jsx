export function AiInterviewerArt() {
  return (
    <svg viewBox="0 0 200 200" aria-label="AI interviewer avatar">
      <circle className="halo" cx="100" cy="96" r="78" fill="none" stroke="#F4AE7D" />
      <circle
        className="halo"
        style={{ animationDelay: '.9s' }}
        cx="100"
        cy="96"
        r="78"
        fill="none"
        stroke="#D67B50"
      />
      <circle cx="100" cy="96" r="76" fill="#2B201A" stroke="#4d3628" />
      <path d="M48 156c8-26 28-36 52-36s44 10 52 36a76 76 0 0 1-104 0z" fill="#D67B50" />
      <rect x="88" y="108" width="24" height="24" rx="11" fill="#D9A083" />
      <rect x="56" y="38" width="88" height="88" rx="38" fill="#F1E7D8" />
      <rect x="68" y="58" width="64" height="48" rx="22" fill="#211914" />
      <circle className="eye" cx="86" cy="76" r="5.5" fill="#F4AE7D" />
      <circle className="eye" cx="114" cy="76" r="5.5" fill="#F4AE7D" />
      <rect
        className="mouth"
        x="88"
        y="89"
        width="24"
        height="7"
        rx="3.5"
        fill="#F4AE7D"
        style={{ transform: 'scaleY(.45)', transformBox: 'fill-box', transformOrigin: 'center' }}
      />
      <rect x="45" y="66" width="15" height="31" rx="7.5" fill="#D67B50" />
      <rect x="140" y="66" width="15" height="31" rx="7.5" fill="#D67B50" />
    </svg>
  )
}
