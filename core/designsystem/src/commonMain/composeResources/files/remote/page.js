// The page on the phone. It draws what the app sends and sends back what was pressed; the app decides everything else.

const REFRESH_MILLIS = 5000;
const NOTICE_MILLIS = 8000;
const LANDING_MILLIS = 150;
/** This close to the edge of the screen, a carried row scrolls the page. */
const EDGE_PIXELS = 90;

const find = (id) => document.getElementById(id);
const { language, icon: phoneIcon, texts } = await (await fetch('/start.json')).json();

let shown = '';
let screen = null;
let opened = null;
let shownField = '';
let shownForm = null;
let formGeneration = 0;
let isCarrying = false;
let latest = 0;
let noticeTimer = 0;

const element = (tag, properties = {}, ...children) => {
  const made = Object.assign(document.createElement(tag), properties);
  made.append(...children);
  return made;
};

/** An icon from the lines that the app sends. */
const draw = (path) => {
  const make = (tag) => document.createElementNS('http://www.w3.org/2000/svg', tag);
  const picture = make('svg');
  picture.setAttribute('viewBox', '0 0 24 24');
  picture.setAttribute('aria-hidden', 'true');
  const lines = make('path');
  lines.setAttribute('d', path);
  picture.append(lines);
  return picture;
};

/** The answer, or null when this phone is not connected or the app cannot be reached. */
const ask = async (path, method = 'GET', body = undefined) => {
  try {
    const answer = await fetch(path, { method, body });
    lose(false);
    if (answer.status !== 401) return answer;
    disconnected();
  } catch {
    lose(true);
  }
  return null;
};

const lose = (isLost) => {
  find('unreachable').hidden = !isLost;
  document.body.classList.toggle('is-lost', isLost);
};

const disconnected = () => {
  shown = '';
  shownForm = null;
  formGeneration += 1;
  clearFeedback();
  find('pair').hidden = false;
  for (const id of ['setup', 'toast']) find(id).hidden = true;
};

/** Clears the shared feedback of a form and the link beside it. */
const clearFeedback = () => {
  find('problem').textContent = '';
  find('help').replaceChildren();
  find('help').hidden = true;
};

const refresh = async () => {
  if (document.hidden || isCarrying) return;
  const turn = ++latest;
  const answer = await ask('/api/screen');
  if (!answer?.ok) return;
  const news = await answer.text();
  // Something newer is on its way, or a row is in somebody's hand.
  if (turn !== latest || isCarrying || news === shown) return;
  shown = news;
  screen = JSON.parse(news);
  show();
};

const act = async (action, value) => {
  const answer = await ask(`/api/act/${action}`, 'POST', value);
  const reply = answer?.ok ? await answer.json() : null;
  if (reply?.opened) opened = reply.opened;
  await refresh();
  if (reply?.opened) find(`row-${reply.opened}`)?.scrollIntoView({ block: 'center' });
  if (reply?.notice) {
    find('toast').replaceChildren(reply.notice, pressable(reply.button));
    find('toast').hidden = false;
    clearTimeout(noticeTimer);
    noticeTimer = setTimeout(() => (find('toast').hidden = true), NOTICE_MILLIS);
  }
  return reply;
};

/** Sends the action and waits until the page shows what it did. */
const sendAction = async (button, action) => {
  button.disabled = true;
  find('toast').hidden = true;
  await act(action);
  button.disabled = false;
};

/** Either opens a link in another tab or does its action. */
const pressable = ({ text, icon, action, link }, ...content) => {
  const parts = content.length ? content : [draw(icon), text];
  if (link) return element('a', { href: link, target: '_blank', rel: 'noreferrer' }, ...parts);
  const button = element('button', { id: action, type: 'button', ariaLabel: text }, ...parts);
  button.addEventListener('click', () => sendAction(button, action));
  return button;
};

const label = ({ text, icon }) => {
  find('send').replaceChildren(draw(icon));
  find('send').ariaLabel = text;
};

