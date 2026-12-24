import { Draw } from './draw';
import { Title } from './type';

export interface Artwork {
  title: Title;
  /** Where the title sits on the poster. */
  place: 'top' | 'middle' | 'bottom';
  /** Largest share of the poster height the title may take. */
  maxHeight?: number;
  /** Share of the poster width the title is set to. */
  width?: number;
  /** Off where the scene leaves no quiet place at the top. */
  tagline?: false;
  /** Own colour of the billing block, or off. */
  billing?: string | false;
  /** Colour of the tagline and the billing block. */
  ink: string;
  /** Colours that episode pictures of a series are lit with. */
  light?: [dark: string, middle: string, bright: string];
  scene: (a: Draw) => void;
}
