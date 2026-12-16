import { useEffect, useRef } from 'react'
import * as monaco from 'monaco-editor/editor/editor.api.js'
import EditorWorker from 'monaco-editor/editor/editor.worker.js?worker'
import 'monaco-editor/languages/definitions/java/register.js'

self.MonacoEnvironment = { getWorker: () => new EditorWorker() }
monaco.editor.defineTheme('copilot', {
  base: 'vs-dark', inherit: true, rules: [],
  colors: { 'editor.background': '#151311', 'editorLineNumber.foreground': '#BDB0A1', 'editorCursor.foreground': '#F4AE7D' },
})

export default function MonacoJava({ code, onChange, disabled }) {
  const container = useRef(null)
  const editor = useRef(null)
  const change = useRef(onChange)
  const initial = useRef(code)
  useEffect(() => { change.current = onChange }, [onChange])
  useEffect(() => {
    const instance = monaco.editor.create(container.current, {
      value: initial.current, language: 'java', theme: 'copilot', automaticLayout: true,
      minimap: { enabled: false }, ariaLabel: 'Java solution', scrollBeyondLastLine: false,
      wordWrap: 'on', tabSize: 4, fontFamily: 'JetBrains Mono, monospace',
    })
    editor.current = instance
    let last = initial.current
    const listener = instance.onDidChangeModelContent(() => {
      const next = instance.getValue()
      if (next.length > 8000) {
        instance.setValue(last)
        return
      }
      last = next
      change.current(next)
    })
    return () => {
      listener.dispose()
      instance.getModel()?.dispose()
      instance.dispose()
      editor.current = null
    }
  }, [])
  useEffect(() => {
    if (editor.current && editor.current.getValue() !== code) editor.current.setValue(code)
  }, [code])
  useEffect(() => { editor.current?.updateOptions({ readOnly: disabled }) }, [disabled])
  return <div ref={container} className="prototype-code-editor" />
}
