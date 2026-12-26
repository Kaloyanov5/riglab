import { useEffect, useMemo, useState } from 'react'
import { api, type Message } from '../api'
import { requestAround, type Chosen, type Slot } from '../build'
import { useI18n } from '../i18n'
import { SPECS, type Part } from '../parts'
import { Select } from '../Select'
import { Dialog, PartFacts, PartImage } from '../ui'

type Results = Record<number, { compatible: boolean; errors: Message[] }>

/** Choosing a part: those that fit first, the rest in a closed section with every reason. */
export function Picker({ slot, title, chosen, candidates, onPick, onClose }: {
  slot: Slot; title: string; chosen: Chosen; candidates: Part[]; onPick(part: Part): void; onClose(): void
}) {
  const { t, money, message } = useI18n()
  const [results, setResults] = useState<Results | 'failed'>()
  const [search, setSearch] = useState('')
  const [cheapFirst, setCheapFirst] = useState(true)

  // The dialog stays open over the page, so the build cannot change while it is shown
  useEffect(() => {
    let current = true
    api<Results>('POST', '/builds/check-compatibility/batch', {
      ...requestAround(chosen, slot), candidateIds: candidates.map(p => p.id),
    }).then(r => { if (current) setResults(r) }, () => { if (current) setResults('failed') })
    return () => { current = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const found = useMemo(() => {
    const words = search.toLowerCase().split(/\s+/).filter(Boolean)
    return candidates
      .filter(p => words.every(w => `${p.brand} ${p.name}`.toLowerCase().includes(w)))
      .sort((a, b) => ((a.price ?? Infinity) - (b.price ?? Infinity)) * (cheapFirst ? 1 : -1))
  }, [candidates, search, cheapFirst])

  const reasons = (p: Part) => results && results !== 'failed' ? results[p.id]?.errors ?? [] : []
  const fitting = found.filter(p => reasons(p).length === 0)
  const others = found.filter(p => reasons(p).length > 0)

  return (
    <Dialog title={title} onClose={onClose} wide>
      <div className="picker-tools">
        <input type="search" value={search} onChange={e => setSearch(e.target.value)} autoFocus
          placeholder={t('picker.search')} aria-label={t('picker.search')} />
        <Select label={t('picker.sort')} hideLabel value={String(cheapFirst)} onChange={v => setCheapFirst(v === 'true')}
          options={[{ value: 'true', text: t('picker.cheap') }, { value: 'false', text: t('picker.dear') }]} />
      </div>
      <div className="picker-list">
        {!results ? <p className="loading" role="status"><i className="spinner" />{t('picker.checking')}</p> : (
          <>
            {results === 'failed' && <p className="notice">{t('picker.uncheck')}</p>}
            {found.length === 0 && <p>{t('picker.nothing')}</p>}
            {fitting.length === 0 && others.length > 0 && <p>{t('picker.noneFit')}</p>}
            <ul>
              {fitting.map(p => (
                <li key={p.id}>
                  <button className="option" aria-current={chosen[slot]?.id === p.id || undefined} onClick={() => onPick(p)}>
                    <PartImage part={p} />
                    <span><b>{p.name}</b><PartFacts part={p} specs={SPECS[p.type]} /></span>
                    <span className="money">{money(p.price)}</span>
                  </button>
                </li>
              ))}
            </ul>
            {others.length > 0 && (
              // The key reopens or closes the section when the search changes what is left to show
              <details key={String(fitting.length === 0)} open={fitting.length === 0}>
                <summary>{t('picker.nofit', { count: others.length })}</summary>
                <ul>
                  {others.map(p => (
                    <li key={p.id} className="option off">
                      <PartImage part={p} />
                      <span>
                        <b>{p.name}</b><PartFacts part={p} specs={SPECS[p.type]} />
                        {reasons(p).map((m, i) => <span className="reason" key={i}>{message(m)}</span>)}
                      </span>
                      <span className="money">{money(p.price)}</span>
                    </li>
                  ))}
                </ul>
              </details>
            )}
          </>
        )}
      </div>
    </Dialog>
  )
}
