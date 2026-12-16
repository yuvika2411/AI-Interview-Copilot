export function CandidateArt() {
  return (
    <svg viewBox="0 0 200 200" preserveAspectRatio="xMidYMid slice" aria-label="Illustrated candidate">
      <rect width="200" height="200" fill="#3A2A20" />
      <rect x="18" y="24" width="55" height="76" rx="8" fill="#4B3527" />
      <path d="M26 76h38M26 56h38" stroke="#614534" strokeWidth="3" />
      <rect x="31" y="35" width="9" height="21" rx="2" fill="#D67B50" />
      <rect x="43" y="39" width="9" height="17" rx="2" fill="#BDB0A1" />
      <circle cx="166" cy="54" r="25" fill="#F4AE7D" opacity=".16" />
      <path d="M167 135V75" stroke="#718064" strokeWidth="4" />
      <ellipse cx="151" cy="96" rx="19" ry="9" fill="#718064" transform="rotate(35 151 96)" />
      <ellipse cx="182" cy="78" rx="19" ry="9" fill="#8B9B7C" transform="rotate(-38 182 78)" />
      <path d="M38 200c4-48 28-64 62-64s58 16 62 64z" fill="#C97750" />
      <rect x="87" y="112" width="26" height="36" rx="12" fill="#B87959" />
      <path d="M57 126C38 42 75 34 100 34s62 8 43 92c-14 12-72 12-86 0z" fill="#17100D" />
      <ellipse cx="100" cy="91" rx="35" ry="43" fill="#CF9170" />
      <path d="M63 83c-4-48 70-51 74 0-22-3-39-12-48-26-4 14-13 23-26 26z" fill="#17100D" />
      <g fill="#271813">
        <ellipse className="eye" cx="86" cy="92" rx="3.2" ry="4" />
        <ellipse className="eye" cx="114" cy="92" rx="3.2" ry="4" />
      </g>
      <path
        d="M79 80q7-4 14 0M107 80q7-4 14 0M99 97l-3 11h7"
        stroke="#633729"
        strokeWidth="2.2"
        fill="none"
        strokeLinecap="round"
      />
      <path
        d="M87 116q13 10 26 0"
        stroke="#7b3028"
        strokeWidth="3"
        fill="none"
        strokeLinecap="round"
      />
    </svg>
  )
}
