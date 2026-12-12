import { CalendarDays, ChevronDown } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { bornes, type Periode } from '../../lib/periode'
import { cleJour, formatCourt } from '../../lib/format'
import { bouton, champ, etiquette } from '../../components/ui'

/** Bouton "Periode : 7 jours" : 7 / 30 / 90 jours, ou periode personnalisee (calendrier affiche seulement a ce moment-la). */
export default function PeriodeSelecteur({ valeur, onChange }: { valeur: Periode; onChange: (p: Periode) => void }) {
  const { t } = useTranslation()
  const [ouvert, setOuvert] = useState(false)
  const [perso, setPerso] = useState(valeur.mode === 'perso')
  const aujourdhui = cleJour(new Date())
  const [du, setDu] = useState(valeur.du || cleJour(new Date(Date.now() - 13 * 86_400_000)))
  const [au, setAu] = useState(valeur.au || aujourdhui)
  const zone = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!ouvert) return
    const dehors = (e: MouseEvent) => { if (zone.current && !zone.current.contains(e.target as Node)) setOuvert(false) }
    const echap = (e: KeyboardEvent) => e.key === 'Escape' && setOuvert(false)
    document.addEventListener('mousedown', dehors)
    document.addEventListener('keydown', echap)
    return () => { document.removeEventListener('mousedown', dehors); document.removeEventListener('keydown', echap) }
  }, [ouvert])

  const b = bornes(valeur)
  const libelle = valeur.mode === 'perso' ? `${formatCourt(b.du)} – ${formatCourt(b.au)}` : t(`s9_j${valeur.mode}`)
  const valide = du !== '' && au !== '' && du <= au && au <= aujourdhui
  const choisir = (mode: '7' | '30' | '90') => { setPerso(false); setOuvert(false); onChange({ mode, du: '', au: '' }) }

  return (
    <div className="relative" ref={zone}>
      <button type="button" aria-haspopup="menu" aria-expanded={ouvert} onClick={() => setOuvert(!ouvert)}
        className="inline-flex items-center gap-2 rounded-xl border border-brand-200 bg-white px-4 py-2.5 text-sm font-medium text-slate-800 shadow-sm transition hover:bg-brand-50">
        <CalendarDays size={16} className="text-brand-600" />{t('s9_periode')} : {libelle}<ChevronDown size={16} className={`transition ${ouvert ? 'rotate-180' : ''}`} />
      </button>
      {ouvert && (
        <div role="menu" className="absolute end-0 z-30 mt-2 w-72 rounded-2xl border border-slate-200 bg-white p-2 shadow-xl">
          {(['7', '30', '90'] as const).map((m) => (
            <button key={m} type="button" role="menuitemradio" aria-checked={valeur.mode === m} onClick={() => choisir(m)}
              className={`flex w-full items-center rounded-xl px-3 py-2.5 text-start text-sm transition hover:bg-brand-50 ${valeur.mode === m ? 'bg-brand-50 font-semibold text-brand-700' : 'text-slate-700'}`}>
              {t(`s9_j${m}`)}
            </button>
          ))}
          <button type="button" role="menuitemradio" aria-checked={valeur.mode === 'perso'} onClick={() => setPerso(true)}
            className={`flex w-full items-center rounded-xl px-3 py-2.5 text-start text-sm transition hover:bg-brand-50 ${perso || valeur.mode === 'perso' ? 'bg-brand-50 font-semibold text-brand-700' : 'text-slate-700'}`}>
            {t('s9_perso')}
          </button>
          {perso && (
            <div className="mt-2 space-y-3 rounded-xl bg-brand-50/60 p-3">
              <label className="block"><span className={etiquette}>{t('du')}</span>
                <input type="date" className={champ} value={du} max={au || aujourdhui} onChange={(e) => setDu(e.target.value)} /></label>
              <label className="block"><span className={etiquette}>{t('au')}</span>
                <input type="date" className={champ} value={au} min={du} max={aujourdhui} onChange={(e) => setAu(e.target.value)} /></label>
              {!valide && <p className="text-xs text-rose-600">{t('s9_periode_invalide')}</p>}
              <button type="button" className={`${bouton} w-full`} disabled={!valide}
                onClick={() => { setOuvert(false); onChange({ mode: 'perso', du, au }) }}>{t('s9_appliquer')}</button>
            </div>
          )}
        </div>
      )}
    </div>
  )
}
