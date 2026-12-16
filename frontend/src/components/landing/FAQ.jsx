import { useState } from 'react'
import { LandingIcon } from '../../assets/icons/LandingIcons.jsx'
import { FAQ_ITEMS } from './demoData.js'

export function FAQ() {
  const [openItems, setOpenItems] = useState(() => new Set([0]))

  function toggleItem(index) {
    setOpenItems((prev) => {
      const next = new Set(prev)
      if (next.has(index)) next.delete(index)
      else next.add(index)
      return next
    })
  }

  return (
    <section className="sec faq" id="faq">
      <div className="sh">
        <span className="eyebrow">FAQs</span>
        <h2>Before you begin</h2>
        <p>Answers for the planned product. Check them against what has shipped before launch.</p>
      </div>

      <div>
        {FAQ_ITEMS.map((item, index) => {
          const isOpen = openItems.has(index)
          const panelId = `faq-panel-${index}`
          return (
            <div className={`faq-item ${isOpen ? 'open' : ''}`} key={item.question}>
              <button
                type="button"
                className="faq-trigger"
                aria-expanded={isOpen}
                aria-controls={panelId}
                onClick={() => toggleItem(index)}
              >
                <span>{item.question}</span>
                <LandingIcon name="plus" />
              </button>
              <div className="faq-body" id={panelId} aria-hidden={!isOpen}>
                <div className="faq-body-inner">
                  <p>{item.answer}</p>
                </div>
              </div>
            </div>
          )
        })}
      </div>
    </section>
  )
}
