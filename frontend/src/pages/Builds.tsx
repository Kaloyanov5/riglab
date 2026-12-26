import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router'
import { api } from '../api'
import { useData } from '../data'
import { useI18n } from '../i18n'
import type { Part, PartType } from '../parts'
import { Confirm, Loading, PageHead, Problem, useToast } from '../ui'

interface Build {
  id: number
  name: string
  cpu: Part | null
  gpu: Part | null
  motherboard: Part | null
  ramSticks: Part[]
  storageDevices: Part[]
  psu: Part | null
  pcCase: Part | null
  coolers: Part[]
  totalPrice: number | null
  totalPowerConsumption: number
}

export function Builds() {
  const { t, money, problems } = useI18n()
  const { user } = useData()
  const toast = useToast()
  const [builds, setBuilds] = useState<Build[]>()
  const [error, setError] = useState<unknown>()
  const [deleting, setDeleting] = useState<Build>()

  const load = useCallback(() => {
    setError(undefined)
    api<Build[]>('GET', '/builds/me').then(setBuilds, setError)
  }, [])
  useEffect(() => { if (user) load() }, [user, load])

  if (user === null) return <Navigate to="/login?next=/builds" replace />

  async function remove(build: Build) {
    setDeleting(undefined)
    try {
      await api('DELETE', `/builds/${build.id}`)
      setBuilds(old => old?.filter(b => b !== build))
      toast(t('builds.deleted'))
    } catch (e) {
      toast(problems(e)[0], true)
    }
  }

  return (
    <main>
      <PageHead title={t('builds.title')} lead={t('builds.lead')}>
        <Link className="btn" to="/configurator">{t('builds.new')}</Link>
      </PageHead>
      <div className="wrap band">
        {error !== undefined ? <Problem error={error} retry={load} /> : !builds ? <Loading /> : builds.length === 0 && <p>{t('builds.empty')}</p>}
        {builds?.map(b => (
          <article className="build" key={b.id}>
            <div className="build-head">
              <div>
                <h2>{b.name}</h2>
                <p>{t('builds.power', { draw: b.totalPowerConsumption })}</p>
              </div>
              <span className="price">{money(b.totalPrice)}</span>
            </div>
            <dl className="specs">
              {rows(b).map(([type, parts]) => (
                <div key={type}>
                  <dt>{t(`type.${type}`)}</dt>
                  <dd>{parts.length === 0 ? t('common.none') : parts.map((p, i) => (
                    <Link key={i} to={`/catalog/${p.id}`}>{p.name}</Link>
                  ))}</dd>
                </div>
              ))}
            </dl>
            <button className="link danger" onClick={() => setDeleting(b)} aria-label={`${t('common.delete')}: ${b.name}`}>{t('common.delete')}</button>
          </article>
        ))}
      </div>
      {deleting && (
        <Confirm text={t('builds.deleteAsk', { name: deleting.name })} yes={t('common.delete')}
          onYes={() => remove(deleting)} onClose={() => setDeleting(undefined)} />
      )}
    </main>
  )
}

const rows = (b: Build): [PartType, Part[]][] => [
  ['CPU', b.cpu], ['GPU', b.gpu], ['MOTHERBOARD', b.motherboard], ['RAM', b.ramSticks],
  ['STORAGE', b.storageDevices], ['PSU', b.psu], ['CASE', b.pcCase], ['COOLER', b.coolers],
].map(([type, parts]) => [type as PartType, ([] as (Part | null)[]).concat(parts as Part).filter(p => p !== null)])
