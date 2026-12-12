import { ArrowLeft } from 'lucide-react'
import { Link, Outlet } from 'react-router-dom'
import Logo from '../components/Logo'

/** Cadre des pages de connexion / inscription : une carte centree, avec un retour vers la page d'accueil. */
export default function AuthLayout() {
  return (
    <div className="flex min-h-screen flex-col">
      <header className="flex items-center justify-between gap-3 px-4 py-4 sm:px-8">
        <Link to="/bienvenue" className="flex items-center gap-2.5"><Logo taille={36} /><span className="font-display text-2xl font-semibold text-slate-900">Lumina</span></Link>
        <Link to="/bienvenue" className="flex items-center gap-2 rounded-xl px-3 py-2 text-sm font-medium text-slate-600 transition hover:bg-white hover:text-brand-700">
          <ArrowLeft size={16} className="rtl:rotate-180" />Retour à l'accueil
        </Link>
      </header>
      <main className="flex flex-1 items-center justify-center p-4 pb-10 sm:p-8">
        <div className="w-full max-w-md rounded-[2rem] bg-white/90 p-7 shadow-eleve ring-1 ring-white backdrop-blur sm:p-10">
          <Outlet />
        </div>
      </main>
      <p className="px-4 pb-6 text-center text-xs text-slate-500">Lumina est un outil d'organisation : il ne pose aucun diagnostic.</p>
    </div>
  )
}
