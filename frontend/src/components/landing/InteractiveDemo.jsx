import { useState } from 'react'
import { LandingIcon } from '../../assets/icons/LandingIcons.jsx'
import { DEMO_PROJECTS, DEMO_STAGE_ICONS, DEMO_STAGE_NAMES } from './demoData.js'

export function InteractiveDemo() {
  const [projectIndex, setProjectIndex] = useState(0)
  const [stageIndex, setStageIndex] = useState(0)
  const [showBetter, setShowBetter] = useState(false)

  const project = DEMO_PROJECTS[projectIndex]

  function selectProject(index) {
    setProjectIndex(index)
    setStageIndex(0)
    setShowBetter(false)
  }

  function selectStage(index) {
    setStageIndex(index)
  }

  function handleNext() {
    setStageIndex((prev) => (prev + 1) % 5)
    setShowBetter(false)
  }

  function handlePrev() {
    setStageIndex((prev) => Math.max(0, prev - 1))
  }

  return (
    <section className="sec" id="demo">
      <div className="sh">
        <span className="eyebrow">Interactive demo · sample data</span>
        <h2>Try an interview in 30 seconds</h2>
        <p>Pick a project and walk through it. No account needed.</p>
      </div>

      <div className="demo">
        <aside>
          <span className="eyebrow" style={{ padding: '4px 6px 10px' }}>
            Choose a project
          </span>
          {DEMO_PROJECTS.map((item, index) => (
            <button
              key={item.name}
              type="button"
              className={`proj ${index === projectIndex ? 'on' : ''}`}
              aria-pressed={index === projectIndex}
              onClick={() => selectProject(index)}
            >
              <span className="fi">
                <LandingIcon name={item.icon} />
              </span>
              {item.name}
            </button>
          ))}
        </aside>

        <div className="body">
          <div className="stages" role="tablist" aria-label="Demo stages">
            {DEMO_STAGE_NAMES.map((name, index) => (
              <button
                key={name}
                type="button"
                role="tab"
                aria-selected={index === stageIndex}
                className={index <= stageIndex ? 'on' : ''}
                aria-label={name}
                onClick={() => selectStage(index)}
              >
                {name}
              </button>
            ))}
          </div>

          <div className="demo-stage" key={`${projectIndex}-${stageIndex}`}>
            {stageIndex < 4 ? (
              <div className="say">
                <span className="fi">
                  <LandingIcon name={DEMO_STAGE_ICONS[stageIndex]} />
                </span>
                <div>{project.stages[stageIndex]}</div>
              </div>
            ) : (
              <div>
                <div className="seg">
                  <button
                    type="button"
                    className={!showBetter ? 'on' : ''}
                    aria-pressed={!showBetter}
                    onClick={() => setShowBetter(false)}
                  >
                    Original answer
                  </button>
                  <button
                    type="button"
                    className={showBetter ? 'on' : ''}
                    aria-pressed={showBetter}
                    onClick={() => setShowBetter(true)}
                  >
                    Improved answer
                  </button>
                </div>

                <div className="answer-box">
                  {showBetter ? project.better : project.stages[2]}
                </div>

                <div className="row" style={{ marginTop: '14px' }}>
                  {showBetter ? (
                    <>
                      <span className="tag ok">Covers the edge case</span>
                      <span className="tag ok">Explains how</span>
                    </>
                  ) : (
                    <>
                      <span className="tag ok">Right direction</span>
                      <span className="tag bad">Too little detail</span>
                    </>
                  )}
                </div>
              </div>
            )}
          </div>

          <div className="row between">
            <button
              type="button"
              className="btn sm"
              style={{ visibility: stageIndex ? 'visible' : 'hidden' }}
              onClick={handlePrev}
            >
              <LandingIcon name="arrow-left" />
              Back
            </button>

            <button type="button" className="btn sm primary" onClick={handleNext}>
              {stageIndex === 4 ? (
                <>
                  Start over <LandingIcon name="rotate-ccw" />
                </>
              ) : (
                <>
                  Continue <LandingIcon name="arrow-right" />
                </>
              )}
            </button>
          </div>
        </div>
      </div>
    </section>
  )
}
