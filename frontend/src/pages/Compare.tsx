import { Check } from 'lucide-react'
import { Link, useSearchParams } from 'react-router'
import { useI18n } from '../i18n'
import { specLabel, SPECS, TYPES, type Part, type PartType } from '../parts'
import { PageHead, PartImage, useSpecText, WithParts } from '../ui'

export function Compare() {
  const { t } = useI18n()
  return (
    <main>
      <PageHead title={t('compare.title')} lead={t('compare.lead')} />
      <div className="wrap band">
        <WithParts>{parts => <Comparison parts={parts} />}</WithParts>
      </div>
    </main>
  )
}

function Comparison({ parts }: { parts: Part[] }) {
  const { t, money } = useI18n()
  const [params, setParams] = useSearchParams()
  const a = parts.find(p => p.id === Number(params.get('a')))
  const type = a?.type ?? TYPES.find(x => x === params.get('type')) ?? 'CPU'
  const b = parts.find(p => p.id === Number(params.get('b')) && p.type === type)
  const options = parts.filter(p => p.type === type).sort((x, y) => (x.price ?? 0) - (y.price ?? 0))

  const choose = (first: Part | undefined, second: Part | undefined) =>
    setParams({ type, ...(first && { a: String(first.id) }), ...(second && { b: String(second.id) }) }, { replace: true })

  const select = (label: string, value: Part | undefined, other: Part | undefined, onChange: (p?: Part) => void) => (
    <label className="field">
      {label}
      <select value={value?.id ?? ''} onChange={e => onChange(options.find(p => p.id === Number(e.target.value)))}>
        <option value="">{t('compare.choose')}</option>
        {options.filter(p => p !== other).map(p => <option key={p.id} value={p.id}>{p.brand} {p.name}, {money(p.price)}</option>)}
      </select>
    </label>
  )

  return (
    <>
      <div className="compare-tools">
        <label className="field">
          {t('compare.type')}
          <select value={type} onChange={e => setParams({ type: e.target.value as PartType }, { replace: true })}>
            {TYPES.map(x => <option key={x} value={x}>{t(`types.${x}`)}</option>)}
          </select>
        </label>
        {select(t('compare.first'), a, b, p => choose(p, b))}
        {select(t('compare.second'), b, a, p => choose(a, p))}
      </div>
      {a && b ? <Table a={a} b={b} /> : <p className="hint">{t('compare.pickTwo')}</p>}
    </>
  )
}

function Table({ a, b }: { a: Part; b: Part }) {
  const { t, money } = useI18n()
  const text = useSpecText()
  const watts = (p: Part) => p.powerConsumption ? `${p.powerConsumption} W` : t('common.none')

  const rows = [
    { label: t('common.price'), a: money(a.price), b: money(b.price), wins: winner(a.price, b.price, 'low') },
    ...(a.type === 'PSU' || (!a.powerConsumption && !b.powerConsumption) ? [] : [
      { label: t('spec.power'), a: watts(a), b: watts(b), wins: winner(a.powerConsumption, b.powerConsumption, 'low') },
    ]),
    ...SPECS[a.type].flatMap(spec => {
      const [left, right] = [text(a, spec), text(b, spec)]
      if (left === null && right === null) return []
      return {
        label: t(specLabel(spec.key)), a: left ?? t('common.none'), b: right ?? t('common.none'),
        wins: winner(a.details?.[spec.key], b.details?.[spec.key], spec.better),
      }
    }),
  ]
  const cell = (value: string, wins: boolean) =>
    <td className={wins ? 'wins' : ''}>{value}{wins && <span><Check aria-hidden="true" />{t('compare.better')}</span>}</td>

  return (
    <table className="compare">
      <thead>
        <tr>
          <th scope="col">{t('compare.spec')}</th>
          {[a, b].map(p => (
            <th scope="col" key={p.id}>
              <PartImage part={p} />
              <Link to={`/catalog/${p.id}`}>{p.name}</Link>
              <span>{p.brand}</span>
            </th>
          ))}
        </tr>
      </thead>
      <tbody>
        {rows.map(row => (
          <tr key={row.label}>
            <th scope="row">{row.label}</th>
            {cell(row.a, row.wins === 'a')}
            {cell(row.b, row.wins === 'b')}
          </tr>
        ))}
      </tbody>
    </table>
  )
}

function winner(a: unknown, b: unknown, better?: 'high' | 'low') {
  if (!better || typeof a !== 'number' || typeof b !== 'number' || a === b) return null
  return a > b === (better === 'high') ? 'a' : 'b'
}
