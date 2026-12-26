import { Check, ChevronDown } from 'lucide-react'
import { useEffect, useId, useRef, useState, type KeyboardEvent } from 'react'

export interface Option { value: string; text: string; note?: string }

/**
 * A dropdown in the site's own look. Focus stays on the button; arrows, Home, End, typing, Enter and
 * Escape work as in a native one. The list is a popover, so dialogs and scrolling areas cannot cut it off.
 */
export function Select({ label, hideLabel, name, value, options, placeholder, onChange }: {
  label: string
  hideLabel?: boolean
  /** Adds the value to the surrounding form under this name. */
  name?: string
  value: string
  options: Option[]
  placeholder?: string
  onChange(value: string): void
}) {
  const id = useId()
  const button = useRef<HTMLButtonElement>(null)
  const list = useRef<HTMLUListElement>(null)
  const typed = useRef({ text: '', at: 0 })
  const [open, setOpen] = useState(false)
  const [active, setActive] = useState(0)
  const selected = options.findIndex(o => o.value === value)
  const chosen = options[selected]
  // Asked directly, because the state follows a moment later and fast typing would close the list again
  const isOpen = () => list.current!.matches(':popover-open')

  useEffect(() => {
    if (open) list.current?.children[active]?.scrollIntoView({ block: 'nearest' })
  }, [open, active])

  useEffect(() => {
    if (!open) return
    const close = (e: Event) => { if (e.target !== list.current) list.current?.hidePopover() }
    window.addEventListener('scroll', close, true)
    window.addEventListener('resize', close)
    return () => {
      window.removeEventListener('scroll', close, true)
      window.removeEventListener('resize', close)
    }
  }, [open])

  /** Below the button, or above it when there is clearly more room there. */
  function place() {
    const box = button.current!.getBoundingClientRect()
    const below = window.innerHeight - box.bottom - 16
    const above = box.top - 16
    const up = below < 240 && above > below
    Object.assign(list.current!.style, {
      left: `${box.left}px`,
      width: `${box.width}px`,
      top: up ? 'auto' : `${box.bottom + 6}px`,
      bottom: up ? `${window.innerHeight - box.top + 6}px` : 'auto',
      maxHeight: `${Math.min(380, up ? above : below)}px`,
    })
  }

  function choose(index: number) {
    list.current!.hidePopover()
    button.current!.focus()
    if (options[index] && options[index].value !== value) onChange(options[index].value)
  }

  function onKeyDown(e: KeyboardEvent) {
    const last = options.length - 1
    const moves: Record<string, number> = {
      ArrowDown: Math.min(last, active + 1), ArrowUp: Math.max(0, active - 1), Home: 0, End: last,
      PageDown: Math.min(last, active + 8), PageUp: Math.max(0, active - 8),
    }
    if (e.key === 'Enter' || e.key === ' ' || e.key in moves) {
      e.preventDefault()
      if (!isOpen()) button.current!.click()
      else if (e.key in moves) setActive(moves[e.key])
      else choose(active)
    } else if (e.key === 'Tab') {
      if (isOpen()) list.current!.hidePopover()
    } else if (e.key.length === 1 && !e.ctrlKey && !e.metaKey && !e.altKey) {
      const now = Date.now()
      const text = (now - typed.current.at < 700 ? typed.current.text : '') + e.key.toLowerCase()
      typed.current = { text, at: now }
      const starts = options.findIndex(o => o.text.toLowerCase().startsWith(text))
      const found = starts >= 0 ? starts : options.findIndex(o => o.text.toLowerCase().includes(text))
      if (found < 0) return
      if (!isOpen()) button.current!.click()
      // After the opening click, which starts at the chosen option
      setTimeout(() => setActive(found))
    }
  }

  return (
    <div className="field">
      {!hideLabel && <span id={`${id}l`} onClick={() => button.current!.focus()}>{label}</span>}
      <button ref={button} type="button" className="select" role="combobox" popoverTarget={`${id}p`}
        aria-label={hideLabel ? label : undefined} aria-labelledby={hideLabel ? undefined : `${id}l`}
        aria-haspopup="listbox" aria-expanded={open} aria-controls={`${id}p`}
        aria-activedescendant={open ? `${id}o${active}` : undefined}
        onKeyDown={onKeyDown} onKeyUp={e => { if (e.key === ' ') e.preventDefault() }}>
        <span>{chosen?.text ?? placeholder}</span>
        {chosen?.note && <span>{chosen.note}</span>}
        <ChevronDown aria-hidden="true" />
      </button>
      {name && <input type="hidden" name={name} value={value} />}
      <ul ref={list} id={`${id}p`} className="select-list" role="listbox" popover="auto" aria-label={label}
        onBeforeToggle={e => {
          if (e.newState !== 'open') return
          place()
          setActive(Math.max(0, selected))
        }}
        onToggle={e => setOpen(e.newState === 'open')}>
        {options.map((o, i) => (
          <li key={o.value} id={`${id}o${i}`} role="option" aria-selected={i === selected}
            className={i === active ? 'active' : ''} onPointerMove={() => setActive(i)} onClick={() => choose(i)}>
            <span>{o.text}</span>
            {o.note && <span className="money">{o.note}</span>}
            {i === selected && <Check aria-hidden="true" />}
          </li>
        ))}
      </ul>
    </div>
  )
}
