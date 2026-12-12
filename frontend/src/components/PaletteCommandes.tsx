import { Activity, Bell, CalendarDays, FileText, HeartHandshake, Home, MapPin, Mic, Pill, Route, ScrollText, Search, Settings, type LucideIcon } from 'lucide-react'
import { useEffect, useMemo, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router-dom'

const DESTINATIONS: { chemin: string; titre: string; Icone: LucideIcon }[] = [
  { chemin: '/', titre: 'm_accueil', Icone: Home },
  { chemin: '/suivi', titre: 'm_suivi', Icone: Activity },
  { chemin: '/suivi/historique', titre: 's9_hist_titre', Icone: Activity },
  { chemin: '/suivi/carte', titre: 'carte_titre', Icone: MapPin },
  { chemin: '/suivi/vocal', titre: 'vocal_titre', Icone: Mic },
  { chemin: '/parcours', titre: 'm_parcours', Icone: Route },
  { chemin: '/consultations', titre: 'm_consultations', Icone: CalendarDays },
  { chemin: '/documents', titre: 'm_documents', Icone: FileText },
  { chemin: '/documents/resume', titre: 'resume_pdf', Icone: ScrollText },
  { chemin: '/rappels-medicaments', titre: 'rap_titre', Icone: Pill },
  { chemin: '/notifications', titre: 'n8_titre', Icone: Bell },
  { chemin: '/recommandations', titre: 'm_recommandations', Icone: HeartHandshake },
  { chemin: '/parametres', titre: 'm_parametres', Icone: Settings },
]

/** Aller n'importe ou en deux touches : Ctrl+K (ou Cmd+K), taper quelques lettres, Entree. */
export default function PaletteCommandes() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [ouvert, setOuvert] = useState(false)
  const [q, setQ] = useState('')
  const [actif, setActif] = useState(0)
  const champ = useRef<HTMLInputElement>(null)

  useEffect(() => {
    const touche = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); setOuvert((o) => !o) }
      if (e.key === 'Escape') setOuvert(false)
    }
    document.addEventListener('keydown', touche)
    return () => document.removeEventListener('keydown', touche)
  }, [])
  useEffect(() => { if (ouvert) { setQ(''); setActif(0); window.setTimeout(() => champ.current?.focus(), 0) } }, [ouvert])

  const trouves = useMemo(() => {
    const m = q.trim().toLowerCase()
    return DESTINATIONS.filter((d) => m === '' || t(d.titre).toLowerCase().includes(m))
  }, [q, t])
  const aller = (chemin: string) => { setOuvert(false); navigate(chemin) }

  return (
    <>
      <button type="button" onClick={() => setOuvert(true)} aria-label={t('q11_palette')}
        className="hidden items-center gap-2 rounded-full bg-white py-2 pe-3 ps-3.5 text-sm text-slate-500 ring-1 ring-slate-200 transition hover:ring-brand-300 lg:flex">
        <Search size={15} />{t('q11_palette_court')}<kbd className="rounded bg-slate-100 px-1.5 py-0.5 text-[11px] font-medium text-slate-500">Ctrl K</kbd>
      </button>
      {ouvert && (
        <div className="fixed inset-0 z-[60] flex items-start justify-center bg-ink/50 p-4 pt-[12vh] backdrop-blur-sm" onMouseDown={(e) => e.target === e.currentTarget && setOuvert(false)}>
          <div role="dialog" aria-modal="true" aria-label={t('q11_palette')} className="w-full max-w-lg overflow-hidden rounded-2xl bg-white shadow-2xl">
            <div className="flex items-center gap-3 border-b border-slate-100 px-4">
              <Search size={18} className="text-slate-400" />
              <input ref={champ} value={q} onChange={(e) => { setQ(e.target.value); setActif(0) }} placeholder={t('q11_palette')} aria-label={t('q11_palette')}
                onKeyDown={(e) => {
                  if (e.key === 'ArrowDown') { e.preventDefault(); setActif((a) => Math.min(a + 1, trouves.length - 1)) }
                  if (e.key === 'ArrowUp') { e.preventDefault(); setActif((a) => Math.max(a - 1, 0)) }
                  if (e.key === 'Enter' && trouves[actif]) aller(trouves[actif].chemin)
                }}
                className="w-full bg-transparent py-4 text-base outline-none placeholder:text-slate-400" />
            </div>
            <ul className="max-h-80 overflow-y-auto p-2" role="listbox">
              {trouves.length === 0 && <li className="px-3 py-6 text-center text-sm text-slate-400">{t('q11_palette_rien')}</li>}
              {trouves.map(({ chemin, titre, Icone }, i) => (
                <li key={chemin} role="option" aria-selected={i === actif}>
                  <button type="button" onMouseEnter={() => setActif(i)} onClick={() => aller(chemin)}
                    className={`flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-start text-sm ${i === actif ? 'bg-brand-50 text-brand-800' : 'text-slate-700'}`}>
                    <Icone size={18} className={i === actif ? 'text-brand-600' : 'text-slate-400'} />{t(titre)}
                  </button>
                </li>
              ))}
            </ul>
          </div>
        </div>
      )}
    </>
  )
}
