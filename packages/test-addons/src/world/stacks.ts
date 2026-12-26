/** The twenty big catalogs. A title is worked out from its number, so nothing has to be stored. */
export const STACKS = 20;
export const STACK_SIZE = 1000;

const first =
  'Amber|Broken|Crimson|Distant|Electric|Fallen|Golden|Hidden|Iron|Jagged|Kindred|Last|Midnight|Northern|Open|Paper|Quiet|Restless|Silver|Tangled|Unspoken|Velvet|Wandering|Yellow|Borrowed'.split(
    '|'
  );
const second =
  'Harbour|Orchard|Signal|Winter|Station|Garden|Letter|Mountain|River|Promise|Shadow|Engine|Lantern|Meadow|Island|Compass|Avenue|Horizon|Kitchen|Parade|Archive|Causeway|Bridge|Clock|Feather|Ledger|Mirror|Needle|Oath|Piano|Quarry|Ribbon|Satellite|Theatre|Umbrella|Valley|Whistle|Yard|Zeppelin|Anchor'.split(
    '|'
  );
const names =
  'Harbour Nights|Quiet Machines|Road and Dust|Second Chances|Cold Cases|Small Towns|Long Winters|Kitchen Tables|Borrowed Time|Lost Property|High Water|Night Shift|Paper Trails|First Loves|Old Money|Open Skies|Loud Families|Strange Weather|Last Trains|Distant Relatives'.split(
    '|'
  );

export interface StackTitle {
  id: string;
  name: string;
  year: number;
  /** Two colours for the poster. */
  hue: number;
}

export const stackName = (stack: number): string =>
  `Stack ${String(stack + 1).padStart(2, '0')} · ${names[stack]}`;
export const stackType = (stack: number): 'movie' | 'series' =>
  stack % 4 === 3 ? 'series' : 'movie';

/** 25 × 40 pairs are exactly one catalog; the word order changes from catalog to catalog. */
export const stackTitle = (stack: number, index: number): StackTitle => ({
  id: `dodolarge:${stack}:${index}`,
  name: `${first[(index + stack) % 25]} ${second[(Math.floor(index / 25) + (index % 25) * 7 + stack * 3) % 40]}`,
  year: 1960 + ((index * 7 + stack * 11) % 66),
  hue: (index * 47 + stack * 18) % 360,
});
