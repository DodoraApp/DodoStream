import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';

const PAGE = readFileSync(
  'core/designsystem/src/commonMain/composeResources/files/remote/page.js',
  'utf8'
);

const DEVICE = {
  name: 'Living room',
  icon: '',
  connection: 'Connected',
  leave: { text: 'Leave', icon: '' },
};

const TABS = (selected) => [
  {
    label: 'Profiles',
    icon: '',
    action: 'tab/profiles',
    isSelected: selected === 'profiles',
  },
  {
    label: 'Add-ons',
    icon: '',
    action: 'tab/addons',
    isSelected: selected === 'addons',
  },
];

const pinScreen = {
  device: DEVICE,
  title: 'Enter PIN for Mia',
  field: {
    id: 'pin-1',
    placeholder: 'PIN',
    icon: '',
    button: { text: 'Continue', icon: '', action: 'pin/1' },
    busy: { text: 'Checking', icon: '' },
    isPin: true,
    maxLength: 4,
  },
  rows: [],
  help: null,
  profiles: {
    kind: 'pin',
    pin: { actions: [{ text: 'Cancel', icon: '', action: 'cancel' }] },
  },
  tabs: TABS('profiles'),
  checkIcon: '',
};

const profilesScreen = {
  device: DEVICE,
  title: 'Profiles',
  field: null,
  rows: [],
  help: null,
  profiles: {
    kind: 'list',
    list: {
      people: [],
      add: { text: 'Add profile', icon: '', action: 'add' },
      editIcon: '',
      lockIcon: '',
    },
  },
  tabs: TABS('profiles'),
  checkIcon: '',
};

const addonsScreen = {
  device: DEVICE,
  title: 'Add-ons',
  field: {
    placeholder: 'Add-on address',
    icon: '',
    button: { text: 'Install', icon: '', action: 'install' },
    busy: { text: 'Installing', icon: '' },
  },
  rows: [],
  help: null,
  profiles: null,
  tabs: TABS('addons'),
  checkIcon: '',
};

const makeElement = (tag, all) => {
  const listeners = new Map();
  const element = {
    tagName: tag.toUpperCase(),
    id: '',
    children: [],
    dataset: {},
    style: {},
    attributes: {},
    hidden: false,
    disabled: false,
    value: '',
    textContent: '',
    classList: { add() {}, remove() {}, toggle() {} },
    listeners,
    append(...nodes) {
      for (const node of nodes) {
        this.children.push(typeof node === 'string' ? { text: node } : node);
      }
    },
    replaceChildren(...nodes) {
      this.children = nodes.map((node) => (typeof node === 'string' ? { text: node } : node));
    },
    get firstElementChild() {
      return this.children.find((child) => child?.tagName) ?? null;
    },
    setAttribute(name, value) {
      this.attributes[name] = value;
    },
    removeAttribute(name) {
      delete this.attributes[name];
    },
    addEventListener(type, listener) {
      if (!listeners.has(type)) listeners.set(type, []);
      listeners.get(type).push(listener);
    },
    async fire(type, event = {}) {
      for (const listener of listeners.get(type) ?? []) await listener(event);
    },
    querySelector(selector) {
      return this.querySelectorAll(selector)[0] ?? null;
    },
    querySelectorAll(selector) {
      const found = [];
      const visit = (node) => {
        for (const child of node.children ?? []) {
          if (child?.tagName === selector.toUpperCase()) found.push(child);
          if (child?.children) visit(child);
        }
      };
      visit(this);
      return found;
    },
    contains(target) {
      if (target === this) return true;
      return (this.children ?? []).some((child) => child?.contains?.(target) ?? false);
    },
    focus() {},
    scrollIntoView() {},
  };
  if (all) all.push(element);
  return element;
};

const settle = async () => {
  for (let turn = 0; turn < 3; turn += 1) {
    await new Promise((resolve) => setImmediate(resolve));
  }
};

