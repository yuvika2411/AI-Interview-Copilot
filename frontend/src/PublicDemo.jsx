import { useRef, useState } from 'react'
import './home.css'

const examples = [
  {
    label: 'Delayed OTP delivery',
    bullet: 'Investigated delayed OTP delivery by tracing requests across the gateway and notification worker.',
    question: 'How did you isolate the OTP delay, and what did your measurements show?',
    before: ['I ', 'matched logs by request ID', ' and found that messages spent most of their time waiting for the worker.'],
    followUp: 'How did you use the request ID to separate time spent in the queue from time spent calling the provider?',
    after: ['I matched the enqueue, worker-start, and provider-response logs by request ID. ', 'The queue took 1,800 ms, while the provider call took 120 ms.', ' That pointed to the worker backlog.'],
    gap: 'Add a measurement from more than one request to show whether the pattern repeats.',
    improvement: 'The second answer separates queue wait from provider latency and gives a measurement for each.',
  },
  {
    label: 'Slow database query',
    bullet: 'Debugged a slow PostgreSQL order-history query and added a composite index for its filter and sort.',
    question: 'How did you confirm that the index helped the query?',
    before: ['I ', 'compared execution plans', ' before and after adding the index. The query came back faster.'],
    followUp: 'Which change in the execution plan told you the new index addressed the bottleneck?',
    after: ['With the same filters and dataset, I compared both runs using EXPLAIN ANALYZE. ', 'The index scan replaced a sequential scan and sort, and execution time fell from 620 ms to 95 ms.', ''],
    gap: 'Check the impact of the index on writes before calling the change a win.',
    improvement: 'The second answer names the plan change and measures it under the same conditions.',
  },
]

export function Wordmark() {
  return <span className="public-wordmark"><span className="public-symbol" aria-hidden="true">â†³</span> AI Interview Copilot</span>
}

function Evidence({ answer }) {
  return <>{answer[0]}<mark>{answer[1]}</mark>{answer[2]}</>
}

