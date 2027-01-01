// TV-specific presentation and spatial controls for the Music website.
// This script runs only in a top-level music.yandex.ru document.
(function () {
  'use strict';
  if (window !== top || location.origin !== 'https://music.yandex.ru') return;
  if (window.__yanTv) return;
  const one = (selector, root) => (root || document).querySelector(selector);
  const all = (selector, root) => Array.from((root || document).querySelectorAll(selector));
  const selector =
    'a[href],button,[role="button"],[role="tab"],[role="link"],[role="option"],[role="menuitem"],[role="switch"],[tabindex],input,textarea,select,[contenteditable=true]';
  const player =
    '[data-test-id="PLAYERBAR_DESKTOP"],[data-test-id="FULLSCREEN_PLAYER_MODAL"],[class*="PlayerBar_root"],[class*="PlayerBarDesktop_root"]';
  const colors = ['#fed42b', '#4a9eff', '#34c72c', '#e74343', '#b74bd9', '#f161c4'];
  let target = null,
    style = null,
    mode = false,
    intent = 0;
  function configure(p) {
    if (!style) {
      style = document.createElement('style');
      const nonceScript = one('script[nonce]');
      if (nonceScript && nonceScript.nonce) style.nonce = nonceScript.nonce;
      (document.head || document.documentElement).appendChild(style);
    }
    const accent = colors[p.accent] || colors[0];
    const font = ['', 'sans-serif', 'serif'][p.font];
    const hide = ['kids', 'concerts', 'non-music']
      .filter((route) => p[route] === false)
      .map(
        (route) =>
          '[data-test-id="NAVBAR"] a[href="/' +
          route +
          '"],nav a[href="/' +
          route +
          '"]{display:none!important}',
      )
      .join('');
    style.textContent =
      ':root,.ym-dark-theme,.ym-light-theme{--ym-controls-color-primary-default-enabled:' +
      accent +
      '!important;--ym-controls-color-primary-default-hovered:' +
      accent +
      '!important}' +
      '[data-yan-focus]{outline:4px solid ' +
      accent +
      '!important;outline-offset:-2px!important;box-shadow:0 0 0 3px #080810!important;opacity:1!important;scroll-margin:68px!important;position:relative;z-index:4}' +
      'button,a,[role=button]{scroll-margin:3rem}button,[role=button]{min-height:32px}' +
      (font ? 'body,button,input,textarea,a,h1,h2,h3,p{font-family:' + font + '!important}' : '') +
      (p.paint !== false
        ? player + '{--player-average-color-background:' + accent + '35!important}'
        : '') +
      (p.motion === false
        ? '[data-test-id="VIBE_ANIMATION"]{visibility:hidden!important} [data-test-id="VIBE_BLOCK"] *{animation:none!important;transition:none!important}'
        : '') +
      hide;
  }
  function visible(el) {
    if (
      el.matches(':disabled,[aria-disabled=true],input[type=hidden]') ||
      el.closest('[hidden],[inert],[aria-hidden=true]')
    )
      return false;
    const r = el.getBoundingClientRect();
    if (
      r.width < 6 ||
      r.height < 6 ||
      r.right <= 0 ||
      r.bottom <= 0 ||
      r.left >= innerWidth ||
      r.top >= innerHeight
    )
      return false;
    const s = getComputedStyle(el);
    if (
      s.display === 'none' ||
      s.visibility === 'hidden' ||
      s.opacity === '0' ||
      s.pointerEvents === 'none'
    )
      return false;
    const x = (Math.max(0, r.left) + Math.min(innerWidth, r.right)) / 2;
    const y = (Math.max(0, r.top) + Math.min(innerHeight, r.bottom)) / 2;
    const at = document.elementFromPoint(x, y);
    return !!at && (el === at || el.contains(at));
  }
  function focus(el) {
    if (target) target.removeAttribute('data-yan-focus');
    target = el;
    if (el && !mode) {
      el.setAttribute('data-yan-focus', '');
      if (!el.matches('input,textarea,select,[contenteditable=true]'))
        el.focus({ preventScroll: true });
      el.scrollIntoView({ block: 'nearest', inline: 'nearest', behavior: 'auto' });
    }
  }
  function options() {
    const dialog = all('[role=dialog],dialog[open],[aria-modal=true]')
      .filter((el) => el.getBoundingClientRect().width > 0)
      .pop();
    return all(selector, dialog || document).filter(visible);
  }
  function start() {
    const list = options();
    const first =
      list.find((el) => el.closest('[data-test-id="VIBE_BLOCK"]')) ||
      list.find((el) => el.closest('main,[role=main]')) ||
      list[0];
    if (first) focus(first);
  }
  const label = (el) =>
    [
      el.getAttribute('aria-label'),
      el.title,
      el.getAttribute('data-test-id'),
      el.textContent.slice(0, 65),
    ]
      .filter(Boolean)
      .join(' ');
  function wave() {
    const id = ++intent;
    let runs = 0;
    function attempt() {
      if (id !== intent) return;
      const box = one('[data-test-id="VIBE_BLOCK"],[class*="VibeBlock_root"]');
      const b =
        box &&
        all('button,[role=button]', box).find(
          (el) =>
            visible(el) &&
            /слушать|играть|запустить|включить|моя волна|play|vibe_play/i.test(label(el)) &&
            !/настро|пауз|pause|откл/i.test(label(el)),
        );
      if (b) {
        focus(b);
        b.click();
        return;
      }
      if (++runs < 14) setTimeout(attempt, 350);
      else if (!target) start();
    }
    attempt();
  }
  // The liked playlist URL is account-specific. Only navigate an actual playlist link.
  function likes() {
    const id = ++intent;
    let runs = 0;
    function attempt() {
      if (id !== intent || location.pathname !== '/collection') return;
      const a = all('a[href]').find(
        (el) =>
          el.origin === location.origin &&
          /^\/(playlists\/|users\/[^/]+\/playlists\/)/.test(el.pathname) &&
          /мне нравится|любимые треки|liked songs/i.test(label(el)) &&
          visible(el),
      );
      if (a) {
        focus(a);
        a.click();
        return;
      }
      if (++runs < 12) setTimeout(attempt, 350);
    }
    attempt();
  }
  function scroll(dx, dy) {
    const prop = dx ? 'scrollLeft' : 'scrollTop',
      size = dx ? 'scrollWidth' : 'scrollHeight',
      client = dx ? 'clientWidth' : 'clientHeight';
    let box = target && target.parentElement;
    while (box) {
      const s = getComputedStyle(box);
      if (/auto|scroll/.test(dx ? s.overflowX : s.overflowY) && box[size] > box[client] + 3) {
        const before = box[prop];
        box[prop] += Math.round((dx || dy) * box[client] * 0.59);
        if (box[prop] !== before) return;
      }
      box = box.parentElement;
    }
    window.scrollBy(dx * innerWidth * 0.52, dy * innerHeight * 0.55);
  }
  function move(dx, dy) {
    const list = options();
    if (!target || !list.includes(target)) {
      if (list.length) start();
      else scroll(dx, dy);
      return;
    }
    const a = target.getBoundingClientRect();
    let best = null,
      score = Infinity;
    list.forEach((el) => {
      if (el === target || el.contains(target) || target.contains(el)) return;
      const b = el.getBoundingClientRect();
      const x = (b.left + b.right - a.left - a.right) / 2,
        y = (b.top + b.bottom - a.top - a.bottom) / 2;
      const along = dx * x + dy * y,
        across = Math.abs(dy * x + dx * y);
      if (along < 4) return;
      const gap = dx
        ? Math.max(0, b.top - a.bottom, a.top - b.bottom)
        : Math.max(0, b.left - a.right, a.left - b.right);
      const s = along + across * 0.75 + gap * 3.6;
      if (s < score) {
        score = s;
        best = el;
      }
    });
    if (best) focus(best);
    else scroll(dx, dy);
  }
  // These selectors match the desktop fork's utils/player.ts. Only use the
  // public controls of the active player, never buttons on recommendation cards.
  function buttons(bar) {
    const found = {};
    for (const el of all('button,[role=button]', bar)) {
      if (!visible(el)) continue;
      const id = el.getAttribute('data-test-id') || '';
      const name = el.getAttribute('aria-label') || el.title || el.textContent.trim();
      if (/^(PLAYERBAR_)?PAUSE_BUTTON$/.test(id) || /^(пауза|приостановить|pause\b)/i.test(name))
        found.pause = el;
      else if (/^(PLAYERBAR_)?PLAY_BUTTON$/.test(id) || /^(воспроизвести|играть|продолжить|слушать|play\b)/i.test(name))
        found.play = el;
      else if (/^(PLAYERBAR_)?NEXT(_TRACK)?_BUTTON$/.test(id) || /^(следующ|next\b)/i.test(name))
        found.next = el;
      else if (/^(PLAYERBAR_)?PREV(IOUS)?(_TRACK)?_BUTTON$/.test(id) || /^(предыдущ|prev)/i.test(name))
        found.previous = el;
    }
    found.toggle = found.pause || found.play;
    return found;
  }
  function activePlayer() {
    for (const bar of all(player)) {
      const controls = buttons(bar);
      if (controls.toggle || controls.next || controls.previous) return { bar, controls };
    }
    return null;
  }
  function transport(action) {
    const current = activePlayer();
    const button = current && current.controls[action];
    if (!button) return false;
    button.click();
    return true;
  }

  function timing(bar) {
    const audio = all('audio').find((el) => !el.paused && Number.isFinite(el.duration));
    if (audio) return [Math.floor(audio.currentTime), Math.floor(audio.duration)];
    const nodes = all('time,[class*="imecode"],[data-test-id*="TIMECODE"]', bar);
    const stamps = nodes.map((el) => el.textContent.trim()).filter((s) => /^(?:\d+:)?\d{1,3}:\d{2}$/.test(s));
    const secs = (s) => s.split(':').reduce((n, part) => n * 60 + Number(part), 0);
    return stamps.length >= 2 ? [secs(stamps[0]), secs(stamps[stamps.length - 1])] : [0, 0];
  }

  // Reuse a decoded image only when the browser permits it. Never fetch
  // artwork or audio, and never send an address to the Android process.
  let previousArt = '';
  function artwork(bar, key) {
    const img = one('img[src]', bar);
    const tag = img && img.complete && img.naturalWidth > 0 ? key + img.currentSrc : '';
    if (tag === previousArt) return undefined;
    previousArt = tag;
    if (!tag) return '';
    try {
      const c = document.createElement('canvas');
      c.width = c.height = 384;
      c.getContext('2d').drawImage(img, 0, 0, 384, 384);
      return c.toDataURL('image/jpeg', 0.84).split(',')[1] || '';
    } catch (_) {
      return '';
    }
  }
  function snapshot() {
    const current = activePlayer();
    if (!current) {
      previousArt = '';
      return null;
    }
    const { bar, controls } = current;
    const meta = navigator.mediaSession && navigator.mediaSession.metadata;
    const titleNode = one('a[href*="/track/"],[data-test-id="TRACK_TITLE"],[class*="Meta_title"]', bar);
    const authors = all('a[href*="/artist/"]', bar).map((a) => a.textContent.trim()).filter(Boolean);
    const clean = (s) => String(s || '').replace(/\s+/g, ' ').trim().slice(0, 160);
    const title = clean((meta && meta.title) || (titleNode && titleNode.textContent));
    const artist = clean((meta && meta.artist) || authors.join(', '));
    const [position, duration] = timing(bar);
    return {
      title, artist, position, duration, playing: !!controls.pause,
      toggle: !!controls.toggle, previous: !!controls.previous, next: !!controls.next,
      artwork: artwork(bar, title + artist),
    };
  }
  function command(k) {
    ++intent;
    if (['play', 'pause', 'toggle', 'next', 'previous'].includes(k)) return transport(k);
    if (k === 'pointer') {
      mode = true;
      focus(null);
      return;
    }
    if (k === 'arrows') {
      mode = false;
      start();
      return;
    }
    if (k === 'enter') {
      if (!target || !visible(target)) {
        start();
        return;
      }
      if (target.matches('input,textarea,select,[contenteditable=true]')) {
        const r = target.getBoundingClientRect();
        return [
          Math.round(((r.left + r.width / 2) * 10000) / innerWidth),
          Math.round(((r.top + r.height / 2) * 10000) / innerHeight),
        ];
      }
      target.click();
      return;
    }
    if (k === 'left') move(-1, 0);
    if (k === 'right') move(1, 0);
    if (k === 'up') move(0, -1);
    if (k === 'down') move(0, 1);
  }
  window.__yanTv = { snapshot, configure: configure, command: command, wave: wave, likes: likes, start: start };
})();
