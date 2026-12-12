import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AlertTriangle, ArrowLeft, CheckCircle2, Info } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation, useParams } from 'react-router-dom'
import { messageErreur } from '../../api/client'
import { confirmerOcr, derniereLectureOcr, lireDocument, rejeterOcr, type DonneesOcr, type Ocr } from '../../api/phase7'
import { Chargement, Erreur } from '../../components/Etats'
import PageHeader from '../../components/PageHeader'
import { Badge } from '../../components/Pastille'
import { bouton, boutonLeger, carte, champ, etiquette } from '../../components/ui'
import { formatHeure, formatJourMois } from '../../lib/format'
import { ApercuFichier } from './DocumentDetail'

/**
 * Verification d'une lecture OCR. Rien n'est definitif tant que la patiente n'a pas confirme.
 * Les champs douteux sont surlignes. Lumina ne cree aucune ordonnance ni aucun rappel a partir de ce texte.
 */
export default function CorrectionOcr() {
  const { t } = useTranslation()
  const id = Number(useParams().id)
  const avertissement = (useLocation().state as { avertissement?: string | null } | null)?.avertissement ?? null
  const doc = useQuery({ queryKey: ['document', id], queryFn: () => lireDocument(id), enabled: Number.isInteger(id) })
  const lecture = useQuery({ queryKey: ['ocr', id], queryFn: () => derniereLectureOcr(id), enabled: Number.isInteger(id) })

  const entete = (
    <PageHeader titre={t('ocr_correction_titre')} sousTitre={doc.data?.nom}>
      <Link to={`/documents/${id}`} className={boutonLeger}><ArrowLeft size={16} className="rtl:-scale-x-100" />{t('doc_retour')}</Link>
    </PageHeader>
  )
  if (doc.isPending || lecture.isPending) return <>{entete}<Chargement /></>
  if (doc.isError) return <>{entete}<Erreur message={messageErreur(doc.error)} /></>
  if (lecture.isError) return <>{entete}<Erreur message={messageErreur(lecture.error)} /></>
  if (!lecture.data) return <>{entete}<Erreur message={t('ocr_aucune')} /></>

  return (
    <>
      {entete}
      <div className="grid gap-5 lg:grid-cols-2">
        <section className={carte}><ApercuFichier doc={doc.data} /></section>
        <Formulaire key={lecture.data.id} ocr={lecture.data} docId={id} avertissement={avertissement} />
      </div>
    </>
  )
}

const vide: DonneesOcr = { date: null, professionnel: null, texte: null }

function Formulaire({ ocr, docId, avertissement }: { ocr: Ocr; docId: number; avertissement: string | null }) {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const source = ocr.donneesCorrigees ?? ocr.donneesExtraites ?? vide
  const [date, setDate] = useState(source.date ?? '')
  const [pro, setPro] = useState(source.professionnel ?? '')
  const [texte, setTexte] = useState(source.texte ?? '')
  const [erreur, setErreur] = useState('')
  const modifiable = ocr.statut === 'a_verifier'
  const douteux = (c: string) => modifiable && ocr.champsIncertains.includes(c)
  const maj = () => { cache.invalidateQueries({ queryKey: ['ocr', docId] }) }

  const confirmation = useMutation({
    mutationFn: () => confirmerOcr(ocr.id, { date: date || null, professionnel: pro.trim() || null, texte: texte.trim() || null }),
    onSuccess: maj, onError: (e) => setErreur(messageErreur(e)),
  })
  const rejet = useMutation({ mutationFn: () => rejeterOcr(ocr.id), onSuccess: maj, onError: (e) => setErreur(messageErreur(e)) })

  const style = (c: string) => (douteux(c) ? `${champ} !border-amber-400 !bg-amber-50 focus:!ring-amber-100` : champ)
  const aVerifier = (c: string) => douteux(c) && <Badge ton="amber">{t('ocr_a_verifier')}</Badge>

  return (
    <form className={`${carte} space-y-4`} onSubmit={(e) => { e.preventDefault(); setErreur(''); confirmation.mutate() }}>
      {modifiable ? (
        <p className="flex gap-3 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">
          <AlertTriangle size={18} className="mt-0.5 shrink-0" /><span>{t('ocr_avertissement')}</span>
        </p>
      ) : (
        <p role="status" className={`flex items-center gap-2 rounded-xl p-3 text-sm ${ocr.statut === 'confirmee' ? 'bg-teal-50 text-teal-800' : 'bg-slate-100 text-slate-600'}`}>
          {ocr.statut === 'confirmee' ? <CheckCircle2 size={18} /> : <Info size={18} />}
          {t(`ocr_statut_${ocr.statut}`)}{ocr.dateConfirmation ? ` (${formatJourMois(ocr.dateConfirmation)} ${formatHeure(ocr.dateConfirmation)})` : ''}
        </p>
      )}
      {avertissement && modifiable && <p role="status" className="rounded-xl bg-brand-50 p-3 text-sm text-brand-800">{avertissement}</p>}
      {erreur && <Erreur message={erreur} />}

      <label className="block">
        <span className={`${etiquette} flex items-center gap-2`}>{t('doc_date')} {aVerifier('date')}</span>
        <input type="date" className={style('date')} value={date} disabled={!modifiable} onChange={(e) => setDate(e.target.value)} />
      </label>
      <label className="block">
        <span className={`${etiquette} flex items-center gap-2`}>{t('ocr_professionnel')} {aVerifier('professionnel')}</span>
        <input className={style('professionnel')} maxLength={200} value={pro} disabled={!modifiable} dir="auto" onChange={(e) => setPro(e.target.value)} />
      </label>
      <label className="block">
        <span className={`${etiquette} flex items-center gap-2`}>{t('ocr_texte')} {aVerifier('texte')}</span>
        <textarea className={style('texte')} rows={12} maxLength={20000} value={texte} disabled={!modifiable} dir="auto" onChange={(e) => setTexte(e.target.value)} />
      </label>
      <p className="text-xs text-slate-500">{t('ocr_aucune_prescription')}</p>

      {modifiable && (
        <div className="flex flex-wrap justify-end gap-2">
          <button type="button" className={boutonLeger} disabled={rejet.isPending} onClick={() => { setErreur(''); rejet.mutate() }}>{t('ocr_rejeter')}</button>
          <button type="submit" className={bouton} disabled={confirmation.isPending}>{t('ocr_confirmer')}</button>
        </div>
      )}
    </form>
  )
}
