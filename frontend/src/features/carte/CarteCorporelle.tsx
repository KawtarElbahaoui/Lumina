import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { api, messageErreur } from '../../api/client'
import { resumeCarte, ressentisZone, type ZoneCarte } from '../../api/phase6'
import { Chargement, Erreur } from '../../components/Etats'
import Formulaire, { type Champ, type Valeurs } from '../../components/Formulaire'
import PageHeader from '../../components/PageHeader'
import Pastille from '../../components/Pastille'
import { boutonLeger, carte } from '../../components/ui'
import { formatHeure, formatJourMois, nombre } from '../../lib/format'
import { TYPES_SYMPTOME } from '../../lib/symptomes'
import { FORMES } from './zones'

const JOUR = 86_400_000
const PERIODES = ['7', '30', '90', 'tout'] as const

// meme echelle de couleurs que le calendrier de Mon suivi
function remplissage(z: ZoneCarte) {
  if (z.nombre === 0) return '#eef0f6'
  const m = z.intensiteMoyenne
  return m == null || m <= 3 ? '#ffb3d4' : m <= 6 ? '#ff5599' : '#c40f64'
}

export default function CarteCorporelle() {
  const { t, i18n } = useTranslation()
  const cache = useQueryClient()
  const arabe = i18n.language.startsWith('ar')
  const [periode, setPeriode] = useState<(typeof PERIODES)[number]>('30')
  const [choix, setChoix] = useState<number | null>(null)

  const du = periode === 'tout' ? undefined : new Date(Date.now() - Number(periode) * JOUR).toISOString().slice(0, 10)
  const resume = useQuery({ queryKey: ['carte', du], queryFn: () => resumeCarte(du) })
  const ressentis = useQuery({ queryKey: ['carte-zone', choix], queryFn: () => ressentisZone(choix!), enabled: choix !== null })
  const nom = (z: ZoneCarte) => (arabe && z.libelleAr ? z.libelleAr : z.libelleFr)
  const zone = resume.data?.find((z) => z.zoneId === choix)

  const champs: Champ[] = [
    { nom: 'typeSymptome', libelle: 'type', type: 'select', requis: true, options: TYPES_SYMPTOME.filter((v) => v !== 'autre').map((v) => ({ valeur: v, texte: t(v) })) },
    { nom: 'intensite', libelle: 'intensite', type: 'echelle' },
    { nom: 'commentaire', libelle: 'commentaire', type: 'textarea' },
  ]
  async function ajouter(v: Valeurs) {
    await api.post('/symptomes', { ...v, zoneCorporelleId: choix, sourceSaisie: 'carte_corporelle' })
    await Promise.all(['carte', 'carte-zone', '/symptomes', 'dashboard'].map((k) => cache.invalidateQueries({ queryKey: [k] })))
  }
  const choisir = (id: number) => setChoix(id)

  return (
    <>
      <PageHeader titre={t('carte_titre')} sousTitre={t('carte_sous')}>
        <div className="inline-flex rounded-xl bg-slate-200/60 p-1" role="group">
          {PERIODES.map((p) => (
            <button key={p} type="button" aria-pressed={periode === p} onClick={() => setPeriode(p)}
              className={`rounded-lg px-3 py-1.5 text-sm font-medium transition ${periode === p ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'}`}>
              {t(`p${p}`)}
            </button>
          ))}
        </div>
        <Link to="/suivi" className={boutonLeger}>{t('m_suivi')}</Link>
      </PageHeader>

      {resume.isPending && <Chargement />}
      {resume.isError && <Erreur message={messageErreur(resume.error)} />}
      {resume.data && (
        <div className="grid gap-4 lg:grid-cols-2">
          {/* dir="ltr" : la silhouette est la meme en francais et en arabe (le cote GAUCHE de la patiente est a DROITE de l'ecran) */}
          <section dir="ltr" className={`${carte} mx-auto w-full max-w-sm`}>
            <svg viewBox="0 0 240 400" className="w-full" role="group" aria-label={t('carte_titre')}>
              <circle cx="120" cy="42" r="28" fill="#f8f8fb" stroke="#c8cde0" />
              <rect x="66" y="104" width="108" height="250" rx="22" fill="#f8f8fb" stroke="#e1e4f0" />
              {resume.data.map((z) => {
                const f = FORMES[z.code]
                if (!f) return null
                const actif = choix === z.zoneId
                const style = { fill: remplissage(z), stroke: actif ? '#23253a' : '#9aa1bd', strokeWidth: actif ? 3 : 1 }
                return (
                  <g key={z.zoneId} id={z.code} role="button" tabIndex={0} className="cursor-pointer outline-none focus-visible:opacity-80"
                    aria-label={`${nom(z)} : ${t('ressentis_n', { n: z.nombre })}`} aria-pressed={actif}
                    onClick={() => choisir(z.zoneId)}
                    onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); choisir(z.zoneId) } }}>
                    {f.t === 'rect'
                      ? <rect x={f.x} y={f.y} width={f.w} height={f.h} rx={f.r} {...style} />
                      : <ellipse cx={f.cx} cy={f.cy} rx={f.rx} ry={f.ry} {...style} />}
                    <title>{nom(z)}</title>
                  </g>
                )
              })}
            </svg>
            <div className="mt-3 flex items-center justify-center gap-1.5 text-[11px] text-slate-500">
              {t('moins')}
              {['#eef0f6', '#ffb3d4', '#ff5599', '#c40f64'].map((c) => <span key={c} className="size-3.5 rounded" style={{ background: c }} />)}
              {t('plus')}
            </div>
          </section>

          <div className="space-y-4">
            {zone ? (
              <section className={`${carte} space-y-4`}>
                <h2 className="text-lg font-semibold text-slate-900">{nom(zone)}</h2>
                <Formulaire key={zone.zoneId} champs={champs} envoyer={ajouter} />
                {(ressentis.data?.length ?? 0) > 0 && (
                  <div>
                    <h3 className="text-sm font-semibold text-slate-900">{t('derniers_ressentis')}</h3>
                    <ul className="mt-2 divide-y divide-slate-100">
                      {ressentis.data!.map((s) => (
                        <li key={s.id} className="py-2.5 text-sm">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-medium text-slate-800">{s.typeSymptome === 'autre' ? (s.typeAutre ?? t('autre')) : t(s.typeSymptome)}</span>
                            <Pastille valeur={s.intensite} />
                          </div>
                          <p className="text-xs text-slate-500">{formatJourMois(s.dateObservation)} · {formatHeure(s.dateObservation)}</p>
                          {s.commentaire && <p dir="auto" className="mt-1 text-slate-600">{s.commentaire}</p>}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
              </section>
            ) : (
              <p className={`${carte} text-sm text-slate-500`}>{t('carte_toucher')}</p>
            )}

            <section className={carte}>
              <h2 className="font-semibold text-slate-900">{t('recap_periode')}</h2>
              <ul className="mt-3 space-y-2 text-sm">
                {resume.data.filter((z) => z.nombre > 0).map((z) => (
                  <li key={z.zoneId} className="flex items-center justify-between gap-3">
                    <button type="button" className="text-start text-slate-700 hover:text-brand-700" onClick={() => choisir(z.zoneId)}>{nom(z)}</button>
                    <span className="rounded-full bg-brand-50 px-2.5 py-0.5 text-xs font-semibold text-brand-700">
                      {z.nombre}{z.intensiteMoyenne != null && ` · ${nombre(z.intensiteMoyenne)}/10`}
                    </span>
                  </li>
                ))}
                {resume.data.every((z) => z.nombre === 0) && <li className="text-slate-500">{t('aucune_periode')}</li>}
              </ul>
            </section>
          </div>
        </div>
      )}
      <p className="mt-6 text-center text-xs text-slate-400">{t('avertissement')}</p>
    </>
  )
}
