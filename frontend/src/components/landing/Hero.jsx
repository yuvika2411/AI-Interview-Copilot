import { LandingIcon } from '../../assets/icons/LandingIcons.jsx'
import { InterviewPreview } from './InterviewPreview.jsx'

export function Hero({ onOpenSignUp, onTryDemo }) {
  return (
    <div className="herozone">
      <div className="wrap">
        <header className="hero">
          <div>
            <span className="eyebrow">
              <LandingIcon name="sparkles" />
              AI interview practice
            </span>
            <h1>
              Turn your resume into your next <em>mock interview.</em>
            </h1>
            <p>
              Questions built from your projects, follow-ups built from your answers, and a clear path to a better second try.
            </p>
            <div className="row">
              <button type="button" className="btn primary" onClick={onOpenSignUp}>
                Start practising
                <LandingIcon name="arrow-right" className="go" />
              </button>
              <button type="button" className="btn" onClick={onTryDemo}>
                <LandingIcon name="circle-play" />
                Try the demo
              </button>
            </div>
            <div className="proof">
              <span>
                <LandingIcon name="file-text" />
                Resume-aware
              </span>
              <span>
                <LandingIcon name="git-branch" />
                Adaptive follow-ups
              </span>
              <span>
                <LandingIcon name="repeat" />
                Improve Your Answer
              </span>
            </div>
          </div>

          <InterviewPreview />
        </header>
      </div>
    </div>
  )
}
