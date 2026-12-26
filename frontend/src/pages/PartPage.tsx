import { Link, useParams } from 'react-router'
import { useI18n } from '../i18n'
import { specLabel, SPECS, type Part } from '../parts'
import { PageHead, PartImage, useSpecText, WithParts } from '../ui'
import { NotFound } from './Info'

export function PartPage() {
  const id = Number(useParams().id)
  return (
    <WithParts>
      {parts => {
        const part = parts.find(p => p.id === id)
        return part ? <Details part={part} /> : <NotFound />
      }}
    </WithParts>
  )
}

function Details({ part }: { part: Part }) {
  const { t, money } = useI18n()
  const text = useSpecText()
  // A power supply's number is what it gives, which is already listed as its wattage
  const power = part.type !== 'PSU' && part.powerConsumption ? `${part.powerConsumption} W` : null
  return (
    <main>
      <PageHead title={part.name} lead={`${t(`type.${part.type}`)}, ${part.brand}`} />
      <div className="wrap band part-page">
        <div className="photo"><PartImage part={part} /></div>
        <div>
          <p className="price">{money(part.price)}</p>
          <div className="row">
            <Link className="btn" to={`/compare?a=${part.id}`}>{t('part.compare')}</Link>
            <Link className="btn ghost" to={`/catalog?type=${part.type}`}>{t('part.back')}</Link>
          </div>
          <h2>{t('part.specs')}</h2>
          <dl className="specs">
            {SPECS[part.type].map(spec => {
              const value = text(part, spec)
              return value !== null && <div key={spec.key}><dt>{t(specLabel(spec.key))}</dt><dd>{value}</dd></div>
            })}
            {power && <div><dt>{t('spec.power')}</dt><dd>{power}</dd></div>}
          </dl>
        </div>
      </div>
    </main>
  )
}
