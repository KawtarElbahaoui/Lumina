import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import type { Evenement } from '../../api/types'
import { cleJour, formatCourt } from '../../lib/format'

type Etape = { cle: string; titre: string; sous: string; etat: 'passe' | 'aujourdhui' | 'avenir' }

/** Frise de "Mon parcours" : les 2 dernieres etapes, aujourd'hui (point qui pulse), les 2 prochaines. Donnees reelles uniquement. */
export default function ParcoursAnime({ evenements }: { evenements: Evenement[] }) {
  const { t } = useTranslation()
  const jour = cleJour(new Date())
  const tries = [...evenements].sort((a, b) => a.dateEvenement.localeCompare(b.dateEvenement))
  const passes = tries.filter((e) => e.dateEvenement < jour).slice(-2)
  const ceJour = tries.filter((e) => e.dateEvenement === jour)
  const futurs = tries.filter((e) => e.dateEvenement > jour).slice(0, 2)

  const etapes: Etape[] = [
    ...passes.map((e) => ({ cle: `e${e.id}`, titre: e.titre, sous: `${t(e.type)} · ${formatCourt(e.dateEvenement)}`, etat: 'passe' as const })),
    { cle: 'auj', titre: t('s9_p_aujourdhui'), sous: ceJour.length ? ceJour.map((e) => e.titre).join(', ') : formatCourt(new Date()), etat: 'aujourdhui' as const },
    ...futurs.map((e) => ({ cle: `e${e.id}`, titre: e.titre, sous: `${t(e.type)} · ${formatCourt(e.dateEvenement)}`, etat: 'avenir' as const })),
  ]
  const point = (etat: Etape['etat']) => etat === 'aujourdhui'
    ? 'bg-brand-600 ring-4 ring-brand-200'
    : etat === 'passe' ? 'bg-brand-400' : 'border-2 border-brand-300 bg-white'

  return (
    <div>
      {/* Ecran large : frise horizontale qui se dessine */}
      <ol className="relative hidden gap-2 md:grid" style={{ gridTemplateColumns: `repeat(${etapes.length}, minmax(0, 1fr))` }}>
        <span aria-hidden="true" className="anim-ligne absolute inset-x-6 top-[11px] h-0.5 bg-brand-200" />
        {etapes.map((e) => (
          <li key={e.cle} className="relative flex flex-col items-center px-1 text-center">
            <span className="relative flex size-6 items-center justify-center">
              {e.etat === 'aujourdhui' && <span className="anim-onde absolute size-4 rounded-full bg-brand-400" />}
              <span className={`relative size-4 rounded-full ${point(e.etat)}`} />
            </span>
            <span className={`mt-2 text-sm ${e.etat === 'aujourdhui' ? 'font-bold text-brand-700' : 'font-semibold text-slate-800'}`}>{e.titre}</span>
            <span className="text-xs text-slate-500">{e.sous}</span>
          </li>
        ))}
      </ol>

      {/* Petit ecran : liste verticale */}
      <ol className="relative ms-3 space-y-5 border-s-2 border-brand-200 ps-6 md:hidden">
        {etapes.map((e) => (
          <li key={e.cle} className="relative">
            <span className={`absolute -start-[33px] top-1 size-4 rounded-full ${point(e.etat)} ${e.etat === 'aujourdhui' ? 'anim-bat' : ''}`} />
            <p className={`text-sm ${e.etat === 'aujourdhui' ? 'font-bold text-brand-700' : 'font-semibold text-slate-800'}`}>{e.titre}</p>
            <p className="text-xs text-slate-500">{e.sous}</p>
          </li>
        ))}
      </ol>
      {evenements.length === 0 && <p className="mt-4 text-center text-sm text-slate-400">{t('s9_p_vide')} <Link to="/parcours" className="font-medium text-brand-600 underline">{t('s9_p_ajouter')}</Link></p>}
    </div>
  )
}
