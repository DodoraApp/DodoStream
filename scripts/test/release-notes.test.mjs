import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { test } from 'node:test';

import {
  contributions,
  isPatch,
  parseAnswer,
  parseSubject,
  plainSections,
  readHighlights,
  readPictures,
  renderNotes,
  writeSections,
} from '../release-notes.mjs';

const pictures = [{ file: 'player.jpg', shows: 'The player on a TV' }];
const person = (login, type = 'User') => ({ login, type });
const changes = [
  { type: 'feat', title: 'swipe for volume', number: 1, author: person('Kombustor') },
  { type: 'fix', title: 'a crash in the player', number: 2, author: person('someone') },
  { type: 'docs', title: 'explain the setup', number: 3, author: person('someone') },
  { type: 'chore', title: 'update tools', number: 4, author: person('renovate[bot]', 'Bot') },
  { type: 'docs', title: 'without a pull request', number: null, author: null },
];
const answer = {
  theme: 'swipes in the player',
  picture: 'player.jpg',
  sections: [{ heading: 'Player', items: ['Swipe for volume'], note: 'Only on phones.' }],
};
const env = {
  RELEASE_NOTES_API_KEY: 'test-key',
  RELEASE_NOTES_API_URL: 'https://models.test/v1/',
  RELEASE_NOTES_MODEL: 'test-model',
};

const endpoint = (...answers) => {
  const sent = [];
  const request = async (url, { body, headers }) => {
    sent.push({ url, headers, body: JSON.parse(body) });
    const next = answers.shift();
    return typeof next === 'number'
      ? new Response('', { status: next })
      : Response.json({ choices: [{ message: { content: next } }] });
  };
  return { request, sent };
};

test('reads type, title and pull request of a commit', () => {
  assert.deepEqual(parseSubject('feat(player)!: swipe (up) for volume (#12)'), {
    type: 'feat',
    title: 'swipe (up) for volume',
    number: 12,
  });
  assert.deepEqual(parseSubject('docs: explain it'), {
    type: 'docs',
    title: 'explain it',
    number: null,
  });
  assert.equal(parseSubject('Merge something').title, 'Merge something');
});

test('a patch after a version that was never published is no patch for users', () => {
  assert.equal(isPatch('v1.3.0', 'v1.3.1'), true);
  assert.equal(isPatch('v1.2.0', 'v1.3.1'), false);
  assert.equal(isPatch('v1.3.0', 'v2.3.0'), false);
});

test('finds the pictures in the README, and each of them exists', () => {
  const found = readPictures(readFileSync('README.md', 'utf8'));
  assert.ok(found.length > 0);
  for (const { file, shows } of found) assert.ok(existsSync(`media/features/${file}`) && shows);
});

test('reads what the app calls new, in its order', () => {
  const news = `
    Swipes(Res.string.swipes_title, Res.string.swipes, Lucide.Sun),
    Rows(Res.string.rows_title, Res.string.rows, Lucide.Tv),
    VersionNews(
        AppVersion(1, 3, 0),
        listOf(
            Novelty.Rows,
            Novelty.Swipes,
        ),
    ),
    VersionNews(AppVersion(1, 2, 0), listOf(Novelty.Other)),`;
  const strings = ['rows_title', 'rows', 'swipes_title', 'swipes']
    .map((name) => `<string name="${name}">Text of ${name}</string>`)
    .join('\n');
  const highlights = [
    { title: 'Text of rows_title', description: 'Text of rows' },
    { title: 'Text of swipes_title', description: 'Text of swipes' },
  ];
  assert.deepEqual(readHighlights(news, strings, 'v1.3.0'), highlights);
  assert.deepEqual(readHighlights(news, strings, 'v1.3.1'), highlights);
  assert.deepEqual(readHighlights(news, strings, 'v1.4.0'), []);
  assert.throws(() => readHighlights(news, strings, 'v1.2.0'), /Other/);
});

test('finds the news of 1.3 in the app', () => {
  const highlights = readHighlights(
    readFileSync(
      'shared/src/commonMain/kotlin/app/dodora/dodostream/shared/feature/about/News.kt',
      'utf8'
    ),
    readFileSync('core/designsystem/src/commonMain/composeResources/values/strings.xml', 'utf8'),
    'v1.3.0'
  );
  assert.deepEqual(
    highlights.slice(0, 2).map(({ title }) => title),
    ['Collections', 'Open in external player']
  );
});

