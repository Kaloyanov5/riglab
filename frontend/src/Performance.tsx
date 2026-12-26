import { useEffect, useState } from 'react'
import { lastAsk, playsGames, RESOLUTIONS } from './advisor'
import { api } from './api'
import { useI18n } from './i18n'
import type { Part } from './parts'
import { Loading, Problem } from './ui'

export type Resolution = 'FHD' | 'QHD' | 'UHD'
export type Limit = 'CPU' | 'GPU' | 'BALANCED' | 'GAME'
interface Report {
  games: { id: string; name: string; quality: string; estimates: Record<Resolution, { fps: number; limitedBy: Limit }> }[]
  overall: Record<Resolution, Exclude<Limit, 'GAME'>>
}

/** Rounded, so an estimate does not look like a measurement. */
export const rounded = (fps: number) => fps < 60 ? fps : Math.round(fps / 5) * 5

export function Performance({ cpu, gpu }: { cpu?: Part; gpu?: Part }) {
  const { t } = useI18n()
  // The games and resolution chosen in the advisor carry over
  const [ask] = useState(lastAsk)
  const picks = playsGames(ask.use) ? ask.games : []
  const [resolution, setResolution] = useState<Resolution>(ask.resolution)
  const [onlyPicks, setOnlyPicks] = useState(picks.length > 0)
  const [report, setReport] = useState<Report>()
  const [error, setError] = useState<unknown>()
  const [attempt, setAttempt] = useState(0)
  const ids = cpu && gpu ? `cpuId=${cpu.id}&gpuId=${gpu.id}${onlyPicks ? `&games=${picks.map(encodeURIComponent).join()}` : ''}` : null

  useEffect(() => {
    setReport(undefined)
    setError(undefined)
    if (!ids) return
    let current = true
    api<Report>('GET', `/performance?${ids}`)
      .then(r => { if (current) setReport(r) }, e => { if (current) setError(e) })
    return () => { current = false }
  }, [ids, attempt])

  const ready = report && report.games.length > 0
  return (
    <section className="perf" aria-labelledby="perf-title">
      <div className="perf-head">
        <h2 id="perf-title">{t('perf.title')}</h2>
        {ready && (
          <div className="segments" role="group" aria-label={t('perf.resolution')}>
            {RESOLUTIONS.map(([key, name]) => (
              <button key={key} aria-pressed={resolution === key} onClick={() => setResolution(key)}>{name}</button>
            ))}
          </div>
        )}
      </div>
      {!ids ? <p className="hint">{t('perf.pick')}</p>
        : error !== undefined ? <Problem error={error} retry={() => setAttempt(n => n + 1)} />
        : !report ? <Loading />
        : !ready && <p className="hint">{t('perf.none')}</p>}
      {ready && (
        <>
          <p aria-live="polite">{t(`perf.overall.${report.overall[resolution]}`)}</p>
          <ul className="games">
            {report.games.map(game => {
              const { fps, limitedBy } = game.estimates[resolution]
              return (
                <li key={game.id}>
                  <div><b>{game.name}</b><span className="facts">{t('perf.quality', { quality: game.quality })}</span></div>
                  <div className="fps">
                    <b>{t('perf.approx', { fps: rounded(fps) })}</b> FPS
                    {/* The graphics card being the limit is normal, so only the unusual cases are marked */}
                    {(limitedBy === 'CPU' || limitedBy === 'GAME') && <div>{t(`perf.${limitedBy}`)}</div>}
                  </div>
                </li>
              )
            })}
          </ul>
          {picks.length > 0 && (
            <button className="link" onClick={() => setOnlyPicks(only => !only)}>{t(onlyPicks ? 'perf.all' : 'perf.picks')}</button>
          )}
          <HowWeCalculate />
        </>
      )}
    </section>
  )
}

export function HowWeCalculate() {
  const { t } = useI18n()
  return (
    <details>
      <summary>{t('perf.how')}</summary>
      <p>{t('perf.how1')}</p>
      <p>{t('perf.how2')}</p>
      <p>{t('perf.how3')} <a href="https://www.notebookcheck.net/Computer-Games-on-Desktop-GPUs.1082241.0.html" rel="noreferrer">{t('perf.source')}</a> · <a href="https://en.gamegpu.com/" rel="noopener">{t('perf.source2')}</a></p>
    </details>
  )
}
