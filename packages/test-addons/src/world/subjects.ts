import { join } from 'node:path';

import { ASSETS } from '../assets';
import { blockById, showById } from './anime';
import { channelBySlug } from './channels';
import { BARE_FILM, filmBySlug } from './films';
import { seriesBySlug } from './series';
import { STACK_SIZE, STACKS, stackTitle } from './stacks';

/** What can be played, looked up by the ID of the video that the app asks a stream for. */
export interface Subject {
  id: string;
  title: string;
  episode?: string;
  minutes: number;
  /** Backdrop behind the clock, and the artwork the trailer is cut from. */
  picture: string;
  art?: string;
  live?: boolean;
}

const backdropOf = (slug: string): string => join(ASSETS, 'backdrop', `${slug}.jpg`);

/** Titles of `large` borrow a backdrop; their name still shows in the clip. */
const stackSubject = (id: string, stack: number, index: number): Subject | undefined => {
  if (!(stack >= 0 && stack < STACKS && index >= 0 && index < STACK_SIZE)) return undefined;
  const slugs = [...filmBySlug.keys()];
  const slug = slugs[(stack * 7 + index) % slugs.length];
  return {
    id,
    title: stackTitle(stack, index).name,
    minutes: 95,
    picture: backdropOf(slug),
    art: slug,
  };
};

export const subjectOf = (id: string): Subject | undefined => {
  const parts = id.split(':');
  const [prefix, name, first, second] = parts;
  const [season, episode] = [Number(first), Number(second)];
  if (prefix === 'dodolarge') return stackSubject(id, Number(name), season);
  if (prefix === 'dodo' && name === 'tv') {
    const channel = channelBySlug.get(first);
    if (!channel) return undefined;
    return {
      id,
      title: channel.name,
      minutes: channel.film ?? 1440,
      live: !channel.film,
      picture: join(ASSETS, 'channel', `${channel.art}-wide.jpg`),
    };
  }
  if (prefix === 'dodo') {
    const film = filmBySlug.get(name);
    if (film && parts.length === 2)
      return { id, title: film.name, minutes: film.minutes, picture: backdropOf(name), art: name };
    if (name === BARE_FILM.slug)
      return { id, title: BARE_FILM.name, minutes: 80, picture: backdropOf('o'), art: 'o' };
    const entry = seriesBySlug.get(name);
    if (!entry) return undefined;
    if (parts.length === 2)
      return {
        id,
        title: entry.name,
        minutes: entry.minutes,
        picture: backdropOf(name),
        art: name,
      };
    const found = entry.episodes.find((one) => one.season === season && one.episode === episode);
    if (!found) return undefined;
    return {
      id,
      title: entry.name,
      episode: `S${season} E${episode} · ${found.title}`,
      minutes: found.minutes,
      picture: backdropOf(name),
      art: name,
    };
  }
  const show = showById.get(prefix);
  if (show) {
    const [s, e] = [Number(name), Number(first)];
    const found = show.episodes.find((one) => one.season === s && one.episode === e);
    // After renumbering the second season continues the first one.
    const moved = s === 1 ? show.episodes.filter((one) => one.season > 0)[e - 1] : undefined;
    const title = (found ?? moved)?.title;
    if (parts.length > 1 && !title) return undefined;
    return {
      id,
      title: show.name,
      episode: title && `S${s} E${e} · ${title}`,
      minutes: show.minutes,
      picture: backdropOf(show.art),
      art: show.art,
    };
  }
  const block = prefix === 'dodoanime' ? blockById.get(name) : undefined;
  if (!block) return undefined;
  const found = block.episodes.find((one) => one.episode === season);
  if (parts.length > 2 && !found) return undefined;
  return {
    id,
    title: block.name,
    episode: found && `Episode ${season} · ${found.title}`,
    minutes: found?.minutes ?? block.minutes,
    picture: backdropOf(block.art),
    art: block.art,
  };
};
