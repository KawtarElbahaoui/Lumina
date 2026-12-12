import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Bell, CheckCheck, Pill, Settings } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { messageErreur } from '../../api/client'
import { changerReglageRappel, groupeNotif, GROUPES_NOTIF, lireReglageRappel, listerNotifications, type GroupeNotif } from '../../api/phase8'
import { Chargement, Erreur, Vide } from '../../components/Etats'
import Segments from '../../components/Segments'
import PageHeader from '../../components/PageHeader'
import { bouton, boutonLeger, carte, champ, etiquette } from '../../components/ui'
import ItemNotification, { useActionsNotif } from './ItemNotification'

/** Delai (en jours) avant le rappel d'une notification non lue, et nombre maximal de rappels. */
function ReglageRappel() {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const reglage = useQuery({ queryKey: ['notifications', 'reglage'], queryFn: lireReglageRappel })
  const [delai, setDelai] = useState(3)
  const [max, setMax] = useState(2)
  const [info, setInfo] = useState('')
  const [erreur, setErreur] = useState('')
  useEffect(() => { if (reglage.data) { setDelai(reglage.data.delaiJours); setMax(reglage.data.maxRappels) } }, [reglage.data])
  const envoi = useMutation({
    mutationFn: () => changerReglageRappel({ delaiJours: delai, maxRappels: max }),
    onSuccess: async () => { setErreur(''); setInfo(t('s9_n_regl_ok')); await cache.invalidateQueries({ queryKey: ['notifications', 'reglage'] }) },
    onError: (e) => { setInfo(''); setErreur(messageErreur(e)) },
  })
  return (
    <section className={`${carte} bg-gradient-to-br from-white to-brand-50`} aria-labelledby="t-regl">
      <h2 id="t-regl" className="font-semibold text-slate-900">{t('s9_n_regl_titre')}</h2>
      <p className="mt-1 text-sm text-slate-500">{t('s9_n_regl_aide')}</p>
      {erreur && <div className="mt-3"><Erreur message={erreur} /></div>}
      <div className="mt-4 grid gap-4">
        <label><span className={etiquette}>{t('s9_n_regl_delai')}</span>
          <input type="number" min={1} max={30} className={champ} value={delai} onChange={(e) => setDelai(Number(e.target.value))} /></label>
        <label><span className={etiquette}>{t('s9_n_regl_max')}</span>
          <input type="number" min={0} max={5} className={champ} value={max} onChange={(e) => setMax(Number(e.target.value))} /></label>
        <button type="button" className={bouton} disabled={envoi.isPending || delai < 1 || delai > 30 || max < 0 || max > 5} onClick={() => envoi.mutate()}>{t('enregistrer')}</button>
      </div>
      {info && <p role="status" className="mt-3 text-sm text-teal-700">{info}</p>}
    </section>
  )
}

export default function Notifications() {
  const { t } = useTranslation()
  const [nonLues, setNonLues] = useState(false)
  const [groupe, setGroupe] = useState<GroupeNotif | ''>('')
  const [erreur, setErreur] = useState('')
  const actions = useActionsNotif((e) => setErreur(messageErreur(e)))

  // Rafraichissement toutes les minutes : une notification arrivee reste visible ici meme si le push a echoue
  const liste = useQuery({ queryKey: ['notifications', 'page', nonLues], queryFn: () => listerNotifications(nonLues), refetchInterval: 60_000 })
  const donnees = (liste.data ?? []).filter((n) => groupe === '' || groupeNotif(n.categorie) === groupe)
  const nbNonLues = (liste.data ?? []).filter((n) => !n.lue).length

  return (
    <>
      <PageHeader titre={t('n8_titre')} sousTitre={t('n8_sous')}>
        <Link to="/rappels-medicaments" className={boutonLeger}><Pill size={16} />{t('rap_titre')}</Link>
        <Link to="/parametres" className={boutonLeger}><Settings size={16} />{t('n8_reglages')}</Link>
        <button type="button" className={boutonLeger} disabled={nbNonLues === 0 || actions.tout.isPending} onClick={() => actions.tout.mutate()}>
          <CheckCheck size={16} />{t('n8_tout_lu')}
        </button>
      </PageHeader>

      <div className="grid items-start gap-4 xl:grid-cols-[minmax(0,1fr)_22rem]">
        <div>
          <div className="mb-4 flex flex-wrap items-center gap-3">
            <Segments etiquette={t('n8_filtre')} valeur={nonLues ? 'non' : 'toutes'} onChange={(v) => setNonLues(v === 'non')}
              options={[{ valeur: 'toutes', libelle: t('n8_toutes') }, { valeur: 'non', libelle: t('n8_non_lues'), compteur: nbNonLues }]} />
          </div>
          <div className="mb-5 flex flex-wrap gap-2" role="group" aria-label={t('s9_n_rubriques')}>
            {(['', ...GROUPES_NOTIF] as const).map((g) => (
              <button key={g || 'tout'} type="button" aria-pressed={groupe === g} onClick={() => setGroupe(g)}
                className={`rounded-full px-3.5 py-1.5 text-xs font-semibold transition ${groupe === g ? 'bg-ink text-white shadow-doux' : 'bg-white text-slate-600 ring-1 ring-slate-200 hover:ring-brand-300'}`}>
                {g === '' ? t('s9_n_toutes_rubriques') : t(`s9_g_${g}`)}
              </button>
            ))}
          </div>

          {erreur && <div className="mb-4"><Erreur message={erreur} /></div>}
          {liste.isLoading && <Chargement />}
          {liste.error && <Erreur message={messageErreur(liste.error)} />}
          {liste.data && donnees.length === 0 && <Vide Icone={Bell} titre={t('n8_vide')} texte={t('n8_vide_texte')} />}

          <ul className="space-y-3">
            {donnees.map((n) => <ItemNotification key={n.id} n={n} onLire={(id) => actions.lire.mutate(id)} onConsulter={(x) => actions.consulter(x)} />)}
          </ul>
        </div>
        <aside className="xl:sticky xl:top-6"><ReglageRappel /></aside>
      </div>
    </>
  )
}
