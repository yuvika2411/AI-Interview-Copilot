export function ClimbArt() {
  return (
    <svg className="hero-art" viewBox="0 0 340 240" aria-hidden="true">
      <circle cx="224" cy="112" r="104" fill="#48291d" />
      <circle cx="224" cy="112" r="72" fill="#573021" />
      <circle cx="270" cy="52" r="27" fill="#F4AE7D" />
      <g fill="#D67B50">
        <rect x="72" y="184" width="66" height="56" rx="10" />
        <rect x="146" y="146" width="66" height="94" rx="10" fill="#E49265" />
        <rect x="220" y="106" width="66" height="134" rx="10" fill="#F4AE7D" />
      </g>
      <path
        d="M99 154C145 148 147 111 179 109s36-30 70-35"
        fill="none"
        stroke="#F1E7D8"
        strokeWidth="3"
        strokeDasharray="2 9"
        strokeLinecap="round"
      />
      <path d="M253 98V36" stroke="#F1E7D8" strokeWidth="4" strokeLinecap="round" />
      <path d="M255 37h49l-13 17 13 17h-49z" fill="#F1E7D8" />
      <g transform="translate(34 67)">
        <rect width="92" height="50" rx="16" fill="#F1E7D8" />
        <path d="M26 48l-6 21 26-21" fill="#F1E7D8" />
        <g stroke="#D67B50" strokeWidth="6" strokeLinecap="round">
          <path d="M28 30v-9M46 35V15M64 31V19" />
        </g>
      </g>
    </svg>
  )
}
