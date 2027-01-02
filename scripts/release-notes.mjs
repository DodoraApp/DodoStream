#!/usr/bin/env node
// Writes the notes of a release into its draft. It never publishes.
//
// node scripts/release-notes.mjs <tag> [--preview]
//
// --preview prints the notes instead, also for a version that has no tag yet.
//
// A minor or major version gets a text from a language model behind any endpoint that speaks the chat completions of
// OpenAI: RELEASE_NOTES_API_URL (such as https://openrouter.ai/api/v1), RELEASE_NOTES_API_KEY and RELEASE_NOTES_MODEL.
// What it is told is in release-notes-prompt.md. A patch gets the plain list of its changes.

import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

const REPOSITORY = 'DodoraApp/DodoStream';
const GITHUB = `https://github.com/${REPOSITORY}`;
/** Who is not thanked in each release, because the project is theirs. */
const MAINTAINERS = ['Kombustor'];
const NEWS = 'shared/src/commonMain/kotlin/app/dodora/dodostream/shared/feature/about/News.kt';
const STRINGS = 'core/designsystem/src/commonMain/composeResources/values/strings.xml';
const LISTED = { feat: 'New', fix: 'Fixed', perf: 'Faster' };
const ATTEMPTS = 3;
const MAX_DESCRIPTION = 6000;

/** The type, title and pull request of a commit, whose subject is the title of a squashed pull request. */
export const parseSubject = (subject) => {
  const [, type, title, number] =
    /^(\w+)(?:\([^)]*\))?!?: (.+?)(?: \(#(\d+)\))?$/.exec(subject) ?? [];
  return { type, title: title ?? subject, number: number ? Number(number) : null };
};

/** Whether only the last number differs. What counts is the last version that people could install. */
export const isPatch = (previous, tag) =>
  previous.split('.').slice(0, 2).join('.') === tag.split('.').slice(0, 2).join('.');

/** The pictures of the features with the texts that the README has for them. */
export const readPictures = (readme) =>
  [...readme.matchAll(/<img src="media\/features\/([\w-]+\.jpg)" alt="([^"]+)"/g)].map(
    ([, file, shows]) => ({ file, shows })
  );

/** What a version brought by the What's New of the app, whose order is the one of importance. */
export const readHighlights = (news, strings, tag) => {
  const [major, minor] = tag.slice(1).split('.');
  const entry = new RegExp(`AppVersion\\(${major}, ${minor}, 0\\),\\s*listOf\\(([^)]*)\\)`).exec(
    news
  )?.[1];
  const text = (name) => new RegExp(`<string name="${name}">([^<]*)</string>`).exec(strings)?.[1];
  return [...(entry ?? '').matchAll(/Novelty\.(\w+)/g)].map(([, novelty]) => {
    const [, title, description] =
      new RegExp(`\\b${novelty}\\(Res\\.string\\.(\\w+), Res\\.string\\.(\\w+),`).exec(news) ?? [];
    const highlight = { title: text(title), description: text(description) };
    if (!highlight.title || !highlight.description) throw new Error(`${novelty} has no texts.`);
    return highlight;
  });
};

/** Reads the answer of the model and refuses what does not belong into the notes. */
export const parseAnswer = (answer, pictures) => {
  const json = answer.slice(answer.indexOf('{'), answer.lastIndexOf('}') + 1);
  const { theme, picture = null, sections } = JSON.parse(json);
  const check = (text, name) => {
    if (typeof text !== 'string' || !text.trim()) throw new Error(`${name} is missing.`);
    if (/[\r\n]/.test(text)) throw new Error(`${name} has more than one line.`);
    if (/https?:|www\.|\]\(|[<>@]/.test(text)) {
      throw new Error(`${name} has a link, HTML or an @name: ${text}`);
    }
    return text.trim();
  };
  if (picture !== null && !pictures.some(({ file }) => file === picture)) {
    throw new Error(`There is no picture ${picture}.`);
  }
  if (!Array.isArray(sections) || sections.length === 0) throw new Error('sections is empty.');
  return {
    theme: check(theme, 'theme'),
    picture,
    sections: sections.map(({ heading, items, note }) => {
      if (!Array.isArray(items) || items.length === 0) throw new Error(`${heading} has no items.`);
      return {
        heading: check(heading, 'heading'),
        items: items.map((item) => check(item, 'An item')),
        note: note ? check(note, 'note') : null,
      };
    }),
  };
};

const capitalized = (text) => text.charAt(0).toUpperCase() + text.slice(1);

/** The changes as they are, for a patch and for a version whose text could not be written. */
export const plainSections = (changes) =>
  Object.entries(LISTED)
    .map(([type, heading]) => ({
      heading,
      items: changes
        .filter((change) => change.type === type)
        .map(({ title }) => capitalized(title)),
    }))
    .filter(({ items }) => items.length > 0);

/** Everyone outside the team with a merged pull request, also for documents and translations. */
export const contributions = (changes) => {
  const byPerson = new Map();
  for (const { author, title, number } of changes) {
    if (!author || author.type === 'Bot' || MAINTAINERS.includes(author.login)) continue;
    const link = `${title} ([#${number}](${GITHUB}/pull/${number}))`;
    byPerson.set(author.login, [...(byPerson.get(author.login) ?? []), link]);
  }
  return [...byPerson].map(([login, links]) => `@${login}: ${links.join(', ')}`);
};

const list = (items) => items.map((item) => `- ${item}`).join('\n');

