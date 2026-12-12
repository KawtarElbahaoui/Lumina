import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Camera, Download, FileText, FolderOpen, Image as IconeImage, Search, Sparkles, Trash2, Upload } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { messageErreur } from '../../api/client'
import { envoyerDocument, listerDocuments, supprimerDocument, telechargerDocument, TYPES_DOCUMENT, type Doc } from '../../api/phase7'
import ConfirmerSuppression from '../../components/ConfirmerSuppression'
import { Chargement, Erreur, Vide } from '../../components/Etats'
import Modal from '../../components/Modal'
import PageHeader from '../../components/PageHeader'
import { Badge } from '../../components/Pastille'
import { bouton, boutonIcone, boutonLeger, carte, champ, etiquette } from '../../components/ui'
import { formatJourMois } from '../../lib/format'

const TAILLE_MAX = 8 * 1024 * 1024

export const taille = (octets: number) =>
  octets < 1024 * 1024 ? `${Math.max(1, Math.round(octets / 1024))} Ko` : `${(octets / 1024 / 1024).toFixed(1)} Mo`

export const IconeDocument = ({ doc, taille: t = 20 }: { doc: Pick<Doc, 'typeMime'>; taille?: number }) =>
  doc.typeMime.startsWith('image/') ? <IconeImage size={t} /> : <FileText size={t} />