const show = () => {
  const { device, field } = screen;
  const summary = find('device').firstElementChild;
  summary.replaceChildren(draw(device.icon), element('span', { textContent: device.name }));
  summary.ariaLabel = device.connection;
  find('leave').replaceChildren(draw(device.leave.icon), device.leave.text);
  find('title').textContent = screen.title;
  find('intro').textContent = screen.intro ?? '';
  find('intro').hidden = !screen.intro;
  find('pair').hidden = true;
  find('setup').hidden = false;
  const focused = document.activeElement?.id;
  drawTabs(screen.tabs ?? []);
  const form = find('field');
  const formKey = field
    ? `${screen.title}|${field.id ?? `${field.placeholder}|${field.button.action}`}`
    : null;
  if (formKey !== shownForm) {
    shownForm = formKey;
    formGeneration += 1;
    clearFeedback();
    find('send').disabled = false;
  }
  form.hidden = !field;
  if (field) {
    find('field-icon').replaceChildren(draw(field.icon));
    const input = find('value');
    input.placeholder = field.placeholder;
    input.ariaLabel = field.placeholder;
    input.inputMode = field.isPin ? 'numeric' : field.isName ? 'text' : 'url';
    input.autocapitalize = field.isName ? 'words' : 'off';
    if (field.maxLength) input.maxLength = field.maxLength;
    else input.removeAttribute('maxlength');
    const key = field.id ?? `${field.placeholder}|${field.button.action}`;
    if (key !== shownField) {
      shownField = key;
      input.value = field.value ?? '';
    }
    label(find('send').disabled ? field.busy : field.button);
  } else {
    shownField = '';
  }
  drawHelp(screen.help);
  drawProfiles(screen.profiles ?? null);
  find('rows').replaceChildren(...screen.rows.map(drawRow));
  if (focused) find(focused)?.focus();
};

/** The sections at the bottom of the page. */
const drawTabs = (tabs) => {
  const box = find('tabs');
  box.hidden = tabs.length === 0;
  box.replaceChildren(
    ...tabs.map((tab) => {
      const button = element(
        'button',
        {
          id: tab.action.replaceAll('/', '-'),
          type: 'button',
          className: tab.isSelected ? 'tab is-selected' : 'tab',
          ariaCurrent: tab.isSelected ? 'page' : 'false',
        },
        draw(tab.icon),
        element('span', { textContent: tab.label })
      );
      button.addEventListener('click', () => {
        if (!tab.isSelected) sendAction(button, tab.action);
      });
      return button;
    })
  );
};

/** The profile tab: the people, a form, a PIN prompt or a question. */
const drawProfiles = (view) => {
  const box = find('profiles');
  if (!view) {
    box.hidden = true;
    return;
  }
  box.hidden = false;
  if (view.kind === 'list') drawProfileList(box, view.list);
  else if (view.kind === 'edit') drawProfileEdit(box, view.edit);
  else if (view.kind === 'pin') drawProfileActions(box, view.pin.actions);
};

const drawProfileList = (box, list) => {
  const cards = list.people.map((person) => {
    const face = element(
      'span',
      { className: 'profile-face' },
      drawFace({ text: person.name, isOn: true, face: person.face })
    );
    if (person.isActive) {
      face.append(
        element('span', { className: 'profile-check', ariaHidden: 'true' }, draw(screen.checkIcon))
      );
    }
    const head = element(
      'span',
      { className: 'profile-head' },
      face,
      element(
        'span',
        { className: 'profile-name-row' },
        element('span', { className: 'name', textContent: person.name }),
        person.isLocked
          ? element(
              'span',
              { className: 'profile-lock', role: 'img', ariaLabel: person.lockLabel },
              draw(list.lockIcon)
            )
          : ''
      ),
      element('span', { className: 'profile-edit-icon', ariaHidden: 'true' }, draw(list.editIcon))
    );
    const places = person.places?.length ? placeList(person.places) : '';
    const main = element(
      'button',
      {
        id: person.editAction,
        type: 'button',
        className: 'profile-switch',
        ariaLabel: person.name,
      },
      head,
      places
    );
    main.addEventListener('click', () => sendAction(main, person.editAction));
    return element(
      'li',
      { className: person.isActive ? 'profile-card is-active' : 'profile-card' },
      element('div', { className: 'row' }, main)
    );
  });
  const add = element(
    'li',
    { className: 'profile-card profile-add-row' },
    element(
      'button',
      { id: list.add.action, type: 'button', className: 'open profile-add' },
      element('span', { className: 'logo' }, draw(list.add.icon)),
      element('span', { className: 'name', textContent: list.add.text })
    )
  );
  add.firstElementChild.addEventListener('click', () =>
    sendAction(add.firstElementChild, list.add.action)
  );
  box.replaceChildren(element('ul', { className: 'profiles' }, ...cards, add));
};

