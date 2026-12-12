import Formulaire, { type Champ, type Valeurs } from './Formulaire'
import Modal from './Modal'

/** Formulaire d'ajout ou de modification dans une fenetre : se ferme apres l'enregistrement. */
export default function FormModal({ ouvert, titre, champs, initial, defauts, onClose, envoyer }: {
  ouvert: boolean; titre: string; champs: Champ[]; initial?: Valeurs; defauts?: Valeurs
  onClose: () => void; envoyer: (v: Valeurs) => Promise<unknown>
}) {
  return (
    <Modal ouvert={ouvert} titre={titre} onClose={onClose}>
      <Formulaire champs={champs} initial={initial} defauts={defauts} envoyer={envoyer} annuler={onClose} apres={onClose} />
    </Modal>
  )
}
