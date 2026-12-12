import { LogOut, Menu, Pill, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import PaletteCommandes from '../components/PaletteCommandes'
import RobotAssistant from '../components/RobotAssistant'
import CentreNotifications from '../features/notifications/CentreNotifications'
import Logo from '../components/Logo'
import { espaces } from '../features/espaces/liste'
import { useAuth } from '../hooks/useAuth'
import { initiales } from '../lib/format'

const outils = [
  { chemin: '/rappels-medicaments', titre: 'rap_titre', Icone: Pill },
]

export default function AppLayout() {
  const { patiente, deconnecter } = useAuth()
  const { t, i18n } = useTranslation()
  const [ouvert, setOuvert] = useState(false)
  const { pathname } = useLocation()

  useEffect(() => {
    if (patiente?.langue) i18n.changeLanguage(patiente.langue)
  }, [patiente?.langue, i18n])
  useEffect(() => setOuvert(false), [pathname])

  const nom = [patiente?.prenom, patiente?.nom].filter(Boolean).join(' ') || patiente?.email

  return (
    <div className="min-h-screen lg:flex">
      <header className="sticky top-0 z-30 flex items-center justify-between border-b border-slate-200/70 verre px-4 py-3 pt-[max(0.75rem,env(safe-area-inset-top))] lg:hidden">
        <div className="flex items-center gap-2.5"><Logo taille={32} /><span className="font-display text-xl font-bold text-slate-900">Lumina</span></div>
        <div className="flex items-center gap-1">
          <CentreNotifications />
        </div>
      </header>

      {ouvert && <div className="fixed inset-0 z-40 bg-ink/60 backdrop-blur-sm lg:hidden" onClick={() => setOuvert(false)} />}

      <aside className={`fixed inset-y-0 start-0 z-50 flex w-72 max-w-[85vw] flex-col menu-lumiere text-slate-300 transition-transform duration-200 lg:sticky lg:top-0 lg:h-screen lg:w-64 2xl:w-72 lg:shrink-0 lg:rounded-none lg:rounded-e-[1.75rem] lg:shadow-eleve lg:ring-1 lg:ring-white/10 ${
        ouvert ? '' : 'max-lg:ltr:-translate-x-full max-lg:rtl:translate-x-full'}`}>
        <div className="flex items-center justify-between px-6 pb-4 pt-6">
          <div className="flex items-center gap-3"><Logo taille={38} /><span className="font-display text-2xl font-bold tracking-tight text-white">Lumina</span></div>
          <button type="button" onClick={() => setOuvert(false)} aria-label={t('fermer')} className="text-slate-400 hover:text-white lg:hidden"><X size={22} /></button>
        </div>

        <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-2">
          {espaces.map(({ chemin, titre, Icone }) => (
            <NavLink key={chemin} to={chemin} end={chemin === '/'}
              className={({ isActive }) =>
                `group flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                  isActive ? 'nav-actif text-white' : 'text-slate-400 hover:bg-white/5 hover:text-white'}`}>
              {({ isActive }) => (
                <>
                  <Icone size={19} className={isActive ? 'text-white' : 'text-slate-500 group-hover:text-slate-300'} />
                  <span className="flex-1">{t(titre)}</span>
                  {isActive && <span className="size-1.5 rounded-full bg-abricot shadow-[0_0_10px_2px_rgba(255,186,214,.9)]" />}
                </>
              )}
            </NavLink>
          ))}
          <p className="px-3.5 pb-1 pt-5 text-[11px] font-semibold uppercase tracking-wider text-slate-500">{t('q11_outils')}</p>
          {outils.map(({ chemin, titre, Icone }) => (
            <NavLink key={chemin} to={chemin}
              className={({ isActive }) => `group flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${isActive ? 'nav-actif text-white' : 'text-slate-400 hover:bg-white/5 hover:text-white'}`}>
              <Icone size={19} className="text-slate-500 group-hover:text-slate-300" /><span className="flex-1">{t(titre)}</span>
            </NavLink>
          ))}
        </nav>

        <div className="m-3 flex items-center gap-3 rounded-2xl bg-white/[0.07] p-3 ring-1 ring-white/10">
          <span className="flex size-10 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-brand-400 to-brand-600 text-sm font-bold text-white ring-2 ring-white/20">
            {initiales(patiente?.prenom, patiente?.nom, patiente?.email)}
          </span>
          <div className="min-w-0 flex-1">
            <p className="truncate text-sm font-semibold text-white">{nom}</p>
            <p className="truncate text-xs text-slate-400">{patiente?.email}</p>
          </div>
          <button type="button" onClick={deconnecter} aria-label={t('deconnexion')} title={t('deconnexion')}
            className="flex size-9 items-center justify-center rounded-lg text-slate-400 transition hover:bg-white/10 hover:text-white">
            <LogOut size={18} className="rtl:-scale-x-100" />
          </button>
        </div>
      </aside>

      <main className="min-w-0 flex-1">
        <div className="hidden w-full items-center justify-end gap-3 px-5 pt-3 lg:flex xl:px-6">
          <PaletteCommandes />
          <CentreNotifications />
          <Link to="/parametres" className="flex items-center gap-2.5 rounded-full verre py-1 pe-4 ps-1 text-sm font-semibold text-slate-700 shadow-doux ring-1 ring-white transition hover:ring-brand-300">
            <span className="flex size-8 items-center justify-center rounded-full bg-gradient-to-br from-brand-400 to-brand-600 text-xs font-bold text-white">{initiales(patiente?.prenom, patiente?.nom, patiente?.email)}</span>
            <span className="max-w-40 truncate">{patiente?.prenom ?? nom}</span>
          </Link>
        </div>
        <div className="w-full px-3 py-3 pb-28 sm:px-4 lg:px-5 lg:py-3 lg:pb-5 xl:px-6"><div key={pathname} className="anim-entree"><Outlet /></div></div>
      </main>
      {/* Barre du bas : telephones et tablettes (les grands ecrans ont le menu lateral) */}
      <nav aria-label={t('m_accueil')} className="fixed inset-x-0 bottom-0 z-30 border-t border-slate-200/70 verre pb-[env(safe-area-inset-bottom)] lg:hidden">
        <ul className="mx-auto flex max-w-xl items-stretch justify-around px-2 pt-1.5">
          {espaces.slice(0, 4).map(({ chemin, titre, Icone }) => (
            <li key={chemin} className="min-w-0 flex-1">
              <NavLink to={chemin} end={chemin === '/'}
                className={({ isActive }) => `flex flex-col items-center gap-0.5 rounded-2xl px-1 py-1.5 text-[11px] font-semibold transition ${isActive ? 'bg-brand-50 text-brand-700' : 'text-slate-500'}`}>
                <Icone size={22} /><span className="max-w-full truncate">{t(titre)}</span>
              </NavLink>
            </li>
          ))}
          <li className="min-w-0 flex-1">
            <button type="button" onClick={() => setOuvert(true)}
              className="flex w-full flex-col items-center gap-0.5 rounded-2xl px-1 py-1.5 text-[11px] font-semibold text-slate-500">
              <Menu size={22} /><span className="max-w-full truncate">{t('v21_menu')}</span>
            </button>
          </li>
        </ul>
      </nav>
      <RobotAssistant />
    </div>
  )
}