const drawProfileEdit = (box, edit) => {
  const preview = element(
    'div',
    { className: 'profile-preview' },
    drawFace({ text: '', isOn: true, face: edit.avatar })
  );
  const groups = edit.groups.map((group) =>
    element(
      'div',
      { className: 'group' },
      element('span', { className: 'group-title', textContent: group.title }),
      element('div', { className: 'options' }, ...group.options.map(drawOption))
    )
  );
  box.replaceChildren(
    preview,
    ...groups,
    element('div', { className: 'buttons' }, ...edit.actions.map((button) => pressable(button)))
  );
};

const drawOption = (option) => {
  if (option.face) {
    const button = element(
      'button',
      {
        id: option.action,
        type: 'button',
        className: option.isSelected ? 'option is-selected' : 'option',
        ariaLabel: option.label,
        ariaPressed: String(option.isSelected),
      },
      drawFace({ text: option.label, isOn: true, face: option.face })
    );
    if (option.isSelected) {
      button.append(
        element('span', { className: 'option-check', ariaHidden: 'true' }, draw(screen.checkIcon))
      );
    }
    button.addEventListener('click', () => sendAction(button, option.action));
    return button;
  }
  const chip = element('button', {
    id: option.action,
    type: 'button',
    className: option.isSelected ? 'chip is-selected' : 'chip',
    ariaPressed: String(option.isSelected),
    textContent: option.label,
  });
  chip.addEventListener('click', () => sendAction(chip, option.action));
  return chip;
};

const drawProfileActions = (box, actions) => {
  box.replaceChildren(
    element('div', { className: 'buttons' }, ...actions.map((button) => pressable(button)))
  );
};

/** The three places that show what a profile brings and what is missing. */
const placeList = (places) =>
  element(
    'div',
    { className: 'places' },
    ...places.map((place) => {
      const disc = element('span', { className: 'place-disc' });
      const icon = element('span', { className: 'place-icon' }, draw(place.icon));
      if (place.logo) {
        const image = element('img', { alt: '', referrerPolicy: 'no-referrer', src: place.logo });
        image.addEventListener('error', () => image.remove());
        icon.append(image);
      }
      disc.append(icon);
      if (place.isFilled) {
        disc.append(
          element('span', { className: 'place-check', ariaHidden: 'true' }, draw(screen.checkIcon))
        );
      }
      return element(
        'div',
        { className: place.isFilled ? 'place is-filled' : 'place' },
        disc,
        element('span', { className: 'place-label', textContent: place.label }),
        element('span', { className: 'place-note', textContent: place.note })
      );
    })
  );

/** The short guide to add-ons, folded away until somebody opens the summary. */
const drawHelp = (help) => {
  const box = find('addons-help');
  if (!help) {
    box.hidden = true;
    return;
  }
  box.hidden = false;
  box.querySelector('summary').textContent = help.title;
  find('addons-help-need').textContent = help.need;
  find('addons-help-steps').replaceChildren(
    ...help.steps.map((step) =>
      element(
        'div',
        { className: 'step' },
        element('span', { className: 'step-icon' }, draw(step.icon)),
        element(
          'span',
          { className: 'step-words' },
          element('span', { className: 'step-title', textContent: step.title }),
          element('span', { className: 'step-text', textContent: step.text })
        )
      )
    )
  );
  find('addons-help-note').textContent = help.note;
};

const drawRow = (row) => {
  const isOpen = opened === row.id;
  const open = element(
    'button',
    { id: `row-${row.id}`, className: 'open', ariaExpanded: String(isOpen) },
    logo(row),
    element(
      'span',
      { className: 'words' },
      element('span', { className: 'name', textContent: row.title }),
      about(row, isOpen)
    )
  );
  const people = row.choices.filter((choice) => choice.face && choice.isOn);
  if (!isOpen) open.append(element('span', { className: 'faces' }, ...people.map(drawFace)));
  open.addEventListener('click', () => {
    opened = isOpen ? null : row.id;
    show();
  });
  const item = element(
    'li',
    { className: row.isOff ? 'is-off' : '' },
    element('div', { className: 'row' }, open)
  );
  item.dataset.row = row.id;
  if (screen.move) item.firstChild.append(handle(item, screen.move));
  if (isOpen) item.append(details(row));
  return item;
};

