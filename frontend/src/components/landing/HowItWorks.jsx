import { LandingIcon } from '../../assets/icons/LandingIcons.jsx'
import { HOW_IT_WORKS_STEPS } from './demoData.js'

export function HowItWorks() {
  return (
    <section className="sec" id="how" style={{ paddingTop: '20px' }}>
      <div className="sh">
        <span className="eyebrow">How it works</span>
        <h2>From resume to ready</h2>
      </div>
      <div className="how">
        {HOW_IT_WORKS_STEPS.map((step) => (
          <div key={step.num}>
            <div className="fi">
              <LandingIcon name={step.icon} />
            </div>
            <small>{step.num}</small>
            <h4>{step.title}</h4>
            <p>{step.description}</p>
          </div>
        ))}
      </div>
    </section>
  )
}
