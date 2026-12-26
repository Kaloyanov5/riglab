import { useEffect } from 'react'
import { Link, NavLink, Route, Routes, useLocation, useNavigate } from 'react-router'
import { api } from './api'
import { useData } from './data'
import { useI18n, type Lang } from './i18n'
import { Admin } from './pages/Admin'
import { Builds } from './pages/Builds'
import { Catalog } from './pages/Catalog'
import { Compare } from './pages/Compare'
import { Configurator } from './pages/Configurator'
import { Credits, NotFound, Privacy } from './pages/Info'
import { Home } from './pages/Home'
import { Login } from './pages/Login'
import { PartPage } from './pages/PartPage'
import { Results } from './pages/Results'
import { Shared } from './pages/Shared'
import { useToast } from './ui'

export function App() {
  const { pathname } = useLocation()
  // Braces matter: newer browsers return a promise here, which React would take for a cleanup
  useEffect(() => { window.scrollTo(0, 0) }, [pathname])

  return (
    <>
      <Header />
      <Routes>
        {/* Keep this list the same as in PageController.java */}
        <Route path="/" element={<Home />} />
        <Route path="/results" element={<Results />} />
        <Route path="/configurator" element={<Configurator />} />
        <Route path="/catalog" element={<Catalog />} />
        <Route path="/catalog/:id" element={<PartPage />} />
        <Route path="/compare" element={<Compare />} />
        <Route path="/login" element={<Login />} />
        <Route path="/builds" element={<Builds />} />
        <Route path="/shared/:token" element={<Shared />} />
        <Route path="/admin" element={<Admin />} />
        <Route path="/privacy" element={<Privacy />} />
        <Route path="/credits" element={<Credits />} />
        <Route path="*" element={<NotFound />} />
      </Routes>
      <Footer />
    </>
  )
}

function Header() {
  const { t, lang, setLang, problems } = useI18n()
  const { user, setUser } = useData()
  const toast = useToast()
  const navigate = useNavigate()

  async function logout() {
    try {
      await api('POST', '/auth/logout')
      setUser(null)
      navigate('/')
    } catch (error) {
      toast(problems(error)[0], true)
    }
  }

  return (
    <header>
      <div className="wrap">
        <Link className="logo" to="/">
          <svg viewBox="0 0 76 92" aria-hidden="true">
            <path d="M38 44L3 24 38 4l35 20z" fill="#f97316" />
            <path d="M0 70l35 20V50L0 30z" fill="#a5a7ff" />
            <path d="M76 70L41 90V50l35-20z" fill="#7a72f5" />
          </svg>
          RigLab
        </Link>
        <nav aria-label={t('nav.main')}>
          <NavLink to="/configurator">{t('nav.configurator')}</NavLink>
          <NavLink to="/catalog">{t('nav.catalog')}</NavLink>
          <NavLink to="/compare">{t('nav.compare')}</NavLink>
          {user && <NavLink to="/builds">{t('nav.builds')}</NavLink>}
          {user?.role === 'ADMIN' && <NavLink to="/admin">{t('nav.admin')}</NavLink>}
        </nav>
        <div className="lang" role="group" aria-label={t('nav.language')}>
          {(['bg', 'en'] as Lang[]).map(l => (
            <button key={l} lang={l} aria-pressed={lang === l} onClick={() => setLang(l)}
              aria-label={l === 'bg' ? 'Български' : 'English'}>{l.toUpperCase()}</button>
          ))}
        </div>
        {user === null && <NavLink to="/login">{t('nav.login')}</NavLink>}
        {user && (
          <span className="who">
            <b>{user.username}</b>
            <button className="link" onClick={logout}>{t('nav.logout')}</button>
          </span>
        )}
      </div>
    </header>
  )
}

function Footer() {
  const { t } = useI18n()
  return (
    <footer>
      <div className="wrap">
        <span>{t('footer.project')}</span>
        <Link to="/privacy">{t('footer.privacy')}</Link>
        <Link to="/credits">{t('footer.credits')}</Link>
      </div>
    </footer>
  )
}
