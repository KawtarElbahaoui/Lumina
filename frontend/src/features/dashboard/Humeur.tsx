import { useMutation, useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import i18n from '../../i18n'
import { messageErreur } from '../../api/client'
import { chargerSymptomes, enregistrerSymptome } from '../../api/suivi'
import { cleJour } from '../../lib/format'
import { useRafraichirSuivi } from '../suivi/FormulaireSymptome'

const NIVEAUX = ['difficile', 'bof', 'moyen', 'bien', 'tres_bien'] as const
const TONS = ['#e11d48', '#f97316', '#eab308', '#65a30d', '#0d9488']
const BOUCHES = [
  'M10 23 Q16 15 22 23', 'M10 22 Q16 18 22 22', 'M10 21 L22 21', 'M10 19 Q16 25 22 19', 'M9 18 Q16 28 23 18 Z',
]

function Visage({ i, actif }: { i: number; actif: boolean }) {
  return (
    <svg viewBox="0 0 32 32" className="size-14 sm:size-16" aria-hidden="true">
      <circle cx="16" cy="16" r="14" fill={actif ? TONS[i] : '#fff'} stroke={TONS[i]} strokeWidth="2" />
      <circle cx="11" cy="13" r="1.7" fill={actif ? '#fff' : TONS[i]} />
      <circle cx="21" cy="13" r="1.7" fill={actif ? '#fff' : TONS[i]} />
      <path d={BOUCHES[i]} fill={i === 4 ? (actif ? '#fff' : TONS[i]) : 'none'} stroke={actif ? '#fff' : TONS[i]} strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}

/**
 * Bilan du jour : 5 visages. Un clic ajoute (ou met a jour, si deja fait aujourd'hui) UNE entree "Humeur" dans Mon suivi,
 * sans intensite inventee : seul le mot choisi est conserve en commentaire.
 */
export default function Humeur() {
  const { t } = useTranslation()
  const rafraichir = useRafraichirSuivi()
  const jour = cleJour(new Date())
  const [choix, setChoix] = useState<number | null>(null)
  const [rebond, setRebond] = useState<number | null>(null)
  const [message, setMessage] = useState('')
  const [erreur, setErreur] = useState('')

  const aujourdhui = useQuery({ queryKey: ['symptomes', 'humeur', jour], queryFn: () => chargerSymptomes(jour, jour) })
  const existante = aujourdhui.data?.find((s) => s.typeSymptome === 'autre' && s.typeAutre === 'Humeur')

  // Retrouve le visage deja choisi aujourd'hui (le mot est enregistre dans la langue de l'ecran du moment)
  useEffect(() => {
    if (!existante?.commentaire) return
    for (const lng of ['fr', 'ar']) {
      const tl = i18n.getFixedT(lng)
      const i = NIVEAUX.findIndex((n) => tl(`s9_h_${n}`) === existante.commentaire)
      if (i >= 0) { setChoix(i); return }
    }
  }, [existante?.commentaire])

  const envoi = useMutation({
    mutationFn: (i: number) => enregistrerSymptome(existante?.id, {
      typeSymptome: 'autre', typeAutre: 'Humeur', intensite: null, enCours: false,
      dateObservation: new Date().toISOString(), commentaire: t(`s9_h_${NIVEAUX[i]}`),
    }),
    onSuccess: async () => { setErreur(''); setMessage(t(existante ? 's9_h_maj' : 's9_h_ajoute')); await rafraichir() },
    onError: (e) => { setMessage(''); setErreur(messageErreur(e)) },
  })

  const choisir = (i: number) => {
    setChoix(i); setRebond(i); setMessage(''); envoi.mutate(i)
    window.setTimeout(() => setRebond(null), 900)
  }

  return (
    <section aria-label={t('s9_h_question')} className="relative">
      <div className="grid grid-cols-5 gap-1 sm:gap-3" role="radiogroup" aria-label={t('s9_h_question')}>
        {NIVEAUX.map((n, i) => (
          <button key={n} type="button" role="radio" aria-checked={choix === i} disabled={envoi.isPending} onClick={() => choisir(i)}
            className="group flex flex-col items-center gap-1.5 rounded-2xl p-1.5 outline-offset-2 transition hover:bg-white/70">
            <span className={`block transition-transform group-hover:scale-110 ${rebond === i ? 'anim-rebond' : ''} ${choix !== null && choix !== i ? 'opacity-60' : ''}`}>
              <Visage i={i} actif={choix === i} />
            </span>
            <span className={`text-xs font-medium sm:text-sm ${choix === i ? 'text-slate-900' : 'text-slate-500'}`}>{t(`s9_h_${n}`)}</span>
          </button>
        ))}
      </div>
      <p className="mt-3 text-center text-xs text-slate-500" role="status">
        {erreur ? <span className="text-rose-600">{erreur}</span> : message ? <>{message} <Link to="/suivi" className="font-medium text-brand-600 underline">{t('m_suivi')}</Link></> : t('s9_h_aide')}
      </p>
    </section>
  )
}