export default function MesDocuments() {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const [saisie, setSaisie] = useState('')
  const [recherche, setRecherche] = useState('')
  const [type, setType] = useState('')
  const [suppression, setSuppression] = useState<Doc | null>(null)
  const [erreur, setErreur] = useState('')

  // Envoi : le fichier choisi ouvre un formulaire pour le nommer et le classer
  const [fichier, setFichier] = useState<File | null>(null)
  const [origine, setOrigine] = useState<'import' | 'photo'>('import')
  const [nom, setNom] = useState('')
  const [typeDoc, setTypeDoc] = useState('autre')
  const [dateDoc, setDateDoc] = useState('')
  const [description, setDescription] = useState('')
  const [erreurEnvoi, setErreurEnvoi] = useState('')
  const entreeFichier = useRef<HTMLInputElement>(null)
  const entreePhoto = useRef<HTMLInputElement>(null)

  useEffect(() => {
    const minuteur = setTimeout(() => setRecherche(saisie.trim()), 300)
    return () => clearTimeout(minuteur)
  }, [saisie])

  const documents = useQuery({ queryKey: ['documents', recherche, type], queryFn: () => listerDocuments(recherche, type) })
  const maj = () => cache.invalidateQueries({ queryKey: ['documents'] })

  function choisir(f: File | undefined, o: 'import' | 'photo') {
    if (!f) return
    setErreur(''); setErreurEnvoi('')
    if (f.size > TAILLE_MAX) { setErreur(t('doc_trop_gros')); return }
    setFichier(f); setOrigine(o)
    setNom(f.name.replace(/\.[A-Za-z0-9]{1,5}$/, '')); setTypeDoc('autre'); setDateDoc(''); setDescription('')
  }
  const fermerEnvoi = () => { setFichier(null); setErreurEnvoi('') }

  const envoi = useMutation({
    mutationFn: () => envoyerDocument(fichier!, { nom: nom.trim(), typeDocument: typeDoc, description: description.trim() || undefined, dateDocument: dateDoc || undefined }, origine),
    onSuccess: () => { fermerEnvoi(); maj() },
    onError: (e) => setErreurEnvoi(messageErreur(e)),
  })
  const telechargement = useMutation({ mutationFn: (d: Doc) => telechargerDocument(d), onError: (e) => setErreur(messageErreur(e)) })

  const [survol, setSurvol] = useState(false)
  const liste = documents.data ?? []

  return (
    <>
      <PageHeader titre={t('m_documents')} sousTitre={t('doc_sous')}>
        <Link to="/documents/resume" className={boutonLeger}><Sparkles size={16} />{t('resume_titre')}</Link>
        <button type="button" className={boutonLeger} onClick={() => entreePhoto.current?.click()}><Camera size={16} />{t('doc_photo')}</button>
        <button type="button" className={bouton} onClick={() => entreeFichier.current?.click()}><Upload size={16} />{t('doc_importer')}</button>
      </PageHeader>
      <input ref={entreeFichier} type="file" hidden accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
        onChange={(e) => { choisir(e.target.files?.[0], 'import'); e.target.value = '' }} />
      <input ref={entreePhoto} type="file" hidden accept="image/jpeg,image/png" capture="environment"
        onChange={(e) => { choisir(e.target.files?.[0], 'photo'); e.target.value = '' }} />

      <div className="space-y-5">
        {erreur && <Erreur message={erreur} />}

        <div role="button" tabIndex={0} aria-label={t('q12_deposer')}
          onClick={() => entreeFichier.current?.click()}
          onKeyDown={(e) => (e.key === 'Enter' || e.key === ' ') && entreeFichier.current?.click()}
          onDragOver={(e) => { e.preventDefault(); setSurvol(true) }}
          onDragLeave={() => setSurvol(false)}
          onDrop={(e) => { e.preventDefault(); setSurvol(false); choisir(e.dataTransfer.files?.[0], 'import') }}
          className={`flex cursor-pointer flex-col items-center gap-2 rounded-[2rem] border-2 border-dashed px-6 py-8 text-center transition ${survol ? 'scale-[1.01] border-brand-500 bg-brand-50' : 'border-brand-200 bg-white/60 hover:border-brand-400 hover:bg-white'}`}>
          <span className="flex size-14 items-center justify-center rounded-2xl btn-lumina text-white"><Upload size={24} /></span>
          <p className="text-lg font-bold text-slate-900">{t('q12_deposer')}</p>
          <p className="text-sm text-slate-500">{t('q12_formats')}</p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <label className="relative min-w-56 flex-1">
            <Search size={16} className="pointer-events-none absolute start-4 top-1/2 -translate-y-1/2 text-slate-400" />
            <input type="search" className="w-full rounded-2xl border border-white bg-white py-3 pe-4 ps-10 text-sm shadow-doux outline-none transition focus:border-brand-400 focus:ring-4 focus:ring-brand-100"
              value={saisie} maxLength={100} placeholder={t('doc_rechercher_ph')} aria-label={t('doc_rechercher')} onChange={(e) => setSaisie(e.target.value)} />
          </label>
        </div>
        <div className="flex flex-wrap gap-2" role="group" aria-label={t('type')}>
          {['', ...TYPES_DOCUMENT.filter((v) => v !== 'autre'), 'resume_personnel', 'autre'].map((v) => (
            <button key={v || 'tous'} type="button" aria-pressed={type === v} onClick={() => setType(v)}
              className={`rounded-full px-3.5 py-1.5 text-xs font-semibold transition ${type === v ? 'bg-ink text-white shadow-doux' : 'bg-white text-slate-600 ring-1 ring-slate-200 hover:ring-brand-300'}`}>
              {v === '' ? t('tous') : t(`doc_type_${v}`)}
            </button>
          ))}
        </div>

        {documents.isPending ? <Chargement /> : documents.isError ? <Erreur message={messageErreur(documents.error)} /> : liste.length === 0 ? (
          <Vide Icone={FolderOpen} titre={recherche || type ? t('doc_aucun_resultat') : t('doc_vide')}
            texte={recherche || type ? undefined : t('doc_vide_texte')} />
        ) : (
          <ul className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">
            {liste.map((d) => (
              <li key={d.id} className={`${carte} carte-vivante anim-entree group flex flex-col !p-5`}>
                <div className="flex items-start justify-between gap-3">
                  <span className={`flex size-14 shrink-0 items-center justify-center rounded-2xl text-white shadow-lg ${d.typeDocument === 'resume_personnel' ? 'bg-gradient-to-br from-teal-400 to-teal-700 shadow-teal-500/30' : 'bg-gradient-to-br from-brand-400 to-brand-700 shadow-brand-500/30'}`}><IconeDocument doc={d} /></span>
                  <Badge ton={d.typeDocument === 'resume_personnel' ? 'teal' : 'brand'}>{t(`doc_type_${d.typeDocument}`)}</Badge>
                </div>
                <Link to={`/documents/${d.id}`} className="mt-4 line-clamp-2 text-lg font-bold leading-snug text-slate-900 hover:text-brand-700">{d.nom}</Link>
                <p className="mt-1 text-sm text-slate-500">{formatJourMois(d.dateDocument ?? d.createdAt)} · {taille(d.tailleOctets)}</p>
                <div className="mt-5 flex items-center justify-between border-t border-slate-100 pt-3">
                  <Link to={`/documents/${d.id}`} className="inline-flex items-center gap-1.5 text-sm font-semibold text-brand-600 hover:text-brand-800"><FolderOpen size={16} />{t('doc_ouvrir')}</Link>
                  <div className="flex items-center gap-0.5">
                    <button type="button" className={boutonIcone} aria-label={t('doc_telecharger')} title={t('doc_telecharger')}
                      disabled={telechargement.isPending} onClick={() => telechargement.mutate(d)}><Download size={16} /></button>
                    <button type="button" className={`${boutonIcone} hover:bg-rose-50 hover:text-rose-600`} aria-label={t('supprimer')} title={t('supprimer')}
                      onClick={() => setSuppression(d)}><Trash2 size={16} /></button>
                  </div>
                </div>
              </li>
            ))}
          </ul>
        )}
      </div>

      <Modal ouvert={fichier !== null} titre={t('doc_ajouter')} onClose={fermerEnvoi}>
        <form className="space-y-4" onSubmit={(e) => { e.preventDefault(); setErreurEnvoi(''); envoi.mutate() }}>
          <p className="flex items-center gap-2 rounded-xl bg-slate-50 px-3 py-2 text-sm text-slate-600">
            <FileText size={16} className="shrink-0" /><span className="truncate">{fichier?.name}</span>
            <span className="ms-auto shrink-0 text-xs text-slate-400">{fichier ? taille(fichier.size) : ''}</span>
          </p>
          {erreurEnvoi && <Erreur message={erreurEnvoi} />}
          <label className="block"><span className={etiquette}>{t('doc_nom')}</span>
            <input className={champ} required maxLength={255} value={nom} onChange={(e) => setNom(e.target.value)} />
          </label>
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block"><span className={etiquette}>{t('type')}</span>
              <select className={champ} value={typeDoc} onChange={(e) => setTypeDoc(e.target.value)}>
                {TYPES_DOCUMENT.map((v) => <option key={v} value={v}>{t(`doc_type_${v}`)}</option>)}
              </select>
            </label>
            <label className="block"><span className={etiquette}>{t('doc_date')}</span>
              <input type="date" className={champ} value={dateDoc} onChange={(e) => setDateDoc(e.target.value)} />
            </label>
          </div>
          <label className="block"><span className={etiquette}>{t('description')}</span>
            <textarea className={champ} rows={3} maxLength={2000} value={description} onChange={(e) => setDescription(e.target.value)} />
          </label>
          <div className="flex justify-end gap-2">
            <button type="button" className={boutonLeger} onClick={fermerEnvoi}>{t('annuler')}</button>
            <button type="submit" className={bouton} disabled={envoi.isPending || nom.trim() === ''}>{t('doc_envoyer')}</button>
          </div>
        </form>
      </Modal>

      <ConfirmerSuppression ouvert={suppression !== null} onClose={() => setSuppression(null)}
        onConfirmer={async () => { await supprimerDocument(suppression!.id); await maj() }} />
    </>
  )
}