export const renderNotes = ({ changes, picture, pictures = [], sections, tag }) => {
  const shown = pictures.find(({ file }) => file === picture);
  const people = contributions(changes);
  const parts = [
    shown &&
      `![${shown.shows}](https://raw.githubusercontent.com/${REPOSITORY}/${tag}/media/features/${shown.file})`,
    ...sections.flatMap(({ heading, items, note }) => [`## ${heading}`, list(items), note]),
    ...(people.length > 0 ? ['## Contributors', 'Thank you for your work:', list(people)] : []),
    'Something wrong? *Settings → About → Report a problem* has a log you can share, without addresses, tokens or names. Or ask on [Discord](https://discord.gg/fMSNVmxKfN).',
    '## Which file?',
    `\`DodoStream-${tag.slice(1)}-universal.apk\` fits every device.`,
  ];
  return `${parts.filter(Boolean).join('\n\n')}\n`;
};

/** Asks the model, and again with the reason if the answer cannot be used. */
export const writeSections = async ({
  changes,
  env,
  highlights = [],
  pictures,
  prompt,
  request = fetch,
  tag,
}) => {
  const {
    RELEASE_NOTES_API_KEY: key,
    RELEASE_NOTES_API_URL: url,
    RELEASE_NOTES_MODEL: model,
  } = env;
  if (!key || !url || !model) {
    throw new Error(
      'RELEASE_NOTES_API_URL, RELEASE_NOTES_API_KEY or RELEASE_NOTES_MODEL is not set.'
    );
  }
  const material = {
    version: tag.slice(1),
    highlights,
    changes: changes
      .filter(({ type }) => type in LISTED)
      .map(({ type, title, description }) => ({ type, title, description })),
    pictures,
  };
  const messages = [
    { role: 'system', content: prompt },
    { role: 'user', content: JSON.stringify(material) },
  ];
  let failure;
  for (let attempt = 0; attempt < ATTEMPTS; attempt += 1) {
    let answer;
    try {
      const response = await request(`${url.replace(/\/+$/, '')}/chat/completions`, {
        method: 'POST',
        headers: { authorization: `Bearer ${key}`, 'content-type': 'application/json' },
        body: JSON.stringify({ model, messages }),
        signal: AbortSignal.timeout(180_000),
      });
      if (!response.ok) throw new Error(`The endpoint answered with ${response.status}.`);
      answer = (await response.json()).choices?.[0]?.message?.content;
      if (!answer) throw new Error('The endpoint sent no text.');
      return parseAnswer(answer, pictures);
    } catch (error) {
      failure = error;
      if (answer) {
        messages.push(
          { role: 'assistant', content: answer },
          {
            role: 'user',
            content: `This cannot be used: ${error.message} Send the whole JSON again.`,
          }
        );
      }
    }
  }
  throw failure;
};

// A comparison brings the changed lines of every file along, which is more than the usual 1 MB.
const gh = (...args) =>
  execFileSync('gh', args, { encoding: 'utf8', maxBuffer: 256 * 1024 * 1024 });
const api = (path) => JSON.parse(gh('api', `repos/${REPOSITORY}/${path}`));

const readChanges = (previous, head) => {
  const { commits, total_commits: total } = api(`compare/${previous}...${head}`);
  if (commits.length < total)
    throw new Error(`Only ${commits.length} of ${total} commits were read.`);
  return commits
    .map(({ commit }) => parseSubject(commit.message.split('\n')[0]))
    .map((change) => {
      if (!change.number) return { ...change, author: null, description: '' };
      const { body, user } = api(`pulls/${change.number}`);
      return {
        ...change,
        author: { login: user.login, type: user.type },
        description: (body ?? '').replace(/<!--[\s\S]*?-->/g, '').slice(0, MAX_DESCRIPTION),
      };
    });
};

const main = async ([tag, option]) => {
  if (!/^v\d+\.\d+\.\d+$/.test(tag ?? '') || (option && option !== '--preview')) {
    throw new Error('Usage: release-notes.mjs <tag> [--preview]');
  }
  const preview = option === '--preview';
  // Somebody may have published it already, and then the text is theirs.
  if (
    !preview &&
    !JSON.parse(gh('release', 'view', tag, '--repo', REPOSITORY, '--json', 'isDraft')).isDraft
  ) {
    throw new Error(`${tag} is published. Its notes stay as they are.`);
  }
  const previous = api('releases/latest').tag_name;
  const changes = readChanges(previous, preview ? 'main' : tag);
  const save = (title, notes) => {
    if (preview) {
      process.stdout.write(`${title}\n\n${notes}`);
      return;
    }
    execFileSync(
      'gh',
      ['release', 'edit', tag, '--repo', REPOSITORY, '--title', title, '--notes-file', '-'],
      { input: notes, stdio: ['pipe', 'ignore', 'inherit'] }
    );
  };

  const plain = renderNotes({ changes, sections: plainSections(changes), tag });
  if (isPatch(previous, tag)) {
    save(`DodoStream ${tag.slice(1)}`, plain);
    return;
  }
  const pictures = readPictures(readFileSync('README.md', 'utf8'));
  const prompt = readFileSync(new URL('release-notes-prompt.md', import.meta.url), 'utf8');
  let written;
  try {
    const highlights = readHighlights(
      readFileSync(NEWS, 'utf8'),
      readFileSync(STRINGS, 'utf8'),
      tag
    );
    written = await writeSections({ changes, env: process.env, highlights, pictures, prompt, tag });
  } catch (error) {
    save(`DodoStream ${tag.slice(1)}`, plain);
    throw new Error(`The draft has the plain list of changes. ${error.message}`, { cause: error });
  }
  const { picture, sections, theme } = written;
  save(
    `DodoStream ${tag.slice(1).replace(/\.0$/, '')}: ${theme}`,
    renderNotes({ changes, picture, pictures, sections, tag })
  );
};

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  try {
    await main(process.argv.slice(2));
  } catch (error) {
    process.stderr.write(`${error.message}\n`);
    process.exitCode = 1;
  }
}
