import { lazy, Suspense, useState } from 'react'
import { Button } from './components/ui.jsx'

export function CodingVerdict({ result }) {
  if (!result) return null
  const label = ({PASSED:'Passed', WRONG_ANSWER:'Wrong answer', COMPILE_ERROR:'Compile error',
    RUNTIME_ERROR:'Runtime error', TIMEOUT:'Time limit exceeded'})[result.verdict] ?? 'Unavailable'
  return <p role="status">{label} · {result.passed} of {result.total} tests passed ({result.language})</p>
}

const MonacoJava = lazy(() => import('./components/MonacoJava.jsx'))

export default function CodingWorkspace({ problem, code, setCode, disabled, onSamples, submit }) {
  const [panel, setPanel] = useState('problem')
  return <>
    <div className="coding-tabs" role="group" aria-label="Coding workspace panels">
      {['problem','code'].map(tab => <Button key={tab} type="button" variant="secondary" aria-pressed={panel === tab}
        onClick={() => setPanel(tab)}>{tab === 'problem' ? 'Problem' : 'Code'}</Button>)}
    </div>
    <div className="coding-layout" data-panel={panel}>
      <section aria-label="Problem statement" className="surface-subcard career-stack-sm coding-problem">
        <h3 className="font-semibold">{problem.title}</h3><p>{problem.statement}</p><p>{problem.format}</p>
        <p>{problem.constraints}</p><h4 className="font-semibold">Sample tests</h4>
        {problem.samples.map((sample,index) => <div key={index}>
          <pre className="coding-example">Input{'\n'}{sample.input}Output{'\n'}{sample.output}</pre><p>{sample.explanation}</p>
        </div>)}
      </section>
      <div className="career-stack-sm coding-editor">
        <div className="live-code-toolbar">
          <span className="status-badge">Java</span>
          <div className="flex flex-wrap gap-2">
            <Button type="button" variant="secondary" size="sm" disabled={disabled}
              onClick={() => setCode(problem.starterCode ?? '')}>Reset editor</Button>
            <Button type="button" variant="secondary" size="sm" disabled={disabled || !code.trim()} onClick={onSamples}>Run sample tests</Button>
            {submit}
          </div>
        </div>
        <span>Java solution</span>
        <Suspense fallback={<p role="status">Loading the code editor…</p>}>
          <MonacoJava code={code} onChange={setCode} disabled={disabled} />
        </Suspense>
      </div>
    </div>
  </>
}
