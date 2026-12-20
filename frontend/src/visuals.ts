/**
 * Couleurs des pastilles de portion, reprises de la maquette (design/maquette/Main.dc.html).
 * Purement visuel : aucune donnée métier ici.
 */
type Tones = readonly [main: string, accent: string];

const BY_PORTION: Record<string, Tones> = {
  escalope: ['#D8A262', '#F0D2A0'],
  poulet: ['#C98B4E', '#E8B77C'],
  thon: ['#B9675B', '#E3A396'],
  boulgour: ['#C69A5B', '#E3C58F'],
  riz: ['#EFE6CF', '#FFFFFF'],
  quinoa: ['#D3C67A', '#7E9B4F'],
  mechouia: ['#C5622D', '#8FA45A'],
  chakchouka: ['#D4533B', '#F2C14E'],
};

const BY_CATEGORY: Record<string, Tones> = {
  PROTEIN: ['#C98B4E', '#E8B77C'],
  VEGETABLE: ['#6E8B4E', '#D98E3A'],
  SAUCE: ['#D4533B', '#F2C14E'],
  SALAD: ['#86A05B', '#D4533B'],
  STARCH: ['#C69A5B', '#E3C58F'],
  BREAD: ['#A9794B', '#D2A97A'],
};

const NEUTRAL: Tones = ['#C9B48E', '#E8DCC2'];

export function tonesOf(id: string, category: string): Tones {
  return BY_PORTION[id] ?? BY_CATEGORY[category] ?? NEUTRAL;
}
