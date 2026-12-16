import { useEffect, useRef, useState } from 'react'
import { Toast } from '../components/common/Toast.jsx'
import { FAQ } from '../components/landing/FAQ.jsx'
import { Features } from '../components/landing/Features.jsx'
import { Footer } from '../components/landing/Footer.jsx'
import { Hero } from '../components/landing/Hero.jsx'
import { HowItWorks } from '../components/landing/HowItWorks.jsx'
import { InteractiveDemo } from '../components/landing/InteractiveDemo.jsx'
import { Navbar } from '../components/landing/Navbar.jsx'
import '../styles/variables.css'
import '../styles/landing.css'

export default function LandingPage({ onOpenSignIn, onOpenSignUp }) {
  const [toastMessage, setToastMessage] = useState('')
  const toastTimerRef = useRef(null)

  useEffect(() => {
    return () => {
      if (toastTimerRef.current) clearTimeout(toastTimerRef.current)
    }
  }, [])

  function showToast(message) {
    setToastMessage(message)
    if (toastTimerRef.current) clearTimeout(toastTimerRef.current)
    toastTimerRef.current = setTimeout(() => setToastMessage(''), 2600)
  }

  function scrollToSection(sectionId) {
    document.getElementById(sectionId)?.scrollIntoView({ behavior: 'smooth' })
  }

  return (
    <div className="landing-root">
      <Navbar
        onScrollTo={scrollToSection}
        onOpenSignIn={onOpenSignIn}
        onOpenSignUp={onOpenSignUp}
      />

      <Hero
        onOpenSignUp={onOpenSignUp}
        onTryDemo={() => scrollToSection('demo')}
      />

      <div className="wrap">
        <InteractiveDemo />
        <HowItWorks />
        <Features />
        <FAQ />
        <Footer
          onScrollTo={scrollToSection}
          onOpenSignIn={onOpenSignIn}
          onOpenSignUp={onOpenSignUp}
          onShowToast={showToast}
        />
      </div>

      <Toast message={toastMessage} />
    </div>
  )
}
