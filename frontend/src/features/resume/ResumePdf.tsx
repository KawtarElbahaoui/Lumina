import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Download, ExternalLink, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router-dom'
import { messageErreur } from '../../api/client'
import { creerApercu, listerRdv, listerResumes, messageErreurBlob, pdf, supprimerResume, validerResume, type Resume } from '../../api/phase6'
import { Erreur } from '../../components/Etats'
import PageHeader from '../../components/PageHeader'
import { Badge } from '../../components/Pastille'
import { bouton, boutonIcone, boutonLeger, carte, champ, etiquette } from '../../components/ui'
import { cleJour, formatHeure, formatJourMois } from '../../lib/format'

const RUBRIQUES = ['parcours', 'symptomes', 'consultation'] as const

export default function ResumePdf() {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const etatNav = useLocation().state as { rdvId?: number; du?: string; au?: string } | null
  const rdvInitial = etatNav?.rdvId
  const [debut, setDebut] = useState(etatNav?.du ?? cleJour(new Date(Date.now() - 90 * 86_400_000)))
  const [fin, setFin] = useState(etatNav?.au ?? cleJour(new Date()))
  const [rubriques, setRubriques] = useState<string[]>(rdvInitial ? [...RUBRIQUES] : ['parcours', 'symptomes'])
  const [rdvId, setRdvId] = useState<number | ''>(rdvInitial ?? '')
  const [courant, setCourant] = useState<Resume | null>(null)
  const [url, setUrl] = useState<string | null>(null)
  const [erreur, setErreur] = useState('')

  const rdvs = useQuery({ queryKey: ['rdv-resume'], queryFn: listerRdv })
  const resumes = useQuery({ queryKey: ['resumes'], queryFn: listerResumes })
  useEffect(() => () => { if (url) URL.revokeObjectURL(url) }, [url])

  const afficher = (blob: Blob) => setUrl((ancien) => { if (ancien) URL.revokeObjectURL(ancien); return URL.createObjectURL(blob) })
  const echec = async (e: unknown) => setErreur((await messageErreurBlob(e)) ?? messageErreur(e))
  const maj = () => cache.invalidateQueries({ queryKey: ['resumes'] })

  const apercu = useMutation({
    mutationFn: async () => {
      const r = await creerApercu({ periodeDebut: debut, periodeFin: fin, rubriques, rendezVousId: rubriques.includes('consultation') && rdvId ? rdvId : undefined })
      return { r, blob: await pdf(r.id, true) }
    },
    onSuccess: ({ r, blob }) => { setCourant(r); afficher(blob); maj() }, onError: echec,
  })
  const valider = useMutation({
    mutationFn: async () => { const r = await validerResume(courant!.id); return { r, blob: await pdf(r.id, false) } },
    onSuccess: ({ r, blob }) => { setCourant(r); afficher(blob); maj(); cache.invalidateQueries({ queryKey: ['documents'] }) }, onError: echec,
  })
  const supprimer = useMutation({ mutationFn: (id: number) => supprimerResume(id), onSuccess: maj, onError: echec })
  const telecharger = useMutation({
    mutationFn: async (r: Resume) => {
      const a = document.createElement('a')
      a.href = URL.createObjectURL(await pdf(r.id, false))
      a.download = `resume-lumina-${r.periodeDebut}_${r.periodeFin}.pdf`
      a.click()
      URL.revokeObjectURL(a.href)
    }, onError: echec,
  })

  const basculer = (v: string) => setRubriques((l) => (l.includes(v) ? l.filter((x) => x !== v) : [...l, v]))
  const pret = rubriques.length > 0 && debut <= fin && (!rubriques.includes('consultation') || rdvId !== '')

  return (
    <>
      <PageHeader titre={t('resume_titre')} sousTitre={t('resume_sous')} />
      <div className="w-full space-y-4">
        {erreur && <Erreur message={erreur} />}

        <section className={`${carte} space-y-4`}>
          <div className="grid gap-4 sm:grid-cols-2">
            <label><span className={etiquette}>{t('du')}</span><input type="date" className={champ} value={debut} max={fin} onChange={(e) => setDebut(e.target.value)} /></label>
            <label><span className={etiquette}>{t('au')}</span><input type="date" className={champ} value={fin} min={debut} onChange={(e) => setFin(e.target.value)} /></label>
          </div>
          <fieldset className="space-y-2">
            <legend className={etiquette}>{t('rubriques')}</legend>
            {RUBRIQUES.map((r) => (
              <label key={r} className="flex items-center gap-2 text-sm text-slate-700">
                <input type="checkbox" className="size-4 accent-brand-600" checked={rubriques.includes(r)} onChange={() => basculer(r)} />{t(`rub_${r}`)}
              </label>
            ))}
          </fieldset>
          {rubriques.includes('consultation') && (
            <label className="block"><span className={etiquette}>{t('rdv_concerne')}</span>
              <select className={champ} value={rdvId} onChange={(e) => setRdvId(e.target.value ? Number(e.target.value) : '')}>
                <option value="">{t('choisir')}</option>
                {rdvs.data?.map((r) => <option key={r.id} value={r.id}>{formatJourMois(r.dateHeure)} · {formatHeure(r.dateHeure)} : {r.titre}</option>)}
              </select>
            </label>
          )}
          <div className="flex justify-end">
            <button type="button" className={bouton} disabled={!pret || apercu.isPending} onClick={() => { setErreur(''); apercu.mutate() }}>
              {t(apercu.isPending ? 'creation' : 'previsualiser')}
            </button>
          </div>
        </section>

        {url && courant && (
          <section className={`${carte} space-y-3`}>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="font-semibold text-slate-900">{t(courant.statut === 'apercu' ? 'apercu_non_valide' : 'resume_valide')}</h2>
              <a href={url} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1.5 text-sm text-brand-700 hover:underline"><ExternalLink size={15} />{t('ouvrir_onglet')}</a>
            </div>
            <iframe title={t('resume_titre')} src={url} className="h-[32rem] w-full rounded-xl border border-slate-200" />
            <div className="flex justify-end">
              {courant.statut === 'apercu'
                ? <button type="button" className={bouton} disabled={valider.isPending} onClick={() => { setErreur(''); valider.mutate() }}>{t('valider_coffre')}</button>
                : <button type="button" className={bouton} onClick={() => telecharger.mutate(courant)}><Download size={18} />{t('telecharger')}</button>}
            </div>
          </section>
        )}

        {(resumes.data?.length ?? 0) > 0 && (
          <section className={carte}>
            <h2 className="mb-2 font-semibold text-slate-900">{t('mes_resumes')}</h2>
            <ul className="divide-y divide-slate-100">
              {resumes.data!.map((r) => (
                <li key={r.id} className="flex flex-wrap items-center justify-between gap-3 py-3 text-sm">
                  <span className="text-slate-700">{formatJourMois(r.periodeDebut)} → {formatJourMois(r.periodeFin)}</span>
                  <span className="flex items-center gap-2">
                    <Badge ton={r.statut === 'valide' ? 'teal' : 'slate'}>{t(r.statut === 'valide' ? 'statut_valide' : 'statut_apercu')}</Badge>
                    {r.statut === 'valide'
                      ? <button type="button" className={boutonLeger} onClick={() => telecharger.mutate(r)}><Download size={16} />{t('telecharger')}</button>
                      : <button type="button" className={`${boutonIcone} hover:bg-rose-50 hover:text-rose-600`} aria-label={t('supprimer')} title={t('supprimer')}
                          onClick={() => supprimer.mutate(r.id)}><Trash2 size={16} /></button>}
                  </span>
                </li>
              ))}
            </ul>
          </section>
        )}
        <p className="text-center text-xs text-slate-400">{t('avertissement')}</p>
      </div>
    </>
  )
}
