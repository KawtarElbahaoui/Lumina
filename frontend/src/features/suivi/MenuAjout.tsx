import { ChevronDown, ClipboardList, Mic, Plus } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { bouton } from '../../components/ui'
import FormulaireSymptome from './FormulaireSymptome'
import VocalSymptomes from './VocalSymptomes'

/** Bouton "Ajouter un nouveau symptome" : menu Option A (formulaire) / Option B (voix). Les deux alimentent le meme suivi. */
export default function MenuAjout() {
  const { t } = useTranslation()
  const [menu, setMenu] = useState(false)
  const [mode, setMode] = useState<null | 'formulaire' | 'voix'>(null)
  const zone = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!menu) return
    const dehors = (e: MouseEvent) => { if (zone.current && !zone.current.contains(e.target as Node)) setMenu(false) }
    const echap = (e: KeyboardEvent) => e.key === 'Escape' && setMenu(false)
    document.addEventListener('mousedown', dehors)
    document.addEventListener('keydown', echap)
    return () => { document.removeEventListener('mousedown', dehors); document.removeEventListener('keydown', echap) }
  }, [menu])

  const choisir = (m: 'formulaire' | 'voix') => { setMenu(false); setMode(m) }
  const options = [
    { id: 'formulaire' as const, Icone: ClipboardList, titre: 's9_opt_form', sous: 's9_opt_form_sous' },
    { id: 'voix' as const, Icone: Mic, titre: 's9_opt_voix', sous: 's9_opt_voix_sous' },
  ]
  return (
    <div className="relative" ref={zone}>
      <button type="button" className={bouton} aria-haspopup="menu" aria-expanded={menu} onClick={() => setMenu(!menu)}>
        <Plus size={18} />{t('s9_ajouter')}<ChevronDown size={16} className={`transition ${menu ? 'rotate-180' : ''}`} />
      </button>
      {menu && (
        <div role="menu" className="absolute end-0 z-30 mt-2 w-80 max-w-[85vw] rounded-2xl border border-slate-200 bg-white p-2 shadow-xl">
          {options.map(({ id, Icone, titre, sous }) => (
            <button key={id} type="button" role="menuitem" onClick={() => choisir(id)}
              className="flex w-full items-start gap-3 rounded-xl px-3 py-3 text-start transition hover:bg-brand-50">
              <span className="flex size-10 shrink-0 items-center justify-center rounded-xl bg-brand-50 text-brand-600"><Icone size={20} /></span>
              <span><span className="block text-sm font-semibold text-slate-900">{t(titre)}</span><span className="block text-xs text-slate-500">{t(sous)}</span></span>
            </button>
          ))}
        </div>
      )}
      {mode === 'formulaire' && <FormulaireSymptome ouvert onClose={() => setMode(null)} />}
      {mode === 'voix' && <VocalSymptomes ouvert onClose={() => setMode(null)} />}
    </div>
  )
}
