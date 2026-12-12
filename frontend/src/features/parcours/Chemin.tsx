import { CalendarClock } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { Evenement } from '../../api/types'
import { formatJourMois } from '../../lib/format'
import { ICONES_EVENEMENT } from '../../lib/symptomes'

const HAUTEUR = 176 // hauteur d'une rangee
const HAUT_LIGNE = 58 // position de la ligne (centre des pastilles)

function useColonnes() {
  const [n, setN] = useState(4)
  useEffect(() => {
    const calc = () => setN(window.innerWidth >= 1024 ? 4 : window.innerWidth >= 640 ? 3 : 2)
    calc()
    window.addEventListener('resize', calc)
    return () => window.removeEventListener('resize', calc)
  }, [])
  return n
}

/**
 * Le parcours dessine comme un chemin qui serpente : une rangee de gauche a droite, puis un demi-tour, une rangee de droite a gauche...
 * Les segments deja parcourus sont pleins, ceux a venir sont en pointilles. Un clic sur une etape ouvre son detail.
 */
export default function Chemin({ liste, onOuvrir }: { liste: Evenement[]; onOuvrir: (e: Evenement) => void }) {
  const { t } = useTranslation()
  const colonnes = useColonnes()
  const premierAVenir = liste.findIndex((e) => e.statut === 'a_venir')
  const passee = (i: number) => liste[i]?.statut === 'passe'
  const rangees: number[][] = []
  for (let i = 0; i < liste.length; i += colonnes) rangees.push(liste.slice(i, i + colonnes).map((_, k) => i + k))

  const segment = (a: number, b: number) => (a < 0 || b < 0 || a >= liste.length || b >= liste.length ? 'aucun' : passee(Math.max(a, b)) ? 'plein' : 'pointille')
  const classeSegment = (s: string) => (s === 'plein' ? 'bg-brand-600' : s === 'pointille' ? 'border-t-4 border-dashed border-brand-300' : '')

  return (
    <div dir="ltr" className="px-1">
      {rangees.map((rang, r) => {
        const inverse = r % 2 === 1
        const suivante = rangees[r + 1]
        const dernierIdx = rang[rang.length - 1]
        const pleine = rang.length === colonnes
        return (
          <div key={r} className="relative" style={{ height: HAUTEUR }}>
            {/* demi-tour vers la rangee suivante */}
            {suivante && pleine && (
              <span aria-hidden="true"
                className={`absolute w-10 border-y-4 ${inverse ? 'start-0 rounded-s-[2rem] border-s-4' : 'end-0 rounded-e-[2rem] border-e-4'} ${segment(dernierIdx, dernierIdx + 1) === 'plein' ? 'border-brand-600' : 'border-dashed border-brand-300'}`}
                style={{ top: HAUT_LIGNE - 2, height: HAUTEUR + 4 }} />
            )}
            <div dir={inverse ? 'rtl' : 'ltr'} className="grid h-full px-10" style={{ gridTemplateColumns: `repeat(${colonnes}, minmax(0, 1fr))` }}>
              {rang.map((i) => {
                const e = liste[i]
                const Icone = ICONES_EVENEMENT[e.type] ?? CalendarClock
                const ici = i === premierAVenir
                const gauche = segment(i, inverse ? i + 1 : i - 1)
                const droite = segment(i, inverse ? i - 1 : i + 1)
                return (
                  <div key={e.id} dir="ltr" className="relative flex flex-col items-center pt-8 text-center">
                    <span aria-hidden="true" className={`absolute start-0 w-1/2 ${gauche === 'plein' ? 'h-1 bg-brand-600' : classeSegment(gauche)}`} style={{ top: HAUT_LIGNE - 2 }} />
                    <span aria-hidden="true" className={`absolute end-0 w-1/2 ${droite === 'plein' ? 'h-1 bg-brand-600' : classeSegment(droite)}`} style={{ top: HAUT_LIGNE - 2 }} />
                    {ici && <span className="absolute top-0 z-20 whitespace-nowrap rounded-full bg-brand-700 px-2.5 py-0.5 text-[11px] font-bold text-white">{t('v20_ici')}</span>}
                    <button type="button" onClick={() => onOuvrir(e)} aria-label={`${e.titre}, ${formatJourMois(e.dateEvenement)}`}
                      className="group relative z-10 flex w-full flex-col items-center focus-visible:outline-none">
                      <span className={`flex size-14 items-center justify-center rounded-full border-4 transition group-hover:scale-110 group-focus-visible:ring-4 group-focus-visible:ring-brand-300 ${
                        passee(i) ? 'border-brand-600 bg-brand-600 text-white' : ici ? 'border-brand-600 bg-white text-brand-700 shadow-[0_0_0_6px_rgba(220,58,124,.18)]' : 'border-dashed border-brand-300 bg-white text-brand-500'}`}>
                        <Icone size={22} aria-hidden="true" />
                      </span>
                      <span className="mt-2 text-xs font-semibold text-brand-700">{formatJourMois(e.dateEvenement)}</span>
                      <span className="mt-0.5 line-clamp-2 w-full break-words px-0.5 text-[13px] font-semibold leading-snug text-slate-900">{e.titre}</span>
                    </button>
                  </div>
                )
              })}
            </div>
          </div>
        )
      })}
    </div>
  )
}
