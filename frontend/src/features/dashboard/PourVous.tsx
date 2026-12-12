import { useQuery } from '@tanstack/react-query'
import { CalendarDays, HeartHandshake, MapPin, Stethoscope } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { listerRecommandations } from '../../api/phase8'

/** Les 3 premieres recommandations (deja classees par zone cote serveur : meme ville, meme region, puis le reste). */
export default function PourVous() {
  const { t } = useTranslation()
  const liste = useQuery({ queryKey: ['recommandations', 'accueil'], queryFn: () => listerRecommandations({ categorie: '', q: '' }) })
  const trois = (liste.data ?? []).slice(0, 3)

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      {liste.isPending ? <p className="text-sm text-slate-500">…</p> : trois.length === 0 ? (
        <p className="rounded-2xl bg-canvas p-4 text-sm text-slate-600">{t('v15_pourvous_vide')}</p>
      ) : (
        <ul className="space-y-2.5">
          {trois.map((r) => (
            <li key={`${r.origine}${r.id}`}>
              <Link to="/recommandations" className="flex items-start gap-3 rounded-2xl p-2.5 transition hover:bg-brand-50">
                <span className="flex size-10 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-brand-500 to-brand-700 text-white">
                  {r.categorie === 'medecin_specialiste' ? <Stethoscope size={18} /> : r.categorie === 'association' ? <HeartHandshake size={18} /> : <CalendarDays size={18} />}
                </span>
                <span className="min-w-0">
                  <span className="block truncate font-medium text-slate-900">{r.titre}</span>
                  <span className="flex items-center gap-1.5 text-xs text-slate-500">
                    {r.zone < 2 && <MapPin size={12} className="text-lueur-500" />}
                    {t(`rec_cat_${r.categorie}`, r.categorie)}{r.ville ? ` · ${r.ville}` : ''}
                  </span>
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