export default function PublicDemo({ onOpenSignIn, onOpenSignUp }) {
  const [selected, setSelected] = useState(0)
  const [step, setStep] = useState(0)
  const [menuOpen, setMenuOpen] = useState(false)
  const menuButton = useRef(null)
  const demoRef = useRef(null)
  const example = examples[selected]

  function jumpToDemo() {
    demoRef.current.focus({ preventScroll: true })
    demoRef.current.closest('.home-demo-section').scrollIntoView({ block: 'start' })
  }

  return (
    <div className="public-site">
      <a className="home-skip" href="#home-main">Skip to content</a>
      <header className="public-header public-width" onKeyDown={event => {
        if (event.key === 'Escape' && menuOpen) {
          setMenuOpen(false)
          menuButton.current.focus()
        }
      }}>
        <a href="#/" onClick={() => { setMenuOpen(false); window.scrollTo(0, 0) }} aria-label="AI Interview Copilot home"><Wordmark /></a>
        <button ref={menuButton} type="button" className="public-secondary home-menu" aria-expanded={menuOpen}
          aria-controls="home-navigation" onClick={() => setMenuOpen(!menuOpen)}>{menuOpen ? 'Close menu' : 'Menu'}</button>
        <div className="home-navigation" id="home-navigation" data-open={menuOpen}>
          <nav aria-label="Public navigation" onClick={() => setMenuOpen(false)}>
            <a href="#sample-demo" onClick={event => { event.preventDefault(); jumpToDemo() }}>Demo</a>
            <a href="#workflow">How It Works</a><a href="#features">Features</a><a href="#faq">FAQ</a>
          </nav>
          <div className="public-account-actions">
            <button className="public-quiet-link" type="button" onClick={onOpenSignIn}>Sign in</button>
            <button className="public-primary" type="button" onClick={onOpenSignUp}>Get started</button>
          </div>
        </div>
      </header>
      <main className="public-width" id="home-main" tabIndex={-1}>
        <div className="public-hero">
          <div className="public-intro">
            <h1>Be ready to explain what’s on your resume.</h1>
            <p>Practice questions based on your projects and target role, then see exactly what to improve in your answers.</p>
            <div className="public-actions">
              <button className="public-primary" type="button" onClick={jumpToDemo}>Try the demo <span aria-hidden="true">↓</span></button>
              <button className="public-secondary" type="button" onClick={onOpenSignUp}>Get started</button>
            </div>
          </div>
          <article className="home-preview home-hero-preview">
            <header><span>Practice preview</span><span>Sample</span></header>
            <div className="home-evidence"><small>From your resume</small><p>{examples[0].bullet}</p></div>
            <div><small>Interview question</small><p className="home-preview-question">{examples[0].question}</p></div>
            <div className="home-feedback"><small>Example feedback</small><p>Name the two timestamps you compared and share the difference you measured.</p></div>
          </article>
        </div>

        <section className="home-section home-demo-section" aria-labelledby="walkthrough-title">
          <div className="home-section-heading">
            <h2 id="walkthrough-title">One bullet. One better answer.</h2>
            <p>Follow a resume claim from the first question to a more specific answer.</p>
          </div>
          <section className="public-demo" id="sample-demo" ref={demoRef} tabIndex={-1} aria-label="Sample walkthrough">
            <div className="walkthrough-header">
              <h2 id="walkthrough-title">One bullet. One better answer.</h2>
              <p>Sample walkthrough Â· No account needed</p>
            </div>
            <div className="walkthrough-body">
              <div className="walkthrough-samples" role="group" aria-label="Sample resume bullets">
                {examples.map((item, index) => (
                  <button key={item.label} type="button" aria-pressed={index === selected}
                    onClick={() => {setSelected(index); setStep(0)}}>{item.label}</button>
                ))}
              </div>

              <div className="walkthrough-bullet">
                <p className="walkthrough-label">Resume bullet</p>
                <p>{example.bullet}</p>
              </div>

              <div className="walkthrough-steps" role="group" aria-label="Walkthrough steps">
                {['Resume bullet', 'Follow-up', 'Compare answers'].map((label, index) => (
                  <button key={label} type="button" aria-pressed={step === index} onClick={() => setStep(index)}>{label}</button>
                ))}
              </div>

              <div className="walkthrough-content" aria-live="polite">
                <p className="walkthrough-label">Original question</p>
                <p className="walkthrough-question">{example.question}</p>
                {step === 1 && (
                  <>
                    <div className="walkthrough-answer"><p className="walkthrough-label">Sample answer</p><p><Evidence answer={example.before} /></p></div>
                    <div className="walkthrough-answer"><p className="walkthrough-label">Follow-up</p><p>{example.followUp}</p></div>
                  </>
                )}
                {step === 2 && (
                  <>
                    <div className="walkthrough-comparison">
                      <div className="walkthrough-answer"><p className="walkthrough-label">First attempt</p><p>{example.before.join('')}</p></div>
                      <div className="walkthrough-answer"><p className="walkthrough-label">Second attempt</p><p><Evidence answer={example.after} /></p></div>
                    </div>
                    <div className="walkthrough-improvement"><p className="walkthrough-label">What improved</p><p>{example.improvement}</p><p className="walkthrough-label mt-3">Remaining gap</p><p>{example.gap}</p></div>
                  </>
                )}
              </div>

              {step < 2 && <button className="public-primary walkthrough-next" type="button" onClick={() => setStep(step + 1)}>
                {step === 0 ? 'See the follow-up' : 'Compare attempts'} <span aria-hidden="true">â†’</span>
              </button>}
              <div className="home-demo-footer">
                <button type="button" className="public-secondary" onClick={onOpenSignUp}>Practice with your own resume</button>
              </div>
            </div>
          </section>
        </section>

        <section className="home-section home-workflow" id="workflow" aria-labelledby="workflow-title">
          <div className="home-section-heading"><h2 id="workflow-title">How it works</h2></div>
          <ol>
            <li><h3>Upload a resume</h3><p>Add a text-based PDF to extract your projects, skills, and experience.</p></li>
            <li><h3>Review your profile</h3><p>Check the extracted details and correct them before using them in practice.</p></li>
            <li><h3>Customize a mock interview</h3><p>Choose a role and round. Add an optional job description to focus the questions.</p></li>
            <li><h3>Get feedback and improve</h3><p>See your scored answers, revisit the report, and retry an eligible question.</p></li>
          </ol>
        </section>

        <section className="home-section" id="features" aria-labelledby="features-title">
          <div className="home-section-heading"><h2 id="features-title">More than just mock interview practice</h2></div>
          <article className="home-showcase">
            <div><h3>Resume Analysis</h3><p>Find claims that could be easier to understand. Review suggested wording and keep it grounded in work you actually did.</p></div>
            <div className="home-preview">
              <header><span>Resume Studio</span><span>Sample</span></header>
              <div><small>Original bullet</small><p>Worked on debugging OTP delays using gateway and worker logs.</p></div>
              <div><small>What could be clearer</small><p>Name the delay you investigated and the two parts of the system you checked.</p></div>
              <div className="home-feedback"><small>Suggested rewrite</small><p>Investigated delayed OTP delivery using logs from the gateway and notification worker.</p></div>
            </div>
          </article>
          <article className="home-showcase">
            <div><h3>Customized Mock Interviews</h3><p>The role sets the subject matter, the round sets the kind of questions, and an optional job description helps focus the practice on relevant requirements.</p></div>
            <div className="home-preview">
              <header><span>Interview setup</span><span>Sample</span></header>
              <dl className="home-example-fields">
                <div><dt>Role</dt><dd>Java Backend Developer</dd></div>
                <div><dt>Round</dt><dd>Technical</dd></div>
                <div><dt>Job description · Optional</dt><dd>Build REST APIs with Spring Boot and investigate slow PostgreSQL queries.</dd></div>
              </dl>
            </div>
          </article>
          <article className="home-showcase">
            <div><h3>Interview Analysis</h3><p>See how your answers scored and what to improve. Open saved reports from History or retry an eligible question to compare both attempts.</p></div>
            <div className="home-preview">
              <header><span>Interview report</span><span>Sample</span></header>
              <div className="home-result-score"><strong>7<small> / 10</small></strong><span>Overall score</span></div>
              <div><small>Strength</small><p>You explained how you isolated the queue.</p></div>
              <div><small>Next improvement</small><p>Give a measurement for the queue and the provider call.</p></div>
              <div className="home-report-answers">
                <div><small>Your answer</small><p>Most of the delay was in the queue.</p></div>
                <div className="home-feedback"><small>A stronger answer</small><p>The logs showed 1,800 ms in the queue and 120 ms calling the provider.</p></div>
              </div>
            </div>
          </article>
        </section>

        <section className="home-section home-faq" id="faq" aria-labelledby="faq-title">
          <div className="home-section-heading"><h2 id="faq-title">Have questions?</h2></div>
          <div>
            <details name="home-faq"><summary>Does the demo need an account?</summary><p>No. The walkthrough uses sample content and saves nothing. You can try every step while signed out.</p></details>
            <details name="home-faq"><summary>Do I need a resume or job description?</summary><p>No. You can start an interview without either. Add a resume or job description if you want to give the interview more context.</p></details>
            <details name="home-faq"><summary>How does feedback work?</summary><p>Interview answers are evaluated for correctness, relevance, clarity, and completeness. Your report shows saved scores and specific feedback where available.</p></details>
            <details name="home-faq"><summary>Can I reopen my results?</summary><p>Yes. Sign in to the same account and open the saved interview or answer comparison from History.</p></details>
          </div>
        </section>

        <section className="home-final" aria-labelledby="home-final-title">
          <div><h2 id="home-final-title">Practice your next interview.</h2><p>Create an account to start with your own resume or jump straight into a mock interview.</p></div>
          <button className="public-primary" type="button" onClick={onOpenSignUp}>Create an account <span aria-hidden="true">→</span></button>
        </section>
      </main>
      <footer className="public-width public-footer">
        <div><a href="#/" onClick={() => window.scrollTo(0, 0)}><Wordmark /></a><p>Interview practice for students, built around the work you can explain.</p></div>
        <nav aria-label="Footer">
          <a href="#sample-demo">Demo</a><a href="#workflow">How It Works</a><a href="#features">Features</a><a href="#faq">FAQ</a>
          <button type="button" className="public-quiet-link" onClick={onOpenSignIn}>Sign in</button>
          <button type="button" className="public-quiet-link" onClick={onOpenSignUp}>Get started</button>
        </nav>
      </footer>
    </div>
  )
}
