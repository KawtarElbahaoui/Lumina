import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Clock, Info, Pencil, Pill, Plus, Sun, Trash2, X } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { messageErreur } from '../../api/client'
import { creerRappel, listerRappels, modifierRappel, supprimerRappel, type Rappel, type RappelSaisie } from '../../api/phase8'
import ConfirmerSuppression from '../../components/ConfirmerSuppression'
import { Chargement, Erreur, Vide } from '../../components/Etats'
import Modal from '../../components/Modal'
import PageHeader from '../../components/PageHeader'
import { Badge } from '../../components/Pastille'
import { bouton, boutonIcone, boutonLeger, carte, champ, etiquette } from '../../components/ui'
import { cleJour, formatJourMois, jourSemaine } from '../../lib/format'

const TOUS = [1, 2, 3, 4, 5, 6, 7]
const VIDE: RappelSaisie = { nomMedicament: '', joursSemaine: TOUS, horaires: ['08:00'], statut: 'actif' }

export default function RappelsMedicaments() {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const [edition, setEdition] = useState<{ id: number | null; valeurs: RappelSaisie } | null>(null)
  const [suppression, setSuppression] = useState<Rappel | null>(null)
  const [erreurForm, setErreurForm] = useState('')

  const liste = useQuery({ queryKey: ['rappels'], queryFn: listerRappels })
  const maj = () => cache.invalidateQueries({ queryKey: ['rappels'] })
  const enregistrer = useMutation({
    mutationFn: (e: { id: number | null; valeurs: RappelSaisie }) => (e.id ? modifierRappel(e.id, e.valeurs) : creerRappel(e.valeurs)),
    onSuccess: () => { setEdition(null); maj() },
    onError: (e) => setErreurForm(messageErreur(e)),
  })
  const basculer = useMutation({
    mutationFn: (r: Rappel) => modifierRappel(r.id, {
      nomMedicament: r.nomMedicament, joursSemaine: r.joursSemaine, horaires: r.horaires,
      dateDebut: r.dateDebut ?? undefined, dateFin: r.dateFin ?? undefined, statut: r.statut === 'actif' ? 'suspendu' : 'actif',
    }),
    onSuccess: maj,
  })

  function ouvrir(r?: Rappel) {
    setErreurForm('')
    setEdition(r
      ? { id: r.id, valeurs: { nomMedicament: r.nomMedicament, joursSemaine: r.joursSemaine, horaires: r.horaires,
          dateDebut: r.dateDebut ?? undefined, dateFin: r.dateFin ?? undefined, statut: r.statut } }
      : { id: null, valeurs: { ...VIDE } })
  }
  const v = edition?.valeurs
  const poser = (p: Partial<RappelSaisie>) => setEdition((e) => (e ? { ...e, valeurs: { ...e.valeurs, ...p } } : e))

  function soumettre(ev: FormEvent) {
    ev.preventDefault()
    if (!edition) return
    setErreurForm('')
    if (edition.valeurs.horaires.some((h) => !h)) { setErreurForm(t('rap_err_heure')); return }
    enregistrer.mutate({ id: edition.id, valeurs: { ...edition.valeurs, nomMedicament: edition.valeurs.nomMedicament.trim() } })
  }

  const donnees = liste.data ?? []
  const maintenant = new Date()
  const aujourdhui = cleJour(maintenant)
  const isoDow = ((maintenant.getDay() + 6) % 7) + 1
  const heureMaintenant = `${String(maintenant.getHours()).padStart(2, '0')}:${String(maintenant.getMinutes()).padStart(2, '0')}`
  const prises = donnees
    .filter((r) => r.statut === 'actif' && r.joursSemaine.includes(isoDow) && (!r.dateDebut || r.dateDebut <= aujourdhui) && (!r.dateFin || r.dateFin >= aujourdhui))
    .flatMap((r) => r.horaires.map((h) => ({ h: h.slice(0, 5), nom: r.nomMedicament, id: r.id })))
    .sort((a, b) => a.h.localeCompare(b.h))
  const prochaineHeure = prises.find((x) => x.h >= heureMaintenant)
  return (
    <>
      <PageHeader titre={t('rap_titre')} sousTitre={t('rap_sous')}>
        <button type="button" className={bouton} onClick={() => ouvrir()}><Plus size={16} />{t('rap_ajouter')}</button>
      </PageHeader>

      <p className="mb-6 flex items-start gap-3 rounded-2xl border border-lueur-300/60 bg-lueur-100/60 px-4 py-3 text-sm text-slate-700"><Info size={18} className="mt-0.5 shrink-0 text-lueur-500" />{t('rap_avertissement')}</p>

      {liste.isLoading && <Chargement />}
      {liste.error && <Erreur message={messageErreur(liste.error)} />}
      {liste.data && donnees.length === 0 && (
        <Vide Icone={Pill} titre={t('rap_vide')} texte={t('rap_vide_texte')}
          action={<button type="button" className={bouton} onClick={() => ouvrir()}><Plus size={16} />{t('rap_ajouter')}</button>} />
      )}

      {donnees.length > 0 && (
      <div className="grid items-start gap-4 xl:grid-cols-[minmax(0,1fr)_20rem]">
      <ul className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,20rem),1fr))] gap-4">
        {donnees.map((r) => (
          <li key={r.id} className={`${carte} carte-vivante anim-entree flex flex-col !p-5 ${r.statut === 'suspendu' ? 'opacity-60' : ''}`}>
            <div className="flex items-start justify-between gap-3">
              <span className="flex size-12 shrink-0 items-center justify-center rounded-2xl bg-gradient-to-br from-lueur-300 to-lueur-500 text-white shadow-lg shadow-lueur-500/30"><Pill size={22} /></span>
              <div className="flex shrink-0 items-center gap-0.5">
                <button type="button" className={boutonIcone} aria-label={t('modifier')} onClick={() => ouvrir(r)}><Pencil size={16} /></button>
                <button type="button" className={`${boutonIcone} hover:bg-rose-50 hover:text-rose-600`} aria-label={t('supprimer')} onClick={() => setSuppression(r)}><Trash2 size={16} /></button>
              </div>
            </div>
            <p className="mt-4 flex flex-wrap items-center gap-2 text-lg font-bold text-slate-900">
              {r.nomMedicament}
              {r.statut === 'suspendu' && <Badge ton="slate">{t('rap_suspendu')}</Badge>}
            </p>
            <div className="mt-3 flex flex-wrap gap-2">
              {r.horaires.map((h) => <span key={h} className="chiffre inline-flex items-center gap-1.5 rounded-xl bg-slate-100 px-3 py-1.5 text-sm font-semibold text-slate-800"><Clock size={13} className="text-brand-500" />{h.slice(0, 5)}</span>)}
            </div>
            <div className="mt-4 flex gap-1.5" aria-label={r.joursSemaine.length === 7 ? t('rap_tous_jours') : undefined}>
              {TOUS.map((j) => (
                <span key={j} title={jourSemaine(j - 1)} className={`flex size-8 items-center justify-center rounded-full text-xs font-bold ${r.joursSemaine.includes(j) ? 'btn-lumina text-white' : 'bg-slate-100 text-slate-400'}`}>
                  {jourSemaine(j - 1).slice(0, 1).toUpperCase()}
                </span>
              ))}
            </div>
            {(r.dateDebut || r.dateFin) && (
              <p className="mt-3 text-xs text-slate-400">
                {r.dateDebut && `${t('rap_du')} ${formatJourMois(r.dateDebut)} `}{r.dateFin && `${t('rap_au')} ${formatJourMois(r.dateFin)}`}
              </p>
            )}
            <div className="mt-auto pt-4">
              <button type="button" className={`${boutonLeger} w-full`} disabled={basculer.isPending} onClick={() => basculer.mutate(r)}>
                {t(r.statut === 'actif' ? 'rap_suspendre' : 'rap_reprendre')}
              </button>
            </div>
          </li>
        ))}
      </ul>

      <aside className="bandeau rounded-[2rem] p-6 xl:sticky xl:top-6">
        <p className="relative z-10 flex items-center gap-2 text-sm font-semibold text-abricot"><Sun size={16} />{t('q12_aujourdhui')}</p>
        {prises.length === 0 ? (
          <p className="relative z-10 mt-4 text-sm text-white/75">{t('q12_aucune_prise')}</p>
        ) : (
          <ol className="relative z-10 mt-4 space-y-2">
            {prises.map((x, i) => {
              const passee = x.h < heureMaintenant
              const suivante = x === prochaineHeure
              return (
                <li key={`${x.id}-${x.h}-${i}`} className={`flex items-center gap-3 rounded-2xl px-3 py-2.5 ${suivante ? 'bg-white text-ink shadow-eleve' : passee ? 'bg-white/5 text-white/45' : 'bg-white/10 text-white'}`}>
                  <span className="chiffre text-lg font-semibold">{x.h}</span>
                  <span className="min-w-0 flex-1 truncate text-sm font-semibold">{x.nom}</span>
                </li>
              )
            })}
          </ol>
        )}
      </aside>
      </div>
      )}

      <Modal ouvert={!!edition} titre={t(edition?.id ? 'rap_modifier' : 'rap_ajouter')} onClose={() => setEdition(null)}>
        {v && (
          <form onSubmit={soumettre} className="space-y-5">
            <label className="block">
              <span className={etiquette}>{t('rap_nom')}</span>
              <input className={champ} required maxLength={200} value={v.nomMedicament} onChange={(e) => poser({ nomMedicament: e.target.value })} />
              <span className="mt-1 block text-xs text-slate-500">{t('rap_nom_aide')}</span>
            </label>

            <fieldset>
              <legend className={etiquette}>{t('rap_jours')}</legend>
              <div className="mt-2 flex flex-wrap gap-2">
                {TOUS.map((j) => {
                  const sel = v.joursSemaine.includes(j)
                  return (
                    <button key={j} type="button" aria-pressed={sel}
                      onClick={() => poser({ joursSemaine: sel ? v.joursSemaine.filter((x) => x !== j) : [...v.joursSemaine, j].sort() })}
                      className={`rounded-full px-3 py-1.5 text-sm font-medium ring-1 ring-inset transition ${sel ? 'bg-brand-600 text-white ring-brand-600' : 'bg-white text-slate-600 ring-slate-300'}`}>
                      {jourSemaine(j - 1)}
                    </button>
                  )
                })}
              </div>
            </fieldset>

            <fieldset>
              <legend className={etiquette}>{t('rap_horaires')}</legend>
              <div className="mt-2 space-y-2">
                {v.horaires.map((h, i) => (
                  <div key={i} className="flex items-center gap-2">
                    <input type="time" required className={`${champ} !mt-0 max-w-40`} value={h}
                      onChange={(e) => poser({ horaires: v.horaires.map((x, k) => (k === i ? e.target.value : x)) })} />
                    {v.horaires.length > 1 && (
                      <button type="button" className={boutonIcone} aria-label={t('supprimer')}
                        onClick={() => poser({ horaires: v.horaires.filter((_, k) => k !== i) })}><X size={16} /></button>
                    )}
                  </div>
                ))}
                {v.horaires.length < 12 && (
                  <button type="button" className={boutonLeger} onClick={() => poser({ horaires: [...v.horaires, '12:00'] })}><Plus size={14} />{t('rap_ajouter_heure')}</button>
                )}
              </div>
            </fieldset>

            <div className="grid gap-4 sm:grid-cols-2">
              <label className="block"><span className={etiquette}>{t('rap_debut')}</span>
                <input type="date" className={champ} value={v.dateDebut ?? ''} onChange={(e) => poser({ dateDebut: e.target.value || undefined })} /></label>
              <label className="block"><span className={etiquette}>{t('rap_fin')}</span>
                <input type="date" className={champ} min={v.dateDebut} value={v.dateFin ?? ''} onChange={(e) => poser({ dateFin: e.target.value || undefined })} /></label>
            </div>

            {erreurForm && <Erreur message={erreurForm} />}
            <div className="flex justify-end gap-2">
              <button type="button" className={boutonLeger} onClick={() => setEdition(null)}>{t('annuler')}</button>
              <button type="submit" className={bouton} disabled={enregistrer.isPending || v.joursSemaine.length === 0}>{t('enregistrer')}</button>
            </div>
          </form>
        )}
      </Modal>

      <ConfirmerSuppression ouvert={!!suppression} onClose={() => setSuppression(null)}
        onConfirmer={async () => { await supprimerRappel(suppression!.id); await maj() }} />
    </>
  )
}
