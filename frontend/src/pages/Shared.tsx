import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api'
import { hasStoredBuild, storeBuild } from '../build'
import { useI18n } from '../i18n'
import type { Part } from '../parts'
import { Performance } from '../Performance'
import { idsOf, partRows, type BuildParts } from '../savedBuild'
import { Confirm, Loading, PageHead, Problem } from '../ui'

export function Shared() {
  const { t } = useI18n()
  const { token } = useParams()
  const [build, setBuild] = useState<BuildParts>()
  const [error, setError] = useState<unknown>()
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let current = true
    setBuild(undefined)
    setError(undefined)
    api<BuildParts>('GET', `/shared/${encodeURIComponent(token!)}`)
      .then(b => { if (current) setBuild(b) }, e => { if (current) setError(e) })
    return () => { current = false }
  }, [token, attempt])

  if (build) return <SharedBuild build={build} />
  const gone = (error as { status?: number })?.status === 404
  return (
    <main>
      <PageHead title={t('shared.title')} />
      <div className="wrap band">
        {error === undefined ? <Loading /> : <Problem error={error} retry={gone ? undefined : () => setAttempt(n => n + 1)} />}
        {gone && <p className="after-notice"><Link className="btn" to="/">{t('shared.own')}</Link></p>}
      </div>
    </main>
  )
}

function SharedBuild({ build }: { build: BuildParts }) {
  const { t, money } = useI18n()
  const navigate = useNavigate()
  const [replacing, setReplacing] = useState(false)
  const ids = idsOf(build)
  const parts = partRows(build).flatMap(([type, list]) => grouped(list).map(([part, count]) => ({ type, part, count })))
  // Added up here, so that it always matches the prices in the list
  const total = parts.reduce((sum, { part, count }) => sum + Math.round((part.price ?? 0) * 100) * count, 0) / 100

  function copy() {
    storeBuild(ids, build.name)
    navigate('/configurator')
  }

  return (
    <main className="shared">
      <PageHead title={build.name} lead={t('shared.lead')}>
        <div className="row">
          <button className="btn" onClick={() => hasStoredBuild([ids]) ? setReplacing(true) : copy()}>{t('shared.copy')}</button>
          <button className="btn ghost" onClick={() => window.print()}>{t('shared.print')}</button>
        </div>
      </PageHead>
      <div className="wrap band">
        <table className="part-list">
          <thead>
            <tr><th>{t('shared.kind')}</th><th>{t('shared.part')}</th><th>{t('common.price')}</th></tr>
          </thead>
          <tbody>
            {parts.map(({ type, part, count }) => (
              <tr key={part.id}>
                <td>{t(`type.${type}`)}</td>
                <td>{count > 1 && `${count} × `}<Link to={`/catalog/${part.id}`}>{part.name}</Link><span className="facts">{part.brand}</span></td>
                <td className="money">{part.price === null ? t('common.noPrice') : money(Math.round(part.price * 100) * count / 100)}</td>
              </tr>
            ))}
          </tbody>
          <tfoot>
            <tr><th colSpan={2}>{t('config.total')}</th><td className="money">{money(total)}</td></tr>
          </tfoot>
        </table>
        <p className="hint">{t('builds.power', { draw: build.totalPowerConsumption })}. {t('shared.prices')}</p>
        {build.cpu && build.gpu && <Performance cpu={build.cpu} gpu={build.gpu} />}
      </div>
      {replacing && (
        <Confirm text={t('results.replaceAsk')} yes={t('results.replaceYes')} onClose={() => setReplacing(false)} onYes={copy} />
      )}
    </main>
  )
}

/** The same part several times becomes one line. */
function grouped(parts: Part[]): [Part, number][] {
  const unlike = parts.filter((p, i) => parts.findIndex(q => q.id === p.id) === i)
  return unlike.map(p => [p, parts.filter(q => q.id === p.id).length])
}
