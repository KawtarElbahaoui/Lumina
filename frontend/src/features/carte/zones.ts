// Silhouette vue de face, viewBox 0 0 240 400. Attention : le COTE GAUCHE de la patiente est a DROITE de l'ecran.
// L'identifiant (id) de chaque zone est le code de la table zone_corporelle.
export type FormeZone =
  | { t: 'rect'; x: number; y: number; w: number; h: number; r: number }
  | { t: 'ellipse'; cx: number; cy: number; rx: number; ry: number }

export const FORMES: Record<string, FormeZone> = {
  COU: { t: 'rect', x: 108, y: 70, w: 24, h: 22, r: 6 },
  CLAVICULE_DROITE: { t: 'rect', x: 62, y: 92, w: 50, h: 12, r: 6 },
  CLAVICULE_GAUCHE: { t: 'rect', x: 128, y: 92, w: 50, h: 12, r: 6 },
  EPAULE_DROITE: { t: 'ellipse', cx: 48, cy: 112, rx: 22, ry: 20 },
  EPAULE_GAUCHE: { t: 'ellipse', cx: 192, cy: 112, rx: 22, ry: 20 },
  THORAX: { t: 'rect', x: 66, y: 104, w: 108, h: 112, r: 14 },
  SEIN_DROIT: { t: 'ellipse', cx: 92, cy: 152, rx: 26, ry: 26 },
  SEIN_GAUCHE: { t: 'ellipse', cx: 148, cy: 152, rx: 26, ry: 26 },
  AISSELLE_DROITE: { t: 'ellipse', cx: 58, cy: 142, rx: 10, ry: 16 },
  AISSELLE_GAUCHE: { t: 'ellipse', cx: 182, cy: 142, rx: 10, ry: 16 },
  BRAS_DROIT: { t: 'rect', x: 24, y: 136, w: 24, h: 140, r: 12 },
  BRAS_GAUCHE: { t: 'rect', x: 192, y: 136, w: 24, h: 140, r: 12 },
}
