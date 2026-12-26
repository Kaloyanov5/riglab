import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useI18n } from '../i18n'
import { specLabel, SPECS, TYPES, valuesOf, type Part, type PartType, type Spec } from '../parts'
import { PageHead, PartFacts, PartImage, WithParts } from '../ui'

const PAGE_SIZE = 24
const SORTS = {
  name: 'catalog.sortName', '-name': 'catalog.sortNameDesc', price: 'catalog.sortPrice', '-price': 'catalog.sortPriceDesc',
} as const

export function Catalog() {
  const { t } = useI18n()
  return (
    <main>
      <PageHead title={t('catalog.title')} lead={t('catalog.lead')} />
      <div className="wrap band">
        <WithParts>{parts => <List parts={parts} />}</WithParts>
      </div>
    </main>
  )
}

/** All choices live in the address, so the back button and shared links keep them. */
function List({ parts }: { parts: Part[] }) {
  const { t, has, money } = useI18n()
  const [params, setParams] = useSearchParams()
  const get = (key: string) => params.get(key) ?? ''
  const type = TYPES.find(x => x === get('type'))
  const sort = get('sort') in SORTS ? get('sort') : 'name'

  function set(changes: Record<string, string>) {
    setParams(old => {
      const next = new URLSearchParams(old)
      next.delete('page')
      for (const [key, value] of Object.entries(changes)) {
        if (value) next.set(key, value)
        else next.delete(key)
      }
      return next
    }, { replace: true })
  }
  /** Filters belong to one category, so changing it drops them. */
  const setType = (next: PartType | '') =>
    setParams({ ...(next && { type: next }), ...(get('q') && { q: get('q') }), ...(get('sort') && { sort }) })

  const ofType = type ? parts.filter(p => p.type === type) : parts
  const specs = type ? SPECS[type].filter(s => s.filter) : []
  const found = ofType
    .filter(p => matches(p, params, specs))
    .sort((a, b) => {
      const order = sort.endsWith('name') ? a.name.localeCompare(b.name, 'en', { numeric: true })
        : (a.price ?? Infinity) - (b.price ?? Infinity)
      return sort.startsWith('-') ? -order : order
    })
  const pages = Math.max(1, Math.ceil(found.length / PAGE_SIZE))
  const page = Math.min(pages, Math.max(1, Math.floor(Number(get('page'))) || 1))
  const filtered = [...params.keys()].some(k => !['type', 'sort', 'page'].includes(k))

  return (
    <div className="catalog">
      <aside aria-label={t('catalog.filters')}>
        <label className="field">
          {t('catalog.category')}
          <select value={type ?? ''} onChange={e => setType(e.target.value as PartType | '')}>
            <option value="">{t('common.all')}</option>
            {TYPES.map(x => <option key={x} value={x}>{t(`types.${x}`)}</option>)}
          </select>
        </label>
        <TextFilter label={t('catalog.search')} type="search" value={get('q')} onChange={q => set({ q })} />
        <div className="pair">
          <TextFilter label={t('catalog.from')} type="number" value={get('min')} onChange={min => set({ min })} />
          <TextFilter label={t('catalog.to')} type="number" value={get('max')} onChange={max => set({ max })} />
        </div>
        <label className="field">
          {t('catalog.brand')}
          <select value={get('brand')} onChange={e => set({ brand: e.target.value })}>
            <option value="">{t('common.all')}</option>
            {[...new Set(ofType.map(p => p.brand))].sort().map(b => <option key={b}>{b}</option>)}
          </select>
        </label>
        {specs.map(spec => {
          const values = [...new Set(ofType.flatMap(p => valuesOf(p.details?.[spec.key])))]
            .sort((a, b) => a.localeCompare(b, 'en', { numeric: true }))
          const text = (v: string) => spec.kind === 'yesno' ? t(v === 'true' ? 'common.yes' : 'common.no')
            : has(`value.${v}`) ? t(`value.${v}` as never) : spec.unit ? `${v} ${spec.unit}` : v
          return (
            <label className="field" key={spec.key}>
              {spec.filter === 'min' ? t('catalog.atLeast', { spec: t(specLabel(spec.key)) }) : t(specLabel(spec.key))}
              <select value={get(spec.key)} onChange={e => set({ [spec.key]: e.target.value })}>
                <option value="">{t('catalog.any')}</option>
                {values.map(v => <option key={v} value={v}>{text(v)}</option>)}
              </select>
            </label>
          )
        })}
        {filtered && <button className="link" onClick={() => setParams({ ...(type && { type }), ...(get('sort') && { sort }) })}>{t('catalog.reset')}</button>}
      </aside>

      <section>
        <div className="list-head">
          <p role="status">{t('catalog.found', { count: found.length })}</p>
          <select value={sort} onChange={e => set({ sort: e.target.value })} aria-label={t('catalog.sort')}>
            {Object.entries(SORTS).map(([key, text]) => <option key={key} value={key}>{t(text)}</option>)}
          </select>
        </div>
        {found.length === 0 && <p>{t('catalog.empty')}</p>}
        <ul className="parts">
          {found.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE).map(p => (
            <li key={p.id}>
              <PartImage part={p} />
              <div>
                <Link className="part-link" to={`/catalog/${p.id}`}>{p.name}</Link>
                <PartFacts part={p} specs={SPECS[p.type]} />
              </div>
              <div className="part-foot">
                <span className="money">{money(p.price)}</span>
                <Link className="link" to={`/compare?a=${p.id}`} aria-label={`${t('catalog.compare')}: ${p.name}`}>{t('catalog.compare')}</Link>
              </div>
            </li>
          ))}
        </ul>
        {pages > 1 && <Pages page={page} pages={pages} onPage={n => {
          setParams(old => { const next = new URLSearchParams(old); next.set('page', String(n)); return next })
          window.scrollTo(0, 0)
        }} />}
      </section>
    </div>
  )
}

