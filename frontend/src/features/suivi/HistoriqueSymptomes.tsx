import { useQuery } from '@tanstack/react-query'
import { ArrowLeft, ClipboardList } from 'lucide-react'
import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useSearchParams } from 'react-router-dom'
import { messageErreur } from '../../api/client'
import { chargerSymptomes } from '../../api/suivi'
import type { Symptome } from '../../api/types'
import { Chargement, Erreur, Vide } from '../../components/Etats'
import PageHeader from '../../components/PageHeader'
import { boutonLeger, carte, champ, etiquette } from '../../components/ui'
import { TYPES_SYMPTOME } from '../../lib/symptomes'
import DetailSymptome, { LigneSymptome } from './DetailSymptome'
import MenuAjout from './MenuAjout'

const PAGE = 20

/** Historique complet : filtres par type, periode et etat (en cours / termine), fiche detaillee de chaque declaration. */
export default function HistoriqueSymptomes() {
  const { t } = useTranslation()
  const [params, setParams] = useSearchParams()
  const type = params.get('type') ?? ''
  const du = params.get('du') ?? ''
  const au = params.get('au') ?? ''
  const etat = params.get('etat') ?? ''
  const incomplet = params.get('incomplet') === '1'
  const [ouvert, setOuvert] = useState<Symptome | null>(null)
  const [visibles, setVisibles] = useState(PAGE)

  const maj = (cle: string, valeur: string) => {
    const p = new URLSearchParams(params)
    if (valeur) p.set(cle, valeur); else p.delete(cle)
    setParams(p, { replace: true })
    setVisibles(PAGE)
  }

  const donnees = useQuery({ queryKey: ['symptomes', 'historique', du, au, type], queryFn: () => chargerSymptomes(du || undefined, au || undefined, type) })
  const liste = useMemo(() => (donnees.data ?? []).filter((s) =>
    (etat === '' || (etat === 'en_cours') === !!s.enCours) && (!incomplet || (!(s.typeSymptome === 'autre' && s.typeAutre === 'Humeur') && (s.intensite == null || s.zoneCorporelleId == null)))), [donnees.data, etat, incomplet])
  const ouvertFrais = ouvert ? (donnees.data?.find((s) => s.id === ouvert.id) ?? null) : null

  return (
    <>
      <PageHeader titre={t('s9_hist_titre')} sousTitre={t('s9_hist_sous')}>
        <Link to="/suivi" className={boutonLeger}><ArrowLeft size={16} className="rtl:-scale-x-100" />{t('m_suivi')}</Link>
        <MenuAjout />
      </PageHeader>

      <section className={`${carte} mb-5 grid gap-4 sm:grid-cols-2 lg:grid-cols-4`} aria-label={t('s9_filtres')}>
        <label><span className={etiquette}>{t('type')}</span>
          <select className={champ} value={type} onChange={(e) => maj('type', e.target.value)}>
            <option value="">{t('s9_tous')}</option>
            {TYPES_SYMPTOME.map((v) => <option key={v} value={v}>{t(v)}</option>)}
          </select></label>
        <label><span className={etiquette}>{t('s9_f_etat')}</span>
          <select className={champ} value={etat} onChange={(e) => maj('etat', e.target.value)}>
            <option value="">{t('s9_tous')}</option>
            <option value="en_cours">{t('s9_f_en_cours')}</option>
            <option value="termine">{t('s9_f_termine')}</option>
          </select></label>
        <label><span className={etiquette}>{t('du')}</span>
          <input type="date" className={champ} value={du} max={au || undefined} onChange={(e) => maj('du', e.target.value)} /></label>
        <label><span className={etiquette}>{t('au')}</span>
          <input type="date" className={champ} value={au} min={du || undefined} onChange={(e) => maj('au', e.target.value)} /></label>
        <label className="flex items-center gap-2 text-sm text-slate-700 sm:col-span-2">
          <input type="checkbox" checked={incomplet} onChange={(e) => maj('incomplet', e.target.checked ? '1' : '')} />{t('s9_filtre_incomplet')}
        </label>
        {(type || etat || du || au || incomplet) && (
          <button type="button" className={`${boutonLeger} sm:col-span-2 lg:col-span-2`} onClick={() => { setParams({}, { replace: true }); setVisibles(PAGE) }}>{t('s9_effacer_filtres')}</button>
        )}
      </section>

      {donnees.isPending && <Chargement />}
      {donnees.isError && <Erreur message={messageErreur(donnees.error)} />}
      {donnees.data && liste.length === 0 && <Vide Icone={ClipboardList} titre={t('s9_hist_vide')} texte={t('s9_hist_vide_texte')} />}
      {liste.length > 0 && (
        <section className={carte}>
          <p className="mb-2 text-sm text-slate-500">{t('s9_hist_nombre', { n: liste.length })}</p>
          <ul className="divide-y divide-slate-100">{liste.slice(0, visibles).map((s) => <LigneSymptome key={s.id} s={s} onOuvrir={setOuvert} />)}</ul>
          {visibles < liste.length && (
            <div className="mt-4 text-center"><button type="button" className={boutonLeger} onClick={() => setVisibles((v) => v + PAGE)}>{t('voir_plus')}</button></div>
          )}
        </section>
      )}
      <DetailSymptome symptome={ouvertFrais} onClose={() => setOuvert(null)} />
    </>
  )
}
