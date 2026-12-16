import { LandingIcon } from '../../assets/icons/LandingIcons.jsx'

export function Features() {
  return (
    <section className="sec" id="features" style={{ paddingTop: '10px' }}>
      <div className="sh" style={{ marginBottom: 0 }}>
        <span className="eyebrow">Features</span>
        <h2>More than a question bank</h2>
      </div>

      <div className="show">
        <div>
          <span className="tag a">
            <LandingIcon name="shield-check" />
            Defend your resume
          </span>
          <h3>Can you back up every line?</h3>
          <p>Pick any bullet and face the questions an interviewer would ask about it.</p>
          <ul>
            <li>
              <LandingIcon name="check" />
              Questions from your exact wording
            </li>
            <li>
              <LandingIcon name="check" />
              Probes ownership and implementation
            </li>
          </ul>
        </div>
        <div className="art paper">
          <div className="sheet">
            <b style={{ fontFamily: 'var(--head)' }}>Projects</b>
            <i style={{ width: '70%' }} />
            <i style={{ width: '90%' }} />
            <mark>
              Improved OTP authentication performance by identifying delays in external email delivery.
            </mark>
            <i style={{ width: '84%' }} />
            <i style={{ width: '55%' }} />
          </div>
          <div className="ask">How did you prove email delivery was the bottleneck?</div>
        </div>
      </div>

      <div className="show">
        <div>
          <span className="tag a">
            <LandingIcon name="repeat" />
            Improve Your Answer
          </span>
          <h3>See yourself get better</h3>
          <p>Retry the same question and compare both attempts on the same rubric.</p>
          <ul>
            <li>
              <LandingIcon name="check" />
              Original answer is preserved
            </li>
            <li>
              <LandingIcon name="check" />
              Score change on four criteria
            </li>
          </ul>
        </div>
        <div className="art dark">
          <div className="cmp">
            <div>
              <div className="row between">
                <span className="tag">First attempt</span>
                <span className="n muted">6.5</span>
              </div>
              <p className="small muted">
                “An interface provides abstraction, an abstract class can have methods.”
              </p>
            </div>
            <div>
              <div className="row between">
                <span className="tag a">Second attempt</span>
                <span className="n" style={{ color: 'var(--accent)' }}>
                  8.5
                </span>
              </div>
              <p className="small">
                “An abstract class holds shared state and constructors. An interface is a contract, and a class can implement several.”
              </p>
            </div>
          </div>
        </div>
      </div>

      <div className="show">
        <div>
          <span className="tag a">
            <LandingIcon name="target" />
            Job description matching
          </span>
          <h3>Prepare for the job in front of you</h3>
          <p>Paste a job description and see which requirements your resume already proves.</p>
          <ul>
            <li>
              <LandingIcon name="check" />
              Strong, weak and missing evidence
            </li>
            <li>
              <LandingIcon name="check" />
              One click into a tailored interview
            </li>
          </ul>
        </div>
        <div className="art rust">
          <div className="match">
            <div>
              Java + Spring Boot
              <span className="tag ok">
                <LandingIcon name="check" />
                Strong
              </span>
            </div>
            <div>
              Docker
              <span className="tag ok">
                <LandingIcon name="check" />
                Strong
              </span>
            </div>
            <div>
              PostgreSQL
              <span className="tag a">
                <LandingIcon name="minus" />
                Weak evidence
              </span>
            </div>
            <div>
              Kubernetes
              <span className="tag bad">
                <LandingIcon name="x" />
                Missing
              </span>
            </div>
          </div>
        </div>
      </div>

      <div className="show">
        <div>
          <span className="tag a">
            <LandingIcon name="git-branch" />
            Adaptive interviews
          </span>
          <h3>It listens, then digs deeper</h3>
          <p>
            Each follow-up uses what you just said. Technical questions can be grounded in a curated knowledge base.
          </p>
          <ul>
            <li>
              <LandingIcon name="check" />
              Context-aware follow-ups
            </li>
            <li>
              <LandingIcon name="check" />
              RAG-supported technical topics
            </li>
          </ul>
        </div>
        <div className="art dark">
          <div className="tree">
            <div>
              <small>Question</small>What is dependency injection?
            </div>
            <div>
              <small>You said</small>“I usually use constructor injection.”
            </div>
            <div>
              <small>Follow-up</small>Why prefer it over field injection?
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}