function matches(p: Part, params: URLSearchParams, specs: Spec[]) {
  const get = (key: string) => params.get(key) ?? ''
  const words = get('q').toLowerCase().split(/\s+/).filter(Boolean)
  if (!words.every(w => `${p.brand} ${p.name}`.toLowerCase().includes(w))) return false
  if (get('brand') && p.brand !== get('brand')) return false
  if (get('min') && !(p.price !== null && p.price >= Number(get('min')))) return false
  if (get('max') && !(p.price !== null && p.price <= Number(get('max')))) return false
  return specs.every(spec => {
    const wanted = get(spec.key)
    if (!wanted) return true
    const value = p.details?.[spec.key]
    return spec.filter === 'min' ? Number(value) >= Number(wanted) : valuesOf(value).includes(wanted)
  })
}

/** Shows what is typed at once, but filters only after a short pause. */
function TextFilter({ label, type, value, onChange }: {
  label: string; type: 'search' | 'number'; value: string; onChange(value: string): void
}) {
  const [text, setText] = useState(value)
  useEffect(() => { setText(value) }, [value])
  useEffect(() => {
    if (text === value) return
    const timer = setTimeout(() => onChange(text), 250)
    return () => clearTimeout(timer)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [text])
  return (
    <label className="field">
      {label}
      <input type={type} min={0} value={text} onChange={e => setText(e.target.value)} />
    </label>
  )
}

export function Pages({ page, pages, onPage }: { page: number; pages: number; onPage(page: number): void }) {
  const { t } = useI18n()
  return (
    <nav className="pages" aria-label={t('catalog.pages')}>
      <button disabled={page === 1} onClick={() => onPage(page - 1)}>{t('catalog.prev')}</button>
      {Array.from({ length: pages }, (_, i) => i + 1).map(n => (
        <button key={n} aria-current={n === page ? 'page' : undefined} aria-label={t('catalog.page', { page: n })}
          onClick={() => onPage(n)}>{n}</button>
      ))}
      <button disabled={page === pages} onClick={() => onPage(page + 1)}>{t('catalog.next')}</button>
    </nav>
  )
}
