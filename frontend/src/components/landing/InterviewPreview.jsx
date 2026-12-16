import { useEffect, useState } from 'react'
import { LandingIcon } from '../../assets/icons/LandingIcons.jsx'
import { AiInterviewerArt } from '../../assets/illustrations/AiInterviewerArt.jsx'
import { CandidateArt } from '../../assets/illustrations/CandidateArt.jsx'
import { HERO_SCRIPT } from './demoData.js'

const WAVE_BARS = 42

export function InterviewPreview() {
  const [stepIndex, setStepIndex] = useState(0)
  const [charCount, setCharCount] = useState(0)
  const [waveHeights, setWaveHeights] = useState(() => Array(WAVE_BARS).fill(0.2))

  useEffect(() => {
    const prefersReducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    let si = 0
    let sc = prefersReducedMotion ? HERO_SCRIPT[0].text.length : 0
    let hold = 0

    const interval = setInterval(() => {
      const current = HERO_SCRIPT[si]
      const typing = sc < current.text.length

      if (prefersReducedMotion) {
        sc = current.text.length
      } else {
        sc = Math.min(current.text.length, sc + 2)
      }

      setStepIndex(si)
      setCharCount(sc)
      setWaveHeights(
        Array.from({ length: WAVE_BARS }, (_, k) =>
          typing && !prefersReducedMotion
            ? 0.2 + Math.random() * 0.8 * Math.sin(((k + 1) / (WAVE_BARS + 1)) * Math.PI)
            : 0.2
        )
      )

      if (!typing && ++hold > (prefersReducedMotion ? 70 : 36)) {
        si = (si + 1) % HERO_SCRIPT.length
        sc = 0
        hold = 0
      }
    }, 70)

    return () => clearInterval(interval)
  }, [])

  const current = HERO_SCRIPT[stepIndex]
  const typing = charCount < current.text.length
  const aiTalking = current.isAi && typing

  return (
    <div className="sim" id="sim">
      <div className="float f1">
        <div className="fi">
          <LandingIcon name="git-branch" />
        </div>
        <div>
          <b>Follow-up detected</b>
          <span className="muted">Probing: concurrency</span>
        </div>
      </div>

      <div className="float f2">
        <div className="fi">
          <LandingIcon name="trending-up" />
        </div>
        <div>
          <b>Retry score 8.5</b>
          <span className="muted">+2.0 · sample result</span>
        </div>
      </div>

      <div className="sim-top">
        <span className="tag a">Sample simulation</span>
        <span>Java Backend · Question 3 of 8</span>
      </div>

      <div className="tiles">
        <div className={`tile ${aiTalking ? 'talking' : ''}`} id="simAi">
          <AiInterviewerArt />
          <label>AI interviewer</label>
        </div>
        <div className="tile">
          <CandidateArt />
          <label>Candidate</label>
        </div>
      </div>

      <div className="sim-q">
        <small>{current.who}</small>
        <p>{current.text.slice(0, charCount)}</p>
      </div>

      <div className="wave" aria-hidden="true">
        {waveHeights.map((scaleY, index) => (
          <i key={index} style={{ transform: `scaleY(${scaleY})` }} />
        ))}
      </div>
    </div>
  )
}
