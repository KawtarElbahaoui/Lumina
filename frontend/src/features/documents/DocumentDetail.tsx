import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ArrowLeft, Download, ScanText, ShieldCheck, Trash2 } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { messageErreur } from '../../api/client'
import { changerConsentement, lireConsentements } from '../../api/phase6'
import {
  derniereLectureOcr, fichierDocument, lancerOcr, lireDocument, modifierDocument, supprimerDocument, telechargerDocument,
  TYPES_DOCUMENT, type Doc,
} from '../../api/phase7'
import ConfirmerSuppression from '../../components/ConfirmerSuppression'
import { Chargement, Erreur } from '../../components/Etats'
import PageHeader from '../../components/PageHeader'
import { Badge } from '../../components/Pastille'
import { bouton, boutonLeger, carte, champ, etiquette } from '../../components/ui'
import { formatJourMois } from '../../lib/format'
import { taille } from './MesDocuments'

/** Affiche le fichier du coffre-fort. Il est lu avec le jeton de la patiente, jamais par une adresse publique. */
export function ApercuFichier({ doc }: { doc: Doc }) {
  const { t } = useTranslation()
  const fichier = useQuery({ queryKey: ['fichier', doc.id], queryFn: () => fichierDocument(doc.id, true), staleTime: 5 * 60_000 })
  const url = useMemo(() => (fichier.data ? URL.createObjectURL(fichier.data) : null), [fichier.data])
  useEffect(() => () => { if (url) URL.revokeObjectURL(url) }, [url])

  if (fichier.isError) return <Erreur message={messageErreur(fichier.error)} />
  if (!url) return <div className="h-96 animate-pulse rounded-xl bg-slate-200/70" role="status" aria-label={t('chargement')} />
  return doc.typeMime.startsWith('image/')
    ? <img src={url} alt={doc.nom} className="max-h-[70vh] w-full rounded-xl bg-slate-50 object-contain" />
    : <iframe src={url} title={doc.nom} className="h-[70vh] w-full rounded-xl border border-slate-200 bg-white" />
}

export default function DocumentDetail() {
  const { t } = useTranslation()
  const id = Number(useParams().id)
  const navigate = useNavigate()
  const cache = useQueryClient()
  const [suppression, setSuppression] = useState(false)
  const [erreur, setErreur] = useState('')
  const [info, setInfo] = useState('')

  const doc = useQuery({ queryKey: ['document', id], queryFn: () => lireDocument(id), enabled: Number.isInteger(id) })
  const consentements = useQuery({ queryKey: ['consentements'], queryFn: lireConsentements })
  const lecture = useQuery({ queryKey: ['ocr', id], queryFn: () => derniereLectureOcr(id), enabled: Number.isInteger(id) })

  if (doc.isPending) return <Chargement />
  if (doc.isError) return <Erreur message={messageErreur(doc.error)} />
  const d = doc.data
  const estResume = d.typeDocument === 'resume_personnel'
  const ocrAutorise = consentements.data?.ocr === true
  const echec = (e: unknown) => { setInfo(''); setErreur(messageErreur(e)) }
  const maj = () => { cache.invalidateQueries({ queryKey: ['documents'] }); cache.invalidateQueries({ queryKey: ['document', id] }) }

  return (
    <>
      <PageHeader titre={d.nom} sousTitre={`${t(`doc_type_${d.typeDocument}`)} · ${taille(d.tailleOctets)}`}>
        <Link to="/documents" className={boutonLeger}><ArrowLeft size={16} className="rtl:-scale-x-100" />{t('m_documents')}</Link>
      </PageHeader>
      {erreur && <div className="mb-4"><Erreur message={erreur} /></div>}
      {info && <p role="status" className="mb-4 rounded-2xl border border-brand-200 bg-brand-50 px-5 py-4 text-sm text-brand-800">{info}</p>}

      <div className="grid gap-4 lg:grid-cols-2">
        <section className={carte}><ApercuFichier doc={d} /></section>

        <div className="space-y-5">
          <FormulaireInfos key={`${d.id}-${d.nom}-${d.typeDocument}`} doc={d} estResume={estResume}
            onErreur={echec} onEnregistre={() => { setErreur(''); setInfo(t('fait')); maj() }} />

          <section className={`${carte} flex flex-wrap gap-2`}>
            <button type="button" className={boutonLeger} onClick={() => telechargerDocument(d).catch(echec)}><Download size={16} />{t('doc_telecharger')}</button>
            <button type="button" className={`${boutonLeger} !text-rose-700 hover:!bg-rose-50`} onClick={() => setSuppression(true)}><Trash2 size={16} />{t('supprimer')}</button>
          </section>

          {!estResume && (
            <section className={`${carte} space-y-3`}>
              <h2 className="flex items-center gap-2 font-semibold text-slate-900"><ScanText size={20} className="text-brand-600" />{t('ocr_titre')}</h2>
              <p className="text-sm text-slate-600">{t('ocr_intro')}</p>
              {consentements.isPending || lecture.isPending ? null : !ocrAutorise ? (
                <ConsentementOcr onErreur={echec} />
              ) : (
                <LectureOcr docId={d.id} statut={lecture.data?.statut ?? null} onErreur={echec}
                  onTermine={(avertissement) => { cache.invalidateQueries({ queryKey: ['ocr', id] }); navigate(`/documents/${d.id}/ocr`, { state: { avertissement } }) }} />
              )}
            </section>
          )}
        </div>
      </div>

      <ConfirmerSuppression ouvert={suppression} onClose={() => setSuppression(false)}
        onConfirmer={async () => { await supprimerDocument(d.id); await cache.invalidateQueries({ queryKey: ['documents'] }); cache.invalidateQueries({ queryKey: ['resumes'] }); navigate('/documents') }} />
    </>
  )
}

