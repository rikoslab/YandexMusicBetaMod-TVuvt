const { test } = require('node:test');
const assert = require('node:assert/strict');
const { JSDOM } = require('jsdom');
const fs = require('node:fs');
const read = (name) => fs.readFileSync(__dirname + '/../app/src/main/assets/' + name, 'utf8');
function service(t, origin) {
  const dom = new JSDOM(
    '<main><button id="a">Первый</button><button id="b">Второй</button></main><section data-test-id="PLAYERBAR_DESKTOP"><button id="pause" aria-label="Пауза"></button></section><div data-test-id="VIBE_BLOCK"><button id="wave">Слушать</button></div>',
    { url: origin, runScripts: 'outside-only' },
  );
  t.after(() => dom.window.close());
  const d = dom.window.document;
  const nodes = Array.from(d.querySelectorAll('button'));
  nodes.forEach((button, i) => {
    button.getBoundingClientRect = () => ({
      width: 50,
      height: 40,
      left: 100 * i,
      right: 100 * i + 50,
      top: 0,
      bottom: 40,
    });
    button.scrollIntoView = () => {};
    button.onclick = () => (button.dataset.hit = '1');
  });
  d.elementFromPoint = (x) => nodes[Math.floor(x / 100)];
  dom.window.eval(read('music.js'));
  return { api: dom.window.__yanTv, d };
}

test('service adapter only styles Music, delegates OK, wave and transport to visible controls', (t) => {
  const { d, api } = service(t, 'https://music.yandex.ru/');
  api.configure({ accent: 1, kids: false });
  assert.ok(d.querySelector('style').textContent.includes('#4a9eff'));
  api.command('arrows');
  assert.equal(d.querySelector('[data-yan-focus]').id, 'wave');
  api.command('left');
  api.command('left');
  api.command('enter');
  assert.equal(d.getElementById('b').dataset.hit, '1');
  assert.equal(api.command('pause'), true);
  assert.equal(d.getElementById('pause').dataset.hit, '1');
  assert.equal(api.command('next'), false);
  api.wave();
  assert.equal(d.getElementById('wave').dataset.hit, '1');
  api.command('pointer');
  assert.equal(d.querySelector('[data-yan-focus]'), null);
});
test('sign-in and unrelated sites never initialize the adapter', (t) => {
  for (const url of [
    'https://passport.yandex.ru/auth',
    'https://music.yandex.ru.example.com/',
    'http://music.yandex.ru/',
  ]) {
    const { api, d } = service(t, url);
    assert.equal(api, undefined);
    assert.equal(d.querySelector('style'), null);
  }
});
test('likes follows the active account playlist link without toggling a like', (t) => {
  const { api, d } = service(t, 'https://music.yandex.ru/collection');
  const a = d.createElement('a');
  a.href = '/playlists/liked';
  a.textContent = 'Мне нравится';
  a.getBoundingClientRect = () => ({ width: 80, height: 40, left: 0, top: 80, right: 80, bottom: 120 });
  a.scrollIntoView = () => {};
  d.body.appendChild(a);
  d.elementFromPoint = () => a;
  let clicked = false;
  a.onclick = (e) => {
    e.preventDefault();
    clicked = true;
  };
  api.likes();
  assert.ok(clicked);
});

test('TV reads the visible player only and reports available controls, artist and time', (t) => {
  const { api, d } = service(t, 'https://music.yandex.ru/collection');
  const bar = d.querySelector('section');
  bar.insertAdjacentHTML('afterbegin', `
    <a href="/album/4/track/5">First song</a>
    <a href="/artist/3">One</a><a href="/artist/4">Two</a>
    <time>1:03:09</time><time>1:10:00</time>
    <button aria-label="Следующий трек" disabled></button>
  `);
  const p = api.snapshot();
  assert.equal(p.title, 'First song');
  assert.equal(p.artist, 'One, Two');
  assert.equal(p.playing, true);
  assert.equal(p.duration, 4200);
  assert.equal(p.position, 3789);
  assert.equal(p.toggle, true);
  assert.equal(p.next, false);
  assert.equal(api.command('toggle'), true);
  const pause = d.getElementById('pause');
  assert.equal(pause.dataset.hit, '1');
  pause.removeAttribute('aria-label');
  pause.setAttribute('data-test-id', 'PLAY_BUTTON');
  assert.equal(api.snapshot().playing, false);
  assert.equal(api.command('pause'), false);
  assert.equal(api.command('play'), true);
  pause.setAttribute('data-test-id', 'NEXT_TRACK_BUTTON');
  assert.equal(api.snapshot().next, true);
  assert.equal(api.snapshot().toggle, false);
  pause.disabled = true;
  assert.equal(api.snapshot(), null);
  bar.remove();
  d.getElementById('a').setAttribute('data-test-id', 'PLAY_BUTTON');
  assert.equal(api.command('play'), false);
});

test('Media Session updates title without reading unrelated page text or fetching art', (t) => {
  const { api, d } = service(t, 'https://music.yandex.ru/');
  const w = d.defaultView;
  const meta = { title: 'Night\n  drive', artist: 'Studio' };
  Object.defineProperty(w.navigator, 'mediaSession', { value: { metadata: meta } });
  w.fetch = () => assert.fail('cover must not trigger a request');
  d.querySelector('section').insertAdjacentHTML('beforeend', '<img src="/no-cover">');
  assert.deepEqual(JSON.parse(JSON.stringify(api.snapshot())), {
    title: 'Night drive', artist: 'Studio', position: 0, duration: 0,
    playing: true, toggle: true, previous: false, next: false,
  });
  meta.title = 'a'.repeat(300);
  assert.equal(api.snapshot().title.length, 160);
  assert.equal(api.command('previous'), false);
});

test('same six accent choices and player controls as the desktop UI', (t) => {
  const path = require('node:path');
  const source = (p) => fs.readFileSync(path.join(__dirname, '../../src/mod/features/', p), 'utf8');
  const themes = source('ui/components/custom-themes.tsx');
  const desktop = source('utils/player.ts');
  const colors = JSON.parse(themes.match(/const ACCENT_COLORS = (\[.*?\])/)[1]);
  const { api, d } = service(t, 'https://music.yandex.ru/');
  const java = read('../java/dev/rikoslab/yandexmodtv/TvMenu.java').toLowerCase();
  assert.equal(colors.length, 6);
  for (const [i, color] of colors.entries()) {
    api.configure({ accent: i });
    assert.ok(d.querySelector('style').textContent.includes(color.toLowerCase()));
    assert.ok(java.includes(color.toLowerCase().replace('#', '0xff')));
  }
  for (const id of ['PLAYERBAR_DESKTOP', 'PLAY_BUTTON', 'PAUSE_BUTTON']) {
    assert.ok(desktop.includes(id));
    assert.ok(read('music.js').includes(id));
  }
});
