import { useEffect, useState } from 'react'
import { lastAsk, playsGames, RESOLUTIONS } from './advisor'
import { api, type Message } from './api'
import { buildRequest, type BuildIds, type Chosen } from './build'
import { useI18n } from './i18n'
import type { PartType } from './parts'
import { useToast } from './ui'

interface Change { type: PartType; from: string | null; fromCount: number; to: string; toCount: number }
interface Suggestion {
  changes: Change[]
  parts: BuildIds
  priceChange: number | null
  fps: { before: number; after: number } | null
  percent: number | null
  solves: Message[]
  fitsAfter: boolean
}

/** Asks for swaps after every change. Undefined while waiting. */
export function useSuggestions(chosen: Chosen) {
  // What the advisor was last asked for says what "faster" means here
  const [ask] = useState(lastAsk)
  const [found, setFound] = useState<Suggestion[] | 'failed'>()
  const build = JSON.stringify(buildRequest(chosen, ''))
  const enough = Object.keys(chosen).length > 1
  useEffect(() => {
    setFound(undefined)
    if (!enough) return
    let current = true
    const { use, resolution, games, target } = ask
    api<Suggestion[]>('POST', '/recommendations/swaps', { build: JSON.parse(build), use, resolution, games, target })
      .then(s => { if (current) setFound(s) }, () => { if (current) setFound('failed') })
    return () => { current = false }
  }, [build, enough, ask])
  return { ask, found }
}

export function Suggestions({ suggestions: { ask, found }, fixing, chosen, onApply }: {
  suggestions: ReturnType<typeof useSuggestions>; fixing: boolean; chosen: Chosen; onApply(parts: BuildIds): void
}) {
  const { t, money, message } = useI18n()
  const toast = useToast()
  const canCompare = chosen.cpu && (chosen.gpu || !playsGames(ask.use))
  if (!found || (found.length === 0 && (fixing || !canCompare))) return null

  const about = !playsGames(ask.use) ? t(`use.${ask.use}`)
    : t(ask.games.length ? 'suggest.aboutGames' : 'results.about', {
        use: t(`use.${ask.use}`), target: ask.target, resolution: RESOLUTIONS.find(([key]) => key === ask.resolution)![1],
      })
  const part = (name: string, count: number) => count > 1 ? `${count} × ${name}` : name

  const price = (change: number | null) => change === null ? null
    : change === 0 ? t('suggest.samePrice')
    : t(change < 0 ? 'suggest.cheaper' : 'suggest.dearer', { amount: money(Math.abs(change)) })

  function speed({ fps, percent }: Suggestion) {
    if (fps) {
      return fps.before === fps.after ? t('suggest.sameSpeed') : t('suggest.fps', { ...fps })
    }
    if (percent === null) return null
    return percent === 0 ? t('suggest.sameSpeed')
      : t(percent > 0 ? 'suggest.faster' : 'suggest.slower', { percent: Math.abs(percent) })
  }

  return (
    <section className="suggestions" aria-labelledby="suggest-title">
      <h2 id="suggest-title">{t(fixing ? 'suggest.fix' : 'suggest.better')}</h2>
      {!fixing && <p className="facts">{about}</p>}
      {found === 'failed' ? <p>{t('suggest.failed')}</p> : found.length === 0 ? <p>{t('suggest.none')}</p> : (
        <ul>
          {found.map(s => {
            const names = s.changes.map(c => part(c.to, c.toCount)).join(', ')
            const effects = [speed(s), price(s.priceChange)].filter(text => text !== null)
            // The rest of the solved problems are already listed above
            const solved = s.solves.filter(m => !s.fitsAfter || m.code === 'NO_DISPLAY_OUTPUT')
            return (
              <li key={JSON.stringify(s.parts)}>
                {s.changes.map(c => (
                  <p key={c.type}>
                    <span className="facts">{t(`type.${c.type}`)}</span>
                    {c.from && <>{part(c.from, c.fromCount)} → </>}<b>{part(c.to, c.toCount)}</b>
                  </p>
                ))}
                {solved.length > 0 && <p className="facts">{t('suggest.solves', { problems: [...new Set(solved.map(message))].join(' ') })}</p>}
                <div>
                  <span>{effects.map(text => <span key={text}>{text}</span>)}</span>
                  <button className="btn small ghost" aria-label={`${t('suggest.apply')}: ${names}`}
                    onClick={() => { onApply(s.parts); toast(t('suggest.applied', { parts: names })) }}>{t('suggest.apply')}</button>
                </div>
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}