test('reads an answer, also in a code fence', () => {
  const read = parseAnswer(`\`\`\`json\n${JSON.stringify(answer)}\n\`\`\``, pictures);
  assert.deepEqual(read, answer);
});

test('refuses an answer with foreign links, names, pictures or nothing in it', () => {
  const item = (text) => ({ sections: [{ heading: 'Player', items: [text] }] });
  const refused = [
    { theme: '' },
    { picture: 'other.jpg' },
    { sections: [] },
    { sections: [{ heading: 'Player', items: [] }] },
    item('See [this](https://example.com)'),
    item('Thanks to @someone'),
    item('<img src=x>'),
    item('One line\n## and a heading'),
  ];
  for (const change of refused) {
    assert.throws(() => parseAnswer(JSON.stringify({ ...answer, ...change }), pictures));
  }
  assert.throws(() => parseAnswer('I cannot do that.', pictures));
});

test('the plain list names only what users notice', () => {
  assert.deepEqual(plainSections(changes), [
    { heading: 'New', items: ['Swipe for volume'] },
    { heading: 'Fixed', items: ['A crash in the player'] },
  ]);
});

test('thanks people once, but no maintainers and no bots', () => {
  const url = 'https://github.com/DodoraApp/DodoStream/pull';
  assert.deepEqual(contributions(changes), [
    `@someone: a crash in the player ([#2](${url}/2)), explain the setup ([#3](${url}/3))`,
  ]);
});

test('puts picture, sections, contributors, help and file in order', () => {
  const notes = renderNotes({ ...answer, changes, pictures, tag: 'v1.3.0' });
  const parts = [
    '![The player on a TV](https://raw.githubusercontent.com/DodoraApp/DodoStream/v1.3.0/media/features/player.jpg)',
    '## Player\n\n- Swipe for volume\n\nOnly on phones.',
    '## Contributors',
    'Something wrong?',
    '## Which file?\n\n`DodoStream-1.3.0-universal.apk`',
  ];
  const places = parts.map((part) => notes.indexOf(part));
  assert.ok(!places.includes(-1));
  assert.deepEqual(
    places,
    places.toSorted((a, b) => a - b)
  );
  assert.doesNotMatch(notes, /0\.12/);
  assert.doesNotMatch(
    renderNotes({ changes: [], sections: answer.sections, tag: 'v1.3.0' }),
    /Contributors|!\[/
  );
});

test('sends the prompt and only the changes for users', async () => {
  const { request, sent } = endpoint(JSON.stringify(answer));
  const written = await writeSections({
    changes,
    env,
    highlights: [{ title: 'Swipes', description: 'In the player' }],
    pictures,
    prompt: 'Rules',
    request,
    tag: 'v1.3.0',
  });
  assert.deepEqual(written, answer);
  const [{ body, headers, url }] = sent;
  assert.equal(url, 'https://models.test/v1/chat/completions');
  assert.equal(headers.authorization, 'Bearer test-key');
  assert.equal(body.model, 'test-model');
  assert.deepEqual(body.messages[0], { role: 'system', content: 'Rules' });
  const material = JSON.parse(body.messages[1].content);
  assert.equal(material.highlights[0].title, 'Swipes');
  assert.deepEqual(
    material.changes.map(({ type }) => type),
    ['feat', 'fix']
  );
});

test('asks again with the reason, and gives up after three answers', async () => {
  const options = { changes, env, pictures, prompt: 'Rules', tag: 'v1.3.0' };
  const second = endpoint(500, 'No JSON', JSON.stringify(answer));
  assert.deepEqual(await writeSections({ ...options, request: second.request }), answer);
  assert.match(second.sent[2].body.messages.at(-1).content, /cannot be used/);

  const never = endpoint(500, 500, 500, JSON.stringify(answer));
  await assert.rejects(writeSections({ ...options, request: never.request }), /500/);
  assert.equal(never.sent.length, 3);
});

test('says what is not set', async () => {
  await assert.rejects(writeSections({ changes, env: {}, pictures, tag: 'v1.3.0' }), /not set/);
});
