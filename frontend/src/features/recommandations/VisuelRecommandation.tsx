import { useState } from 'react'
import { CalendarDays, HeartHandshake, ScanLine, Stethoscope, Syringe, type LucideIcon } from 'lucide-react'

// Fonds de la banniere : alternance anthracite / rose vif pour que les cartes ne se ressemblent pas toutes
const FONDS = [
  'linear-gradient(135deg, #23253a 0%, #353853 60%, #4a4e72 100%)',
  'linear-gradient(135deg, #c40f64 0%, #ff2d87 70%, #ff7db6 100%)',
  'linear-gradient(135deg, #353853 0%, #8a1a5c 65%, #ff2d87 130%)',
  'linear-gradient(135deg, #ff5599 0%, #ff2d87 40%, #23253a 140%)',
]

function graine(texte: string) {
  let h = 0
  for (const c of texte) h = (h * 31 + c.charCodeAt(0)) >>> 0
  return h
}

/** Icone choisie selon la specialite ou le type de contenu (sans interpretation medicale). */
function icone(categorie: string, specialite?: string | null): LucideIcon {
  const s = (specialite ?? '').toLowerCase()
  if (/radio|imagerie|mammo|echo/.test(s)) return ScanLine
  if (/onco|chimio|hemato|hématologie/.test(s)) return Syringe
  if (/psy|soutien|accompagn/.test(s)) return HeartHandshake
  if (categorie === 'medecin_specialiste') return Stethoscope
  if (categorie === 'evenement') return CalendarDays
  return HeartHandshake
}

/**
 * Image d'en-tete d'une carte : la vraie image de la page ou le resultat a ete trouve (resultats web) ; si elle est absente
 * ou ne se charge pas, une illustration generee (fond et motif propres a chaque carte) la remplace.
 */
export default function VisuelRecommandation({ id, categorie, specialite, legende, imageUrl }: { id: number | string; categorie: string; specialite?: string | null; legende?: string; imageUrl?: string | null }) {
  const [echec, setEchec] = useState(false)
  const [charge, setCharge] = useState(false)
  const g = graine(`${id}-${categorie}-${specialite ?? ''}`)
  const Icone = icone(categorie, specialite)
  const decalage = (g % 5) * 18
  return (
    <div aria-hidden="true" className="relative h-48 overflow-hidden sm:h-56" style={{ backgroundImage: FONDS[((Number(id) || g) + categorie.length) % FONDS.length] }}>
      <svg viewBox="0 0 400 144" preserveAspectRatio="xMidYMid slice" className={`absolute inset-0 size-full text-white/[0.16] ${charge ? 'hidden' : ''}`} fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round">
        <circle cx={300 - decalage} cy="30" r="70" />
        <circle cx={330 - decalage} cy="110" r="46" strokeDasharray="2 9" />
        <path d={`M-10 ${100 - decalage / 3} C 90 ${40 + decalage / 2}, 180 ${150 - decalage / 2}, 420 ${60 + decalage / 3}`} />
      </svg>
      <span className={`absolute end-5 top-1/2 flex size-20 -translate-y-1/2 items-center justify-center rounded-3xl bg-white/15 text-white ring-1 ring-white/30 backdrop-blur-sm ${charge ? 'hidden' : ''}`}>
        <Icone size={38} strokeWidth={1.6} />
      </span>
      {imageUrl && !echec && (
        <>
          {/* Fond : la meme image agrandie et floutee, pour que l'image entiere (non rognee) garde un cadre harmonieux */}
          <img src={imageUrl} alt="" aria-hidden="true" loading="lazy" referrerPolicy="no-referrer"
            className={`absolute inset-0 size-full scale-110 object-cover blur-xl brightness-90 transition-opacity duration-300 ${charge ? 'opacity-100' : 'opacity-0'}`} />
          <img src={imageUrl} alt="" loading="lazy" referrerPolicy="no-referrer" onError={() => setEchec(true)} onLoad={() => setCharge(true)}
            ref={(el: HTMLImageElement | null) => { if (el && el.complete && el.naturalWidth > 0 && !charge) setCharge(true) }}
            className={`absolute inset-0 size-full object-contain transition-opacity duration-300 ${charge ? 'opacity-100' : 'opacity-0'}`} />
          <div className="pointer-events-none absolute inset-x-0 bottom-0 h-16 bg-gradient-to-t from-black/45 to-transparent" />
        </>
      )}
      {legende && <span className="absolute bottom-3 start-5 max-w-[60%] truncate rounded-full bg-black/25 px-3 py-1 text-xs font-semibold text-white backdrop-blur-sm">{legende}</span>}
    </div>
  )
}