function FormulaireInfos({ doc, estResume, onErreur, onEnregistre }: {
  doc: Doc; estResume: boolean; onErreur: (e: unknown) => void; onEnregistre: () => void
}) {
  const { t } = useTranslation()
  const [nom, setNom] = useState(doc.nom)
  const [type, setType] = useState(estResume ? 'autre' : doc.typeDocument)
  const [categorie, setCategorie] = useState(doc.categorie ?? '')
  const [description, setDescription] = useState(doc.description ?? '')
  const [date, setDate] = useState(doc.dateDocument ?? '')
  const enregistrement = useMutation({
    mutationFn: () => modifierDocument(doc.id, {
      nom: nom.trim(), typeDocument: type, categorie: categorie.trim() || undefined,
      description: description.trim() || undefined, dateDocument: date || undefined,
    }),
    onSuccess: onEnregistre, onError: onErreur,
  })
  return (
    <form className={`${carte} space-y-4`} onSubmit={(e) => { e.preventDefault(); enregistrement.mutate() }}>
      <h2 className="font-semibold text-slate-900">{t('doc_infos')}</h2>
      <label className="block"><span className={etiquette}>{t('doc_nom')}</span>
        <input className={champ} required maxLength={255} value={nom} onChange={(e) => setNom(e.target.value)} />
      </label>
      <div className="grid gap-4 sm:grid-cols-2">
        <label className="block"><span className={etiquette}>{t('type')}</span>
          {estResume
            ? <span className="mt-1.5 block"><Badge ton="teal">{t('doc_type_resume_personnel')}</Badge></span>
            : <select className={champ} value={type} onChange={(e) => setType(e.target.value)}>
                {TYPES_DOCUMENT.map((v) => <option key={v} value={v}>{t(`doc_type_${v}`)}</option>)}
              </select>}
        </label>
        <label className="block"><span className={etiquette}>{t('doc_date')}</span>
          <input type="date" className={champ} value={date} onChange={(e) => setDate(e.target.value)} />
        </label>
      </div>
      <label className="block"><span className={etiquette}>{t('doc_categorie')}</span>
        <input className={champ} maxLength={100} value={categorie} onChange={(e) => setCategorie(e.target.value)} />
      </label>
      <label className="block"><span className={etiquette}>{t('description')}</span>
        <textarea className={champ} rows={3} maxLength={2000} value={description} onChange={(e) => setDescription(e.target.value)} />
      </label>
      <p className="text-xs text-slate-400">{t('doc_ajoute_le', { date: formatJourMois(doc.createdAt) })}</p>
      <div className="flex justify-end">
        <button type="submit" className={bouton} disabled={enregistrement.isPending || nom.trim() === ''}>{t('enregistrer')}</button>
      </div>
    </form>
  )
}

function ConsentementOcr({ onErreur }: { onErreur: (e: unknown) => void }) {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const accord = useMutation({
    mutationFn: () => changerConsentement('ocr', true),
    onSuccess: () => cache.invalidateQueries({ queryKey: ['consentements'] }), onError: onErreur,
  })
  return (
    <div className="space-y-3 rounded-xl bg-slate-50 p-4">
      <p className="flex items-center gap-2 text-sm font-semibold text-slate-900"><ShieldCheck size={18} className="text-brand-600" />{t('consent_titre')}</p>
      <p className="text-sm text-slate-600">{t('ocr_consent_txt')}</p>
      <button type="button" className={bouton} disabled={accord.isPending} onClick={() => accord.mutate()}>{t('ocr_consent_ok')}</button>
    </div>
  )
}

function LectureOcr({ docId, statut, onTermine, onErreur }: {
  docId: number; statut: 'a_verifier' | 'confirmee' | 'rejetee' | null; onTermine: (avertissement: string | null) => void; onErreur: (e: unknown) => void
}) {
  const { t } = useTranslation()
  const lancer = useMutation({ mutationFn: () => lancerOcr(docId), onSuccess: (o) => onTermine(o.avertissement), onError: onErreur })
  return (
    <div className="space-y-3">
      {statut && <p className="text-sm text-slate-600">{t(`ocr_statut_${statut}`)}</p>}
      <div className="flex flex-wrap gap-2">
        {statut && <Link to={`/documents/${docId}/ocr`} className={boutonLeger}>{t(statut === 'a_verifier' ? 'ocr_verifier' : 'ocr_voir')}</Link>}
        {statut !== 'confirmee' && (
          <button type="button" className={bouton} disabled={lancer.isPending} onClick={() => lancer.mutate()}>
            <ScanText size={16} />{t(lancer.isPending ? 'ocr_en_cours' : statut ? 'ocr_relancer' : 'ocr_lancer')}
          </button>
        )}
      </div>
    </div>
  )
}

