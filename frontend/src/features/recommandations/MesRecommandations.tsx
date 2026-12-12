import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CalendarDays, ExternalLink, Globe, HeartHandshake, Loader2, MapPin, Phone, RefreshCw, Search, Stethoscope } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { api, baseURL, messageErreur } from '../../api/client'
import { actualiserRecommandations, listerRecommandations } from '../../api/phase8'
import { Chargement, Erreur, Vide } from '../../components/Etats'
import PageHeader from '../../components/PageHeader'
import VisuelRecommandation from './VisuelRecommandation'
import { Badge } from '../../components/Pastille'
import { carte } from '../../components/ui'
import { formatDate } from '../../i18n'

const CATEGORIES = ['medecin_specialiste', 'evenement', 'association']

type Profil = { ville?: string | null; region?: string | null }

/**
 * Contenus verifies uniquement (source fiable, non expires) : la date de mise a jour et le lien officiel
 * sont toujours affiches. Aucun conseil medical n'est produit ici.
 */
export default function MesRecommandations() {
  const { t } = useTranslation()
  const profil = useQuery({ queryKey: ['profil'], queryFn: async () => (await api.get<Profil>('/profil')).data })
  const [saisie, setSaisie] = useState('')
  const [q, setQ] = useState('')
  const [categorie, setCategorie] = useState('')
  useEffect(() => {
    const m = setTimeout(() => setQ(saisie.trim()), 300)
    return () => clearTimeout(m)
  }, [saisie])

  const lieu = [profil.data?.ville, profil.data?.region].filter(Boolean).join(', ')
  // La zone vient du profil, cote serveur : elle ne filtre rien, elle sert seulement a classer (meme ville, meme region, puis le reste).
  const liste = useQuery({
    queryKey: ['recommandations', lieu, categorie, q],
    queryFn: () => listerRecommandations({ categorie, q }),
    enabled: !!profil.data || profil.isError,
  })
  const donnees = liste.data ?? []

  // A l'ouverture : le serveur cherche de nouveaux evenements sur le web (au plus une fois par jour et par requete)
  const cache = useQueryClient()
  const web = useMutation({
    mutationFn: actualiserRecommandations,
    onSuccess: (r) => { if (r.ajoutes > 0) cache.invalidateQueries({ queryKey: ['recommandations'] }) },
  })
  const lance = useRef(false)
  useEffect(() => {
    if ((profil.data || profil.isError) && !lance.current) {
      lance.current = true
      web.mutate()
    }
  }, [profil.data, profil.isError, web])

  return (
    <>
      <PageHeader titre={t('m_recommandations')} sousTitre={t('rec_sous')} />

      <div className="mb-3 flex flex-wrap items-center gap-3">
        <label className="relative min-w-56 flex-1">
          <Search size={16} className="pointer-events-none absolute start-4 top-1/2 -translate-y-1/2 text-slate-400" />
          <input className="w-full rounded-2xl border border-white bg-white py-3 pe-4 ps-10 text-sm shadow-doux outline-none transition focus:border-brand-400 focus:ring-4 focus:ring-brand-100"
            placeholder={t('rec_rechercher')} aria-label={t('rec_rechercher')} value={saisie} onChange={(e) => setSaisie(e.target.value)} />
        </label>
      </div>
      <div className="mb-4 flex flex-wrap gap-2" role="group" aria-label={t('rec_categorie')}>
        {['', ...CATEGORIES].map((c) => (
          <button key={c || 'toutes'} type="button" aria-pressed={categorie === c} onClick={() => setCategorie(c)}
            className={`rounded-full px-3.5 py-1.5 text-xs font-semibold transition ${categorie === c ? 'bg-ink text-white shadow-doux' : 'bg-white text-slate-600 ring-1 ring-slate-200 hover:ring-brand-300'}`}>
            {c === '' ? t('rec_toutes') : t(`rec_cat_${c}`)}
          </button>
        ))}
      </div>

      <div className="mb-4 space-y-1 text-sm text-slate-500" aria-live="polite">
        {web.isPending && <p className="flex items-center gap-2"><Loader2 size={15} className="animate-spin text-brand-500" />{t('q13_recherche')}</p>}
        {web.data?.etat === 'non_configure' && <p>{t('q13_web_non_active')}</p>}
        {(web.data?.etat === 'erreur' || web.isError) && <p>{t('q13_web_erreur')}</p>}
      </div>

      {liste.isLoading && <Chargement />}
      {liste.error && <Erreur message={messageErreur(liste.error)} />}
      {liste.data && donnees.length === 0 && <Vide Icone={HeartHandshake} titre={t('rec_vide')} texte={t('rec_vide_texte')} />}

      <ul className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,22rem),1fr))] gap-4">
        {donnees.map((r) => (
          <li key={`${r.origine}-${r.id}`} className={`${carte} carte-vivante anim-entree flex flex-col overflow-hidden !p-0`}>
            <VisuelRecommandation id={r.id} categorie={r.categorie} specialite={r.specialite} imageUrl={`${baseURL}/images-reco/${r.origine}/${r.id}`} legende={t(`rec_cat_${r.categorie}`)} />
            <div className="flex flex-1 flex-col p-6">
            <div className="flex items-start gap-3">
              <span className="flex size-12 shrink-0 items-center justify-center rounded-2xl bg-gradient-to-br from-brand-50 to-brand-100 text-brand-600">
                {r.categorie === 'medecin_specialiste' ? <Stethoscope size={20} /> : r.categorie === 'evenement' ? <CalendarDays size={20} /> : <HeartHandshake size={20} />}
              </span>
              <div className="min-w-0">
                <h3 className="text-lg font-bold leading-snug text-slate-900">{r.titre}</h3>
                <p className="mt-1 flex flex-wrap items-center gap-2"><Badge ton="brand">{t(`rec_cat_${r.categorie}`)}</Badge>
                  {r.specialite && <Badge ton="teal">{r.specialite}</Badge>}
                  {r.zone === 0 && <Badge ton="teal"><MapPin size={11} className="me-1" />{t('q13_ma_ville')}</Badge>}
                  {r.zone === 1 && <Badge ton="slate"><MapPin size={11} className="me-1" />{t('q13_ma_region')}</Badge>}
                  {r.origine === 'web' && <Badge ton="amber"><Globe size={11} className="me-1" />{t('q13_web')}</Badge>}</p>
              </div>
            </div>
            <p className="mt-3 whitespace-pre-line text-sm text-slate-600">{r.contenu}</p>
            {r.origine === 'web' && <p className="mt-3 rounded-xl bg-lueur-100/60 px-3 py-2 text-xs text-slate-700">{t('q13_web_note')}</p>}
            {r.conditions && <p className="mt-2 text-sm text-slate-500">{t('rec_conditions')} : {r.conditions}</p>}
            <ul className="mt-3 space-y-1 text-sm text-slate-600">
              {(r.adresse || r.ville) && <li className="flex items-center gap-2"><MapPin size={14} className="shrink-0 text-slate-400" />{[r.adresse, r.ville].filter(Boolean).join(', ')}</li>}
              {r.coordonnees && <li className="flex items-center gap-2"><Phone size={14} className="shrink-0 text-slate-400" />{r.coordonnees}</li>}
              {r.dateDebut && <li className="flex items-center gap-2"><CalendarDays size={14} className="shrink-0 text-slate-400" />{formatDate(r.dateDebut, r.origine !== 'web')}</li>}
            </ul>
            <div className="mt-auto flex flex-wrap items-center justify-between gap-2 pt-4 text-xs text-slate-400">
              <span className="inline-flex items-center gap-1"><RefreshCw size={12} />{r.origine === 'web' ? t('q13_trouve_le') : t('rec_maj')} {formatDate(r.dateMiseAJour)} · {r.sourceNom}</span>
              {r.lienOfficiel && (
                <a href={r.lienOfficiel} target="_blank" rel="noopener noreferrer" className="inline-flex items-center gap-1 font-medium text-brand-700 hover:underline">
                  {r.origine === 'web' ? t('q13_ouvrir_source') : t('rec_lien')}<ExternalLink size={12} />
                </a>
              )}
            </div>
            </div>
          </li>
        ))}
      </ul>
    </>
  )
}