const logo = (row) => {
  const box = element('span', { className: 'logo' }, draw(row.icon));
  if (!row.logo) return box;
  const image = element('img', { alt: '', referrerPolicy: 'no-referrer', src: row.logo });
  image.addEventListener('error', () => image.remove());
  box.append(image);
  return box;
};

const about = (row, isOpen) => {
  if (row.about) {
    const className = row.isProblem ? 'about error' : 'about';
    return element('span', { className, textContent: row.about });
  }
  const marks = row.marks.map(({ text, icon }) => {
    const mark = element('span', { className: 'mark' }, draw(icon));
    if (isOpen) mark.append(text);
    else Object.assign(mark, { role: 'img', ariaLabel: text });
    return mark;
  });
  return element('span', { className: 'marks' }, ...marks);
};

const drawFace = ({ text, isOn, face }) => {
  const disc = element(
    'span',
    { className: 'face', role: 'img', ariaLabel: text },
    ...(face.icon ? [draw(face.icon)] : [])
  );
  disc.style.background = isOn ? face.container : 'var(--surface-container-highest)';
  disc.style.color = isOn ? face.content : 'var(--on-surface-variant)';
  return disc;
};

const details = ({ question, choices, buttons }) => {
  const drawn = choices.map((choice) => {
    const name = element('span', { className: 'person-name', textContent: choice.text });
    const button = pressable(choice, ...(choice.face ? [drawFace(choice)] : []), name);
    button.className = choice.face ? 'person' : 'switch';
    button.role = 'switch';
    button.ariaLabel = choice.text;
    button.ariaChecked = String(choice.isOn);
    if (choice.face && choice.isOn) {
      button.append(
        element('span', { className: 'person-check', ariaHidden: 'true' }, draw(screen.checkIcon))
      );
    }
    return button;
  });
  const people = element('div', { className: 'people', role: 'group' }, ...drawn);
  if (question) people.ariaLabel = question;
  return element(
    'div',
    { className: 'details' },
    people,
    element('div', { className: 'buttons' }, ...buttons.map((button) => pressable(button)))
  );
};

/** Carries the row with a finger, or moves it with the arrow keys. */
const handle = (item, { text, icon, action }) => {
  const button = element(
    'button',
    { id: `move-${item.dataset.row}`, className: 'handle', ariaLabel: text },
    draw(icon)
  );
  const list = find('rows');
  const save = () => {
    // Whatever the app makes of it is drawn again.
    shown = '';
    return act(action, [...list.children].map((other) => other.dataset.row).join());
  };
  button.addEventListener('pointerdown', (event) => {
    if (isCarrying || !event.isPrimary || event.button) return;
    isCarrying = true;
    button.setPointerCapture(event.pointerId);
    carry(button, item, list, event, async (isMoved) => {
      isCarrying = false;
      if (isMoved) await save();
      else show();
    });
  });
  button.addEventListener('keydown', (event) => {
    const isUp = event.key === 'ArrowUp';
    if (isCarrying || (!isUp && event.key !== 'ArrowDown')) return;
    event.preventDefault();
    const other = isUp ? item.previousElementSibling : item.nextElementSibling;
    if (!other) return;
    list.insertBefore(other, isUp ? item.nextSibling : item);
    save();
  });
  return button;
};