const openPage = async ({ screen, act }) => {
  const all = [];
  const add = (tag, id, parent) => {
    const element = makeElement(tag, all);
    if (id) element.id = id;
    if (parent) parent.append(element);
    return element;
  };

  const document = {
    hidden: false,
    activeElement: null,
    documentElement: { lang: '' },
    body: { classList: { add() {}, remove() {}, toggle() {} } },
    listeners: new Map(),
    getElementById(id) {
      for (let index = all.length - 1; index >= 0; index -= 1) {
        if (all[index].id === id) return all[index];
      }
      return null;
    },
    createElement(tag) {
      return makeElement(tag, all);
    },
    createElementNS(_namespace, tag) {
      return makeElement(tag, all);
    },
    querySelectorAll() {
      return [];
    },
    addEventListener(type, listener) {
      if (!this.listeners.has(type)) this.listeners.set(type, []);
      this.listeners.get(type).push(listener);
    },
    async fire(type, event = {}) {
      for (const listener of this.listeners.get(type) ?? []) await listener(event);
    },
  };

  add('form', 'pair');
  add('div', 'pair-icon');
  add('input', 'code');
  add('p', 'pair-error');
  const setup = add('div', 'setup');
  add('h1', 'title', setup);
  const device = add('details', 'device', setup);
  add('summary', null, device);
  add('button', 'leave', device);
  add('p', 'intro', setup);
  add('form', 'field', setup);
  add('div', 'field-icon', setup);
  add('input', 'value', setup);
  add('button', 'send', setup);
  add('p', 'problem', setup);
  add('div', 'help', setup).hidden = true;
  add('details', 'addons-help', setup).hidden = true;
  add('div', 'profiles', setup).hidden = true;
  add('ul', 'rows', setup);
  add('nav', 'tabs', setup).hidden = true;
  add('div', 'toast').hidden = true;
  add('p', 'unreachable').hidden = true;

  let current = screen;
  const response = (body) => ({
    ok: true,
    status: 200,
    async text() {
      return JSON.stringify(body);
    },
    async json() {
      return body;
    },
  });

  const fetch = async (path, options = {}) => {
    if (path === '/start.json') {
      return {
        ok: true,
        status: 200,
        async json() {
          return { language: 'en', icon: '', texts: {} };
        },
      };
    }
    if (path === '/api/screen') return response(current);
    if (path.startsWith('/api/act/')) {
      const action = path.slice('/api/act/'.length);
      const reply = await act(action, options.body);
      return {
        ok: true,
        status: 200,
        async json() {
          return reply;
        },
      };
    }
    return { ok: false, status: 404 };
  };

  const run = new Function(
    'document',
    'fetch',
    'location',
    'history',
    'setTimeout',
    'clearTimeout',
    'setInterval',
    'requestAnimationFrame',
    'cancelAnimationFrame',
    'getComputedStyle',
    'innerHeight',
    'scrollBy',
    `return (async () => {\n${PAGE}\n})();`
  );
  await run(
    document,
    fetch,
    { hash: '' },
    { replaceState() {} },
    () => 0,
    () => {},
    () => 0,
    () => 0,
    () => {},
    () => ({}),
    800,
    () => {}
  );

  return {
    get: (id) => document.getElementById(id),
    setScreen: (next) => {
      current = next;
    },
    poll: async () => {
      await document.fire('visibilitychange');
      await settle();
    },
    submit: async () => {
      await document.getElementById('field').fire('submit', { preventDefault() {} });
      await settle();
    },
  };
};

test('Cancel clears a wrong PIN and its help from the profiles page', async () => {
  const page = await openPage({
    screen: pinScreen,
    act: async (action) => {
      if (action === 'cancel') {
        page.setScreen(profilesScreen);
        return {};
      }
      return {
        problem: 'Wrong PIN.',
        button: { text: 'Help', icon: '', link: 'https://help.test' },
      };
    },
  });

  page.get('value').value = '0000';
  await page.submit();
  assert.equal(page.get('problem').textContent, 'Wrong PIN.');
  assert.equal(page.get('help').hidden, false);

  page.get('value').value = '1234';
  page.setScreen({ ...pinScreen, intro: 'Still waiting' });
  await page.poll();
  assert.equal(page.get('problem').textContent, 'Wrong PIN.');
  assert.equal(page.get('help').hidden, false);
  assert.equal(page.get('value').value, '1234');

  await page.get('cancel').fire('click');
  await settle();
  assert.equal(page.get('problem').textContent, '');
  assert.equal(page.get('help').hidden, true);
  assert.equal(page.get('help').children.length, 0);
});

test('switching tabs clears an add-on error and its link', async () => {
  const page = await openPage({
    screen: addonsScreen,
    act: async (action) => {
      if (action === 'tab/profiles') {
        page.setScreen(profilesScreen);
        return {};
      }
      return {
        problem: 'The add-on could not be read.',
        button: { text: 'What are add-ons?', icon: '', link: 'https://help.test' },
      };
    },
  });

  page.get('value').value = 'https://bad.test/manifest.json';
  await page.submit();
  assert.equal(page.get('problem').textContent, 'The add-on could not be read.');
  assert.equal(page.get('help').hidden, false);
  assert.equal(page.get('help').children.length, 1);

  await page.get('tab-profiles').fire('click');
  await settle();
  assert.equal(page.get('problem').textContent, '');
  assert.equal(page.get('help').hidden, true);
  assert.equal(page.get('help').children.length, 0);
});

test('a late reply from a left form is ignored after the same form opens again', async () => {
  let release;
  const page = await openPage({
    screen: pinScreen,
    act: async (action) => {
      if (action === 'cancel') {
        page.setScreen(profilesScreen);
        return {};
      }
      return new Promise((resolve) => {
        release = resolve;
      });
    },
  });

  page.get('value').value = '0000';
  const submitted = page.get('field').fire('submit', { preventDefault() {} });
  await settle();
  assert.equal(page.get('send').disabled, true);

  await page.get('cancel').fire('click');
  await settle();
  page.setScreen(pinScreen);
  await page.poll();
  page.get('value').value = '4321';

  release({ problem: 'Wrong PIN.', button: { text: 'Help', icon: '', link: 'https://help.test' } });
  await submitted;
  await settle();
  assert.equal(page.get('problem').textContent, '');
  assert.equal(page.get('help').hidden, true);
  assert.equal(page.get('help').children.length, 0);
  assert.equal(page.get('value').value, '4321');
  assert.equal(page.get('send').disabled, false);
});
