import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { toQuery, type Example } from '../advisor'
import { AdvisorForm } from '../AdvisorForm'
import { api } from '../api'
import { useData } from '../data'
import { useI18n } from '../i18n'
import { TYPES } from '../parts'
import { PcDrawing } from '../PcDrawing'

export function Home() {
  const { t } = useI18n()
  const { parts } = useData()
  useEffect(() => { document.title = 'RigLab' }, [])

  return (
    <main>
      <div className="head hero">
        <div className="wrap">
          <div>
            <h1>{t('home.title1')}<br />{t('home.title2')}</h1>
            <p>{t('home.lead')}</p>
            <Link className="btn ghost" to="/configurator">{t('home.start')}</Link>
          </div>
          <PcDrawing label={t('home.drawing')} />
        </div>
      </div>

      <div className="wrap advisor-place"><AdvisorForm /></div>

      <section className="wrap band">
        <h2>{t('home.how')}</h2>
        <div className="how">
          <div>
            <svg viewBox="0 0 150 96" aria-hidden="true">
              {[52, 30, 8, 38, 60].map((y, i) => (
                <rect key={i} x={i * 30} y={y} width="22" height={96 - y} fill={i === 2 ? 'var(--orange)' : 'var(--indigo)'} opacity={i === 2 ? 1 : 0.55} />
              ))}
            </svg>
            <h3>{t('home.how1')}</h3>
            <p>{t('home.how1text')}</p>
          </div>
          <div>
            <svg viewBox="0 0 150 96" aria-hidden="true">
              <path d="M4 8h64v26a14 14 0 0 1 0 28v26H4z" fill="var(--indigo)" />
              <path d="M82 8h64v80H82V62a14 14 0 0 0 0-28z" fill="var(--orange)" />
            </svg>
            <h3>{t('home.how2')}</h3>
            <p>{t('home.how2text')}</p>
          </div>
          <div>
            <svg viewBox="0 0 150 96" aria-hidden="true">
              <rect y="8" width="150" height="18" fill="var(--indigo)" opacity=".35" />
              <rect y="40" width="112" height="18" fill="var(--indigo)" opacity=".6" />
              <rect y="72" width="136" height="18" fill="var(--indigo)" />
              <path d="M118 0v96" stroke="var(--orange)" strokeWidth="5" />
            </svg>
            <h3>{t('home.how3')}</h3>
            <p>{t('home.how3text')}</p>
          </div>
        </div>
      </section>

      <Examples />

      <section className="band">
        <div className="wrap">
          <h2>{t('home.categories')}</h2>
          <ul className="categories">
            {TYPES.map(type => (
              <li key={type}>
                <Link to={`/catalog?type=${type}`}>
                  <img src={`/images/categories/${type.toLowerCase()}.svg`} alt="" />
                  <b>{t(`types.${type}`)}</b>
                  {parts && <span>{t('home.count', { count: parts.filter(p => p.type === type).length })}</span>}
                </Link>
              </li>
            ))}
          </ul>
        </div>
      </section>
    </main>
  )
}

/** Three finished answers. If they cannot be loaded, the page does without them. */
function Examples() {
  const { t, money, list } = useI18n()
  const { parts } = useData()
  const [examples, setExamples] = useState<Example[]>([])
  useEffect(() => { api<Example[]>('GET', '/recommendations/examples').then(setExamples, () => {}) }, [])
  if (!parts || examples.length === 0) return null

  return (
    <section className="tint band">
      <div className="wrap">
        <h2>{t('home.examples')}</h2>
        <ul className="examples">
          {examples.map(({ request, build }) => {
            const { cpuId, gpuId, ramIds, storageIds } = build.parts
            const find = (id?: number | null) => parts.find(p => p.id === id)
            const ram = (ramIds ?? []).reduce((sum, id) => sum + Number(find(id)?.details?.capacityGb ?? 0), 0)
            const title = t(`example.${request.use}`)
            return (
              <li key={request.use}>
                <h3>{title}</h3>
                <p className="hint">{list([
                  find(cpuId)?.name ?? '', find(gpuId)?.name ?? t('results.integrated'), t('home.ram', { ram }), find(storageIds?.[0])?.name ?? '',
                ].filter(Boolean))}</p>
                <span className="price">{money(build.price)}</span>
                <Link className="btn ghost" to={`/results?${toQuery(request)}`} aria-label={`${t('home.view')}: ${title}`}>{t('home.view')}</Link>
              </li>
            )
          })}
        </ul>
      </div>
    </section>
  )
}