/** The row follows the finger, the others move aside, and an outline marks where it lands. */
const carry = (button, item, list, start, done) => {
  const items = [...list.children];
  const from = items.indexOf(item);
  list.classList.add('is-sorting');
  item.classList.add('carried');
  const height = item.offsetHeight;
  const gap = parseFloat(getComputedStyle(list).rowGap);
  const tops = items.map((other) => other.offsetTop);
  const middles = items.map((other) => other.offsetTop + other.offsetHeight / 2);
  const slot = element('div', { className: 'slot' });
  slot.style.height = `${height}px`;
  list.append(slot);
  // Closing the rows above has moved this one, so it is taken by its middle.
  const listTop = () => list.getBoundingClientRect().top;
  let finger = start.clientY;
  let to = from;
  let frame = 0;

  /** Where the top of the carried row is once it lies at the given place. */
  const landing = (index) => {
    if (index <= from) return tops[index];
    return tops[index] + items[index].offsetHeight - height;
  };
  const move = () => {
    const last = tops.at(-1) + items.at(-1).offsetHeight - height;
    const top = Math.min(Math.max(finger - listTop() - height / 2, 0), last);
    const middle = top + height / 2;
    to = middles.filter((other, index) => index !== from && other < middle).length;
    item.style.translate = `0 ${top - tops[from]}px`;
    slot.style.translate = `0 ${landing(to)}px`;
    items.forEach((other, index) => {
      if (other === item) return;
      const isPassed = index > from ? index <= to : index >= to;
      const way = index > from ? -(height + gap) : height + gap;
      other.style.translate = isPassed ? `0 ${way}px` : '';
    });
  };
  const scroll = () => {
    const above = Math.min(finger - EDGE_PIXELS, 0);
    const below = Math.max(finger - (innerHeight - EDGE_PIXELS), 0);
    if (above + below) {
      scrollBy(0, (above + below) / 6);
      move();
    }
    frame = requestAnimationFrame(scroll);
  };
  const follow = (event) => {
    finger = event.clientY;
    move();
  };
  const end = (event) => {
    cancelAnimationFrame(frame);
    button.removeEventListener('pointermove', follow);
    button.removeEventListener('pointerup', end);
    button.removeEventListener('pointercancel', end);
    if (event.type === 'pointercancel') to = from;
    item.classList.add('landing');
    item.style.translate = `0 ${landing(to) - tops[from]}px`;
    setTimeout(() => {
      slot.remove();
      list.classList.remove('is-sorting');
      item.classList.remove('carried', 'landing');
      for (const other of items) other.style.translate = '';
      if (to !== from) list.insertBefore(item, items[to > from ? to + 1 : to] ?? null);
      done(to !== from);
    }, LANDING_MILLIS);
  };
  button.addEventListener('pointermove', follow);
  button.addEventListener('pointerup', end);
  button.addEventListener('pointercancel', end);
  move();
  frame = requestAnimationFrame(scroll);
};

const pair = async (code) => {
  const answer = await ask('/api/pair', 'POST', code);
  if (!answer) return;
  find('pair-error').textContent = answer.ok ? '' : texts[answer.status];
  if (answer.ok) await refresh();
  else disconnected();
};

const explain = (reply) => {
  const { problem = '', button } = reply ?? {};
  find('problem').textContent = problem;
  find('help').replaceChildren(...(problem && button ? [pressable(button)] : []));
  find('help').hidden = !(problem && button);
};

document.documentElement.lang = language;
for (const node of document.querySelectorAll('[data-text]'))
  node.textContent = texts[node.dataset.text];
find('pair-icon').append(draw(phoneIcon));
find('unreachable').textContent = texts.unreachable;

find('pair').addEventListener('submit', (event) => {
  event.preventDefault();
  pair(find('code').value);
});
find('field').addEventListener('submit', async (event) => {
  event.preventDefault();
  const submitted = screen.field;
  if (!submitted) return;
  explain();
  const generation = formGeneration;
  const { button, busy } = submitted;
  const send = find('send');
  send.disabled = true;
  label(busy);
  const reply = await act(button.action, find('value').value);
  // A reply from a form that was closed and maybe opened again belongs to nobody.
  if (generation !== formGeneration || !screen.field) return;
  explain(reply);
  if (reply && (!reply.problem || screen.field.isPin)) find('value').value = '';
  send.disabled = false;
  // The next question may have another button.
  label(screen.field.button);
});
find('value').addEventListener('input', () => explain());
find('leave').addEventListener('click', async () => {
  find('device').open = false;
  // The app may stop answering before it has said yes.
  await fetch('/api/leave', { method: 'POST' }).catch(() => {});
  disconnected();
});
document.addEventListener('click', (event) => {
  if (!find('device').contains(event.target)) find('device').open = false;
});
document.addEventListener('visibilitychange', refresh);
setInterval(refresh, REFRESH_MILLIS);

// The code comes behind the `#` of the address, which a browser never sends.
const code = location.hash.slice(1);
history.replaceState(null, '', '/');
if (code) await pair(code);
else await refresh();
