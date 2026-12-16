import { useEffect, useState } from 'react'
import { LandingIcon } from '../../assets/icons/LandingIcons.jsx'
import { BrandLogo } from '../../assets/illustrations/BrandLogo.jsx'

export function Navbar({ onScrollTo, onOpenSignIn, onOpenSignUp }) {
  const [menuOpen, setMenuOpen] = useState(false)

  useEffect(() => {
    function onKeyDown(event) {
      if (event.key === 'Escape') setMenuOpen(false)
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [])

  function handleNav(sectionId) {
    setMenuOpen(false)
    onScrollTo(sectionId)
  }

  return (
    <nav className={`nav ${menuOpen ? 'open' : ''}`} id="nav" aria-label="Primary">
      <a
        className="logo"
        href="#home"
        onClick={(event) => {
          event.preventDefault()
          setMenuOpen(false)
          window.scrollTo({ top: 0, behavior: 'smooth' })
        }}
      >
        <BrandLogo />
        <div>
          Interview Copilot<small>Practise. Defend. Improve.</small>
        </div>
      </a>

      <div className="links">
        <a
          href="#features"
          onClick={(event) => {
            event.preventDefault()
            handleNav('features')
          }}
        >
          Features
        </a>
        <a
          href="#how"
          onClick={(event) => {
            event.preventDefault()
            handleNav('how')
          }}
        >
          How it works
        </a>
        <a
          href="#demo"
          onClick={(event) => {
            event.preventDefault()
            handleNav('demo')
          }}
        >
          Demo
        </a>
        <a
          href="#faq"
          onClick={(event) => {
            event.preventDefault()
            handleNav('faq')
          }}
        >
          FAQs
        </a>
      </div>

      <div className="row acts">
        <button
          type="button"
          className="btn sm"
          onClick={() => {
            setMenuOpen(false)
            onOpenSignIn()
          }}
        >
          Sign in
        </button>
        <button
          type="button"
          className="btn sm primary"
          onClick={() => {
            setMenuOpen(false)
            onOpenSignUp()
          }}
        >
          Get started
        </button>
      </div>

      <button
        type="button"
        className="iconbtn burger"
        aria-label="Menu"
        aria-expanded={menuOpen}
        onClick={() => setMenuOpen((open) => !open)}
      >
        <LandingIcon name="menu" />
      </button>
    </nav>
  )
}
