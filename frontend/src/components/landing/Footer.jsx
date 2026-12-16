import { LandingIcon } from '../../assets/icons/LandingIcons.jsx'
import { BrandLogo } from '../../assets/illustrations/BrandLogo.jsx'
import { CtaRingsArt } from '../../assets/illustrations/CtaRingsArt.jsx'

export function Footer({ onScrollTo, onOpenSignIn, onOpenSignUp, onShowToast }) {
  return (
    <>
      <div className="cta">
        <div>
          <h2>Walk into your next interview having already done it.</h2>
          <p>Your first practice round takes about ten minutes.</p>
          <button type="button" className="btn" onClick={onOpenSignUp}>
            Start practising
            <LandingIcon name="arrow-right" className="go" />
          </button>
        </div>
        <CtaRingsArt />
      </div>

      <footer>
        <div className="fgrid">
          <div>
            <div className="logo" style={{ marginBottom: '16px' }}>
              <BrandLogo />
              <div>
                Interview Copilot<small>Practise. Defend. Improve.</small>
              </div>
            </div>
            <p className="muted" style={{ maxWidth: '280px' }}>
              AI-powered interview preparation for students, freshers and job seekers.
            </p>
          </div>

          <div>
            <h4>Product</h4>
            <a
              href="#features"
              onClick={(event) => {
                event.preventDefault()
                onScrollTo('features')
              }}
            >
              Features
            </a>
            <a
              href="#demo"
              onClick={(event) => {
                event.preventDefault()
                onScrollTo('demo')
              }}
            >
              Interactive demo
            </a>
            <a
              href="#how"
              onClick={(event) => {
                event.preventDefault()
                onScrollTo('how')
              }}
            >
              How it works
            </a>
          </div>

          <div>
            <h4>Account</h4>
            <button type="button" className="flink" onClick={onOpenSignIn}>
              Sign in
            </button>
            <button type="button" className="flink" onClick={onOpenSignUp}>
              Get started
            </button>
            <a
              href="#faq"
              onClick={(event) => {
                event.preventDefault()
                onScrollTo('faq')
              }}
            >
              FAQs
            </a>
          </div>

          <div>
            <h4>Legal &amp; contact</h4>
            <button
              type="button"
              className="flink"
              onClick={() => onShowToast('Privacy Policy page is not designed yet')}
            >
              Privacy Policy
            </button>
            <button
              type="button"
              className="flink"
              onClick={() => onShowToast('Terms of Use page is not designed yet')}
            >
              Terms of Use
            </button>
            <button
              type="button"
              className="flink"
              onClick={() => onShowToast('Add your contact email here')}
            >
              Contact
            </button>
          </div>
        </div>

        <div className="fbot">
          <span>© 2026 AI Interview Copilot</span>
          <span>UI prototype · all scores and examples are sample data</span>
        </div>
      </footer>
    </>
  )
}
