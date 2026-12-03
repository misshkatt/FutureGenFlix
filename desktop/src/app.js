/* FutureGen Flix desktop — renderer.
 * Developed by Md Mishkatullah, FutureGen Academy. */
'use strict';

// ======================================================================= helpers
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => Array.from(r.querySelectorAll(s));

function h(tag, props, ...kids) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v === false || v == null) continue;
    if (k === 'class') e.className = v;
    else if (k === 'style') e.style.cssText = v;
    else if (k === 'text') e.textContent = v;
    else if (k.startsWith('on')) e.addEventListener(k.slice(2), v);
    else e.setAttribute(k, v);
  }
  for (const c of kids.flat()) {
    if (c == null || c === false) continue;
    e.append(c instanceof Node ? c : document.createTextNode(String(c)));
  }
  return e;
}

const P = 'fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"';
const ICONS = {
  play: '<path d="M7.5 4.5 19.5 12 7.5 19.5z" fill="currentColor" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round"/>',
  pause: '<rect x="6" y="4.5" width="4" height="15" rx="1.3" fill="currentColor"/><rect x="14" y="4.5" width="4" height="15" rx="1.3" fill="currentColor"/>',
  back: `<path ${P} d="M15 5 8 12l7 7"/>`,
  chevL: `<path ${P} d="M15 5 8 12l7 7"/>`,
  chevR: `<path ${P} d="m9 5 7 7-7 7"/>`,
  search: `<circle ${P} cx="10.5" cy="10.5" r="6.5"/><path ${P} d="m15.5 15.5 5 5"/>`,
  settings: `<circle ${P} cx="12" cy="12" r="3"/><path ${P} d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/>`,
  plus: `<path ${P} d="M12 5v14M5 12h14"/>`,
  check: `<path ${P} d="m5 12.5 5 5L19.5 7"/>`,
  info: `<circle ${P} cx="12" cy="12" r="9"/><path ${P} d="M12 11v5.5"/><circle cx="12" cy="7.6" r="1.3" fill="currentColor"/>`,
  close: `<path ${P} d="M6 6l12 12M18 6 6 18"/>`,
  rew: `<path ${P} d="M4 12a8 8 0 1 0 3-6.2"/><path d="M3 3.5 8.6 4.6 5.4 9z" fill="currentColor"/><text x="12" y="15.2" font-size="7.5" font-weight="800" text-anchor="middle" fill="currentColor" font-family="Segoe UI,sans-serif">10</text>`,
  fwd: `<path ${P} d="M20 12a8 8 0 1 1-3-6.2"/><path d="M21 3.5 15.4 4.6 18.6 9z" fill="currentColor"/><text x="12" y="15.2" font-size="7.5" font-weight="800" text-anchor="middle" fill="currentColor" font-family="Segoe UI,sans-serif">10</text>`,
  audio: `<path ${P} d="M4 9.5h4L13 5v14l-5-4.5H4z"/><path ${P} d="M16 9a4 4 0 0 1 0 6M18.5 6.5a7.5 7.5 0 0 1 0 11"/>`,
  volume: `<path d="M4 9.5h4L13 5v14l-5-4.5H4z" fill="currentColor"/><path ${P} d="M16 9a4 4 0 0 1 0 6M18.5 6.5a7.5 7.5 0 0 1 0 11"/>`,
  mute: `<path d="M4 9.5h4L13 5v14l-5-4.5H4z" fill="currentColor"/><path ${P} d="m16.5 9.5 5 5M21.5 9.5l-5 5"/>`,
  subs: `<rect ${P} x="3" y="5" width="18" height="14" rx="2.5"/><path ${P} d="M7 11h3.5M13 11h4M7 15h6M15.5 15H17"/>`,
  speed: `<path ${P} d="M4.5 17.5a8.5 8.5 0 1 1 15 0"/><path ${P} d="m12 14 4.5-5"/><circle cx="12" cy="14" r="1.6" fill="currentColor"/>`,
  next: '<path d="M5.5 5.5 14.5 12l-9 6.5z" fill="currentColor"/><rect x="16.5" y="5" width="2.5" height="14" rx="1" fill="currentColor"/>',
  external: `<path ${P} d="M13.5 4H20v6.5M20 4l-9 9M17 14v6H4V7h6"/>`,
  pip: `<rect ${P} x="3" y="5" width="18" height="14" rx="2"/><rect x="12" y="12" width="6" height="4.5" rx="1" fill="currentColor"/>`,
  fullscreen: `<path ${P} d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"/>`,
  exitfull: `<path ${P} d="M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5"/>`,
  download: `<path ${P} d="M12 4v11M7 10.5l5 5 5-5M5 20h14"/>`,
  share: `<path ${P} d="M6 12 18 5M6 12l12 7"/><circle cx="18" cy="5" r="2.6" fill="currentColor"/><circle cx="6" cy="12" r="2.6" fill="currentColor"/><circle cx="18" cy="19" r="2.6" fill="currentColor"/>`,
  folder: `<path ${P} d="M3 6h6l2 2.5h10V19H3z"/>`,
  file: `<rect ${P} x="5" y="3" width="14" height="18" rx="2"/><path d="m10 9 5 3-5 3z" fill="currentColor"/>`,
  server: `<rect ${P} x="4" y="4" width="16" height="6.5" rx="2"/><rect ${P} x="4" y="13.5" width="16" height="6.5" rx="2"/><circle cx="7.6" cy="7.25" r="1.1" fill="currentColor"/><circle cx="7.6" cy="16.75" r="1.1" fill="currentColor"/>`,
  history: `<path ${P} d="M4 12a8 8 0 1 0 2.3-5.6"/><path ${P} d="M12 7.5V12l3 2"/><path d="M3 4v5h5z" fill="currentColor"/>`,
  trash: `<path ${P} d="M4 6.5h16M9 6.5l.5-3h5l.5 3M6 6.5l1 14h10l1-14"/>`,
  aspect: `<rect ${P} x="3" y="5" width="18" height="14" rx="2.5"/><path ${P} d="M7 12V9h3M17 12v3h-3"/>`,
  timer: `<circle ${P} cx="12" cy="13.5" r="7.5"/><path ${P} d="M12 13.5v-4M9.5 2.8h5"/>`,
  link: `<path ${P} d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1"/><path ${P} d="M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1"/>`,
};

function icon(name, cls = 'ic') {
  const s = h('span', { class: cls });
  s.innerHTML = `<svg viewBox="0 0 24 24">${ICONS[name] || ''}</svg>`; // static, trusted markup
  return s;
}
function setIcon(el, name) { el.innerHTML = `<svg viewBox="0 0 24 24">${ICONS[name] || ''}</svg>`; }
$$('[data-icon]').forEach((el) => setIcon(el, el.dataset.icon));

function toast(msg) {
  const t = $('#toast');
  t.textContent = msg;
  t.classList.add('on');
  clearTimeout(toast.t);
  toast.t = setTimeout(() => t.classList.remove('on'), 2600);
}

function time(ms) {
  if (!isFinite(ms) || ms < 0) ms = 0;
  const s = Math.floor(ms / 1000), hh = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), sec = s % 60;
  const p = (n) => String(n).padStart(2, '0');
  return hh > 0 ? `${hh}:${p(m)}:${p(sec)}` : `${p(m)}:${p(sec)}`;
}

function sizeStr(b) {
  if (!b) return '';
  return b >= 1073741824 ? (b / 1073741824).toFixed(2) + ' GB' : Math.round(b / 1048576) + ' MB';
}

function dialog({ title, text, input, buttons }) {
  return new Promise((resolve) => {
    const sheet = $('#sheet');
    const inp = input != null ? h('input', { value: input }) : null;
    const close = (v) => { sheet.classList.add('hidden'); sheet.innerHTML = ''; resolve(v); };
    const box = h('div', { class: 'dialog' },
      h('h3', { text: title }),
      text ? h('p', { text }) : null,
      inp,
      h('div', { class: 'acts' }, buttons.map((b) => h('button', {
        class: 'small-btn' + (b.primary ? ' red' : ''), text: b.label,
        onclick: () => close({ value: b.value, input: inp ? inp.value : null }),
      }))));
    sheet.innerHTML = '';
    sheet.append(box);
    sheet.onclick = (e) => { if (e.target === sheet) close(null); };
    sheet.classList.remove('hidden');
    if (inp) setTimeout(() => inp.focus(), 50);
  });
}

// ======================================================================= storage
const S = {
  get(k, d) { try { const v = localStorage.getItem('fg_' + k); return v == null ? d : JSON.parse(v); } catch { return d; } },
  set(k, v) { localStorage.setItem('fg_' + k, JSON.stringify(v)); },
};
const DEFAULT_BASE = 'http://new.circleftp.net:5000/api';
const base = () => (S.get('api', DEFAULT_BASE) || DEFAULT_BASE).replace(/\/+$/, '');

const Hist = {
  all() { return S.get('hist', {}); },
  key: (id, s, e) => `${id}:${s}:${e}`,
  save(key, meta, pos, dur) {
    if (!key || !dur || !isFinite(dur)) return;
    const h0 = this.all();
    h0[key] = { ...meta, key, pos, dur, time: Date.now() };
    const keys = Object.keys(h0);
    if (keys.length > 300) keys.sort((a, b) => h0[a].time - h0[b].time).slice(0, keys.length - 300).forEach((k) => delete h0[k]);
    S.set('hist', h0);
  },
  entry(key) { return this.all()[key] || null; },
  finished: (e) => e && e.dur > 0 && e.pos > e.dur * 0.94,
  position(key) { const e = this.entry(key); return !e || this.finished(e) ? 0 : e.pos; },
  sorted() { return Object.values(this.all()).sort((a, b) => b.time - a.time); },
  lastFor(id) { return this.sorted().find((e) => e.postId === id) || null; },
  continueList() {
    const seen = new Set(), out = [];
    for (const e of this.sorted()) {
      const pid = e.postId || e.key;
      if (seen.has(pid)) continue;
      seen.add(pid);
      if (e.pos > 15000 && !this.finished(e)) out.push(e);
    }
    return out;
  },
};

const MyList = {
  all() { return S.get('list', []); },
  has(id) { return this.all().some((p) => p.id === id); },
  toggle(p) {
    const l = this.all();
    const i = l.findIndex((x) => x.id === p.id);
    if (i >= 0) { l.splice(i, 1); S.set('list', l); return false; }
    l.unshift(brief(p)); S.set('list', l); return true;
  },
};

// ======================================================================= Circle API
function fixUrl(u) {
  if (!u) return '';
  const bytes = new TextEncoder().encode(u.trim());
  let out = '';
  for (const b of bytes) {
    if (b >= 128 || b <= 32 || ' "<>|{}^`[]\\'.includes(String.fromCharCode(b))) out += '%' + b.toString(16).toUpperCase().padStart(2, '0');
    else out += String.fromCharCode(b);
  }
  return out;
}

async function getText(url) { return await window.native.text(fixUrl(url)); }
async function getJSON(path) { return JSON.parse(await getText(base() + path)); }

function imgUrl(name) {
  if (!name) return '';
  if (/^https?:/.test(name)) return fixUrl(name);
  return base().replace(/\/api$/, '') + '/uploads/' + encodeURIComponent(name);
}

const str = (v) => (v == null ? '' : String(v).trim());
function norm(o) {
  const p = { ...o };
  p.id = str(o.id);
  p.name = str(o.name) || str(o.title) || 'Untitled';
  for (const k of ['image', 'imageSm', 'year', 'quality', 'type', 'watchTime', 'metaData', 'tags']) p[k] = str(o[k]);
  return p;
}
const isVideoPost = (p) => p.type === 'singleVideo' || p.type === 'series';
const isSeries = (p) => p.type === 'series';
const poster = (p) => imgUrl(p.imageSm || p.image);
const backdrop = (p) => imgUrl(p.image || p.imageSm);
const posts = (arr) => (Array.isArray(arr) ? arr.map(norm).filter((p) => isVideoPost(p) && p.id) : []);
function brief(p) {
  const { id, name, title, image, imageSm, year, quality, type, watchTime } = p;
  return { id, name, title, image, imageSm, year, quality, type, watchTime };
}
function badge(p) {
  const q = (p.quality || '').toLowerCase();
  if (q.includes('2160') || q.includes('4k')) return '4K';
  if (q.includes('1080')) return 'HD';
  if (q.includes('720')) return '720p';
  return '';
}
const metaLine = (p) => [p.year, isSeries(p) ? 'Series' : 'Movie', p.watchTime].filter(Boolean).join('  •  ');

function seasons(p) {
  if (!Array.isArray(p.content)) return [];
  const out = [];
  p.content.forEach((s) => {
    if (!s || !Array.isArray(s.episodes)) return;
    const sn = str(s.seasonName) || 'Season ' + (out.length + 1);
    const eps = [];
    s.episodes.forEach((e) => {
      const url = str(e && e.link);
      if (url) eps.push({ season: out.length, index: eps.length, seasonName: sn, title: str(e.title) || 'Episode ' + (eps.length + 1), url });
    });
    if (eps.length) out.push(eps);
  });
  return out;
}
function movieUrl(p) {
  if (typeof p.content === 'string') return p.content.trim();
  if (Array.isArray(p.content) && p.content.length) {
    const f = p.content[0];
    return typeof f === 'string' ? f.trim() : str(f && f.link);
  }
  return '';
}
function playlist(p) {
  if (isSeries(p)) {
    return seasons(p).flat().map((e) => ({
      url: e.url, title: p.name, label: `S${e.season + 1} · E${e.index + 1}  ${e.title}`,
      key: Hist.key(p.id, e.season, e.index), season: e.season, episode: e.index,
    }));
  }
  const u = movieUrl(p);
  return u ? [{ url: u, title: p.name, label: metaLine(p), key: Hist.key(p.id, 0, 0), season: 0, episode: 0 }] : [];
}

const API = {
  async home() {
    const d = await getJSON('/home-page/getHomePagePosts');
    const rows = [];
    const latest = posts(d.latestPost);
    if (latest.length) rows.push({ title: 'New on Circle FTP', posts: latest });
    const pop = posts(d.mostVisitedPosts);
    if (pop.length) rows.push({ title: 'Trending Now', posts: pop });
    (d.categoryPosts || []).forEach((c) => {
      const ps = posts(c.posts);
      if (ps.length) rows.push({ title: str(c.name) || 'More', cat: c.id, posts: ps });
    });
    return { latest: latest.length ? latest : (rows[0] ? rows[0].posts : []), rows };
  },
  async posts(cat, search, page = 1, limit = 30) {
    let q = `/posts?order=desc&page=${page}&limit=${limit}`;
    if (cat) q += `&categoryExact=${cat}`;
    if (search) q += `&searchTerm=${encodeURIComponent(search)}`;
    const d = await getJSON(q);
    if (Array.isArray(d)) return { posts: posts(d), total: 0 };
    return { posts: posts(d.posts), total: (d.pagination && (d.pagination.total || d.pagination.totalPosts)) || 0 };
  },
  async post(id) {
    let d = await getJSON('/posts/' + encodeURIComponent(id));
    if (!('content' in d) && d.post) d = d.post;
    return norm(d);
  },
  _cats: null,
  async categories() {
    if (this._cats) return this._cats;
    const d = await getJSON('/categories');
    const arr = Array.isArray(d) ? d : d.categories || [];
    const m = {};
    arr.forEach((c) => { m[c.id] = str(c.name); });
    return (this._cats = m);
  },
  async indexRoots() {
    const d = await getJSON('/index-links');
    return (d.indexLinks || []).map((g) => ({
      name: str(g.name) || 'Server',
      items: (Array.isArray(g.children) && g.children.length ? g.children : [g])
        .filter((c) => /^https?:/.test(str(c.link))).map((c) => ({ name: str(c.name) || c.link, url: str(c.link), folder: true })),
    })).filter((g) => g.items.length);
  },
  async listDir(url) {
    if (!url.endsWith('/')) url += '/';
    const html = await getText(url);
    const doc = new DOMParser().parseFromString(html, 'text/html');
    const out = [];
    const abs = (href) => { try { return new URL(href, fixUrl(url)).href; } catch { return href; } };
    // h5ai listing
    doc.querySelectorAll('tr').forEach((tr) => {
      const img = tr.querySelector('img[alt]');
      const a = tr.querySelector('a[href]');
      if (!img || !a) return;
      const alt = img.getAttribute('alt');
      if (alt === 'folder-parent') return;
      const sizeTxt = (tr.querySelector('.fb-s') || {}).textContent || '';
      out.push({
        folder: alt.startsWith('folder'), name: a.textContent.trim(), url: abs(a.getAttribute('href')),
        date: ((tr.querySelector('.fb-d') || {}).textContent || '').trim(),
        size: (parseInt(sizeTxt.replace(/[^0-9]/g, ''), 10) || 0) * 1024,
      });
    });
    if (!out.length) {
      const baseFixed = fixUrl(url);
      doc.querySelectorAll('a[href]').forEach((a) => {
        const href = a.getAttribute('href');
        if (!href || href.startsWith('?') || href.startsWith('#') || href.startsWith('..')) return;
        const u = abs(href);
        if (!u.startsWith(baseFixed) || u.length <= baseFixed.length) return;
        let n = decodeURIComponent(u.slice(baseFixed.length));
        const folder = n.endsWith('/');
        if (folder) n = n.slice(0, -1);
        if (n.includes('/')) return;
        out.push({ folder, name: n, url: u, date: '', size: 0 });
      });
    }
    out.sort((a, b) => (a.folder !== b.folder ? (a.folder ? -1 : 1) : a.name.localeCompare(b.name)));
    return out;
  },
};
const MOVIE_CATS = [6, 2, 4, 3, 7, 8, 1, 20, 85];
const SERIES_CATS = [9, 22, 21, 5, 238, 251];

const isVideoFile = (n) => /\.(mkv|mp4|avi|m4v|webm|mov|ts|flv|wmv)$/i.test(n);
const isSubFile = (n) => /\.(srt|vtt)$/i.test(n);
function cleanName(raw) {
  let s = raw.replace(/\.(mkv|mp4|avi|m4v|webm|mov|ts)$/i, '');
  const m = s.match(/(?:^|[\s._(\[-])((?:19|20)\d{2})(?=$|[\s._)\]-])/);
  let year = '';
  if (m && m.index > 0) { year = m[1]; s = s.slice(0, m.index + m[0].indexOf(m[1])); }
  s = s.replace(/[._]/g, ' ').replace(/\[[^\]]*\]/g, '').replace(/\b(480|720|1080|2160)p\b.*$/i, '').replace(/[\s(-]+$/, '').replace(/\s+/g, ' ').trim();
  if (!s) return raw;
  return year ? `${s} (${year})` : s;
}

function friendly(e) {
  const m = String((e && e.message) || e || '');
  if (/fetch failed|ENOTFOUND|ECONNREFUSED|ETIMEDOUT|timeout|aborted|EAI_AGAIN|ECONNRESET|network/i.test(m)) {
    return "Can't reach the Circle FTP server.\nMake sure your PC is on Circle Network (BDIX).\n\nসার্কেল নেটওয়ার্কের সাথে কানেক্টেড আছেন কিনা চেক করুন।";
  }
  return 'Something went wrong.\n' + m.replace(/^Error invoking remote method '[^']+': (Error: )?/, '');
}

// ======================================================================= UI pieces
const view = $('#view');
let currentTab = 'home';
let renderToken = 0;

function loadingEl() { return h('div', { class: 'loading' }, h('div', { class: 'spinner' })); }
function errorEl(e, retry) {
  return h('div', { class: 'error' }, icon('server', 'ic'), h('div', { text: friendly(e) }),
    retry ? h('button', { class: 'btn primary', style: 'margin-top:22px', onclick: retry }, 'Try again') : null);
}

function card(p) {
  const img = h('img', { loading: 'lazy', alt: '' });
  img.onload = () => img.classList.add('ok');
  img.onerror = () => img.remove();
  if (poster(p)) img.src = poster(p);
  const b = badge(p);
  return h('div', { class: 'card', title: p.name, onclick: () => openDetail(p) },
    h('div', { class: 'ph', text: p.name }), img,
    b ? h('span', { class: 'badge' + (b === '4K' ? ' k4' : ''), text: b }) : null,
    isSeries(p) ? h('span', { class: 'tag', text: 'SERIES' }) : null,
    h('div', { class: 'hover' }, p.name, h('small', { text: metaLine(p) })));
}

function row(title, items, onAll) {
  const track = h('div', { class: 'track' }, items);
  const scroll = (d) => track.scrollBy({ left: d * track.clientWidth * 0.85, behavior: 'smooth' });
  return h('section', { class: 'row' },
    h('h2', {}, title, onAll ? h('span', { class: 'all', onclick: onAll }, 'See all ›') : null),
    h('button', { class: 'arrow l', onclick: () => scroll(-1) }, icon('chevL')),
    track,
    h('button', { class: 'arrow r', onclick: () => scroll(1) }, icon('chevR')));
}

function resumeCard(e) {
  const pct = Math.min(100, (e.pos / Math.max(1, e.dur)) * 100);
  const thumb = h('div', { class: 'thumb' }, h('span', { class: 'play' }, icon('play')),
    h('div', { class: 'lbl', text: e.label || '' }), h('div', { class: 'bar' }, h('i', { style: `width:${pct}%` })));
  if (e.image) thumb.style.backgroundImage = `url("${imgUrl(e.image)}")`;
  return h('div', { class: 'wide', title: e.title, onclick: () => resumeEntry(e) }, thumb, h('div', { class: 't', text: e.title }));
}

function resumeEntry(e) {
  if (e.post && e.post.id) openDetail(norm(e.post), true);
  else Player.open(null, [{ url: e.url, title: e.title, label: e.label || '', key: e.key }], 0);
}

function footer() {
  return h('div', { class: 'footer' }, 'Developed by Md Mishkatullah  •  ', h('b', { text: 'FutureGen Academy' }));
}

// ======================================================================= tabs
const topbar = $('#topbar');
view.addEventListener('scroll', () => topbar.classList.toggle('solid', view.scrollTop > 40 || currentTab !== 'home'));

function setTab(tab, arg) {
  currentTab = tab;
  $$('#tabs a').forEach((a) => a.classList.toggle('active', a.dataset.tab === tab));
  topbar.classList.toggle('solid', tab !== 'home');
  view.scrollTop = 0;
  const token = ++renderToken;
  clearInterval(heroTimer);
  view.innerHTML = '';
  const go = { home: Home, movies: () => Shelf(MOVIE_CATS, 'Movies'), series: () => Shelf(SERIES_CATS, 'TV Series'),
    mylist: MyListView, ftp: () => Ftp(arg), search: () => Search(arg), settings: Settings, browse: () => Browse(arg) }[tab];
  go(token);
}
$$('#tabs a').forEach((a) => a.addEventListener('click', () => { $('#searchInput').value = ''; setTab(a.dataset.tab); }));
$('.logo').addEventListener('click', () => setTab('home'));
$('#settingsBtn').addEventListener('click', () => setTab('settings'));

let searchTimer;
$('#searchInput').addEventListener('input', (e) => {
  clearTimeout(searchTimer);
  const q = e.target.value.trim();
  searchTimer = setTimeout(() => (q ? setTab('search', q) : setTab('home')), 450);
});

// ----------------------------------------------------------------------- Home
let heroTimer;
async function Home(token) {
  view.append(loadingEl());
  try {
    const d = await API.home();
    if (token !== renderToken) return;
    view.innerHTML = '';
    const page = h('div', { class: 'page', style: 'padding-top:0' });
    const heroItems = d.latest.slice(0, 6);
    if (heroItems.length) page.append(hero(heroItems));
    else page.append(h('div', { style: 'height:90px' }));
    const cw = Hist.continueList();
    if (cw.length) page.append(row('Continue Watching', cw.map(resumeCard)));
    d.rows.forEach((r) => page.append(row(r.title, r.posts.map(card), r.cat ? () => setTab('browse', { cat: r.cat, title: r.title }) : null)));
    page.append(footer());
    view.append(page);
  } catch (e) {
    if (token !== renderToken) return;
    view.innerHTML = '';
    const page = h('div', { class: 'page' }, errorEl(e, () => setTab('home')));
    const cw = Hist.continueList();
    if (cw.length) page.append(row('Continue Watching', cw.map(resumeCard)));
    view.append(page);
  }
}

function hero(items) {
  let i = 0;
  const bg = h('div', { class: 'bg' });
  const meta = h('div', { class: 'meta' });
  const title = h('div', { class: 'title' });
  const desc = h('div', { class: 'desc' });
  const listBtn = h('button', { class: 'btn glass' });
  const dots = h('div', { class: 'dots' }, items.map((_, k) => h('i', { onclick: () => { i = k; show(); restart(); } })));
  const show = () => {
    const p = items[i];
    bg.style.opacity = 0.3;
    setTimeout(() => { bg.style.backgroundImage = `url("${backdrop(p)}")`; bg.style.opacity = 1; }, 180);
    meta.textContent = [metaLine(p), p.quality].filter(Boolean).join('  •  ');
    title.textContent = p.name;
    desc.textContent = p.metaData || '';
    listBtn.innerHTML = '';
    listBtn.append(icon(MyList.has(p.id) ? 'check' : 'plus'), 'My List');
    $$('i', dots).forEach((d, k) => d.classList.toggle('on', k === i));
  };
  listBtn.onclick = () => { const on = MyList.toggle(items[i]); toast(on ? 'Added to My List' : 'Removed from My List'); show(); };
  const restart = () => {
    clearInterval(heroTimer);
    heroTimer = setInterval(() => { if (!document.hidden && $('#player').classList.contains('hidden')) { i = (i + 1) % items.length; show(); } }, 8000);
  };
  const el = h('div', { class: 'hero' }, bg,
    h('div', { class: 'info' }, meta, title, desc,
      h('div', { class: 'btns' },
        h('button', { class: 'btn primary', onclick: () => openDetail(items[i], true) }, icon('play'), 'Play'),
        h('button', { class: 'btn glass', onclick: () => openDetail(items[i]) }, icon('info'), 'More Info'),
        listBtn)),
    items.length > 1 ? dots : null);
  show();
  restart();
  return el;
}

// ----------------------------------------------------------------------- Movies / Series
async function Shelf(ids, title, token) {
  token = token || renderToken;
  const page = h('div', { class: 'page' }, h('h1', { text: title }));
  const load = loadingEl();
  page.append(load);
  view.append(page);
  try {
    const names = await API.categories();
    if (token !== renderToken) return;
    load.remove();
    for (const id of ids) {
      if (Object.keys(names).length && !(id in names)) continue;
      const slot = h('div');
      page.append(slot);
      const name = names[id] || 'Category ' + id;
      API.posts(id, null, 1, 24).then((r) => {
        if (token === renderToken && r.posts.length) slot.append(row(name, r.posts.map(card), () => setTab('browse', { cat: id, title: name })));
      }).catch(() => {});
    }
  } catch (e) {
    load.replaceWith(errorEl(e, () => setTab(currentTab)));
  }
}

// ----------------------------------------------------------------------- grid pages (browse / search)
function pagedGrid(token, page, fetchPage, emptyText) {
  const grid = h('div', { class: 'grid' });
  const status = h('div', { class: 'status', text: 'Loading...' });
  page.append(grid, status);
  let n = 1, loading = false, more = true, count = 0;
  const next = async () => {
    if (loading || !more) return;
    loading = true;
    try {
      const r = await fetchPage(n);
      if (token !== renderToken) return;
      r.posts.forEach((p) => grid.append(card(p)));
      count += r.posts.length;
      n++;
      more = r.posts.length >= 30;
      status.textContent = count === 0 ? emptyText : more ? '' : `${r.total || count} titles`;
      if (r.onCount) r.onCount(r.total || count);
    } catch (e) {
      status.textContent = friendly(e);
    } finally {
      loading = false;
    }
  };
  const onScroll = () => {
    if (token !== renderToken) return view.removeEventListener('scroll', onScroll);
    if (view.scrollTop + view.clientHeight > view.scrollHeight - 900) next();
  };
  view.addEventListener('scroll', onScroll);
  next();
}

function Browse(arg, token) {
  token = token || renderToken;
  const page = h('div', { class: 'page' }, h('h1', { text: arg.title }));
  view.append(page);
  pagedGrid(token, page, (n) => API.posts(arg.cat, null, n, 30), 'Nothing here yet.');
}

function Search(q, token) {
  token = token || renderToken;
  const lead = h('div', { class: 'lead', text: `Searching "${q}"...` });
  const page = h('div', { class: 'page' }, h('h1', { text: 'Search' }), lead);
  view.append(page);
  pagedGrid(token, page, async (n) => {
    const r = await API.posts(null, q, n, 30);
    if (n === 1) lead.textContent = r.posts.length ? `Results for "${q}"` : `Nothing found for "${q}". Try a shorter keyword.`;
    return r;
  }, '');
}

// ----------------------------------------------------------------------- My List
function MyListView() {
  const page = h('div', { class: 'page' }, h('h1', { text: 'My List' }));
  const list = MyList.all().map(norm);
  if (!list.length) page.append(h('div', { class: 'lead', text: 'Your list is empty. Click "My List" on any title to save it here.' }));
  else page.append(h('div', { class: 'grid' }, list.map(card)));
  const cw = Hist.continueList();
  if (cw.length) { page.append(h('div', { style: 'height:30px' })); page.append(row('Continue Watching', cw.map(resumeCard))); }
  page.append(footer());
  view.append(page);
}

// ----------------------------------------------------------------------- FTP browser
async function Ftp(url, token) {
  token = token || renderToken;
  const page = h('div', { class: 'page' }, h('h1', { text: url ? 'FTP Browser' : 'FTP Servers' }));
  const filter = h('input', { placeholder: 'Filter this folder...', spellcheck: 'false' });
  const crumbs = h('div', { class: 'crumbs' },
    url ? h('button', { class: 'small-btn', onclick: () => {
      const u = url.replace(/\/+$/, '');
      const up = u.slice(0, u.lastIndexOf('/') + 1);
      setTab('ftp', /^https?:\/\/[^/]+\/$/.test(up) || up.length < 10 ? null : up);
    } }, '‹ Up') : null,
    url ? h('button', { class: 'small-btn', onclick: () => setTab('ftp', null) }, 'All servers') : null,
    filter,
    h('button', { class: 'small-btn', onclick: openLink }, '+ Open link'));
  page.append(crumbs);
  if (url) page.append(h('div', { class: 'lead', style: 'padding-top:0;word-break:break-all', text: decodeURIComponent(url) }));
  const list = h('div', { class: 'list' }, loadingEl());
  page.append(list);
  view.append(page);
  let entries = [];
  const render = () => {
    const f = filter.value.trim().toLowerCase();
    list.innerHTML = '';
    const videos = entries.filter((e) => !e.folder && e.url && isVideoFile(e.name));
    let shown = 0;
    for (const e of entries) {
      if (f && !e.name.toLowerCase().includes(f)) continue;
      if (e.group) { list.append(h('div', { class: 'group', text: e.name })); continue; }
      const video = !e.folder && isVideoFile(e.name);
      if (!e.folder && !video && !isSubFile(e.name)) continue;
      shown++;
      const acts = video ? h('div', { class: 'act' },
        h('button', { class: 'icon-btn', title: 'Open in VLC / PotPlayer', onclick: (ev) => { ev.stopPropagation(); openPlayer(e.url); } }, icon('external')),
        h('button', { class: 'icon-btn', title: 'Download', onclick: (ev) => { ev.stopPropagation(); download(e.url); } }, icon('download')),
        h('button', { class: 'icon-btn', title: 'Copy link', onclick: (ev) => { ev.stopPropagation(); navigator.clipboard.writeText(fixUrl(e.url)); toast('Link copied'); } }, icon('link'))) : null;
      list.append(h('div', {
        class: 'li', onclick: () => {
          if (e.folder) setTab('ftp', e.url);
          else if (video) Player.open(null, videos.map((v, k) => ({ url: v.url, title: cleanName(v.name), label: videos.length > 1 ? `${k + 1} / ${videos.length}` : v.name, key: 'f:' + v.url })), videos.indexOf(e));
          else download(e.url);
        },
      }, h('span', { class: 'ico' + (e.folder ? ' folder' : '') }, icon(e.folder ? 'folder' : video ? 'file' : 'subs')),
      h('div', { class: 'tx' }, h('b', { text: e.folder ? e.name : cleanName(e.name) }),
        h('small', { text: e.folder ? e.date || 'Folder' : `${e.name}${e.size ? '  •  ' + sizeStr(e.size) : ''}` })),
      acts, e.folder ? icon('chevR', 'ic') : null));
    }
    if (!shown) list.append(h('div', { class: 'status', text: f ? `No match for "${f}"` : 'This folder is empty.' }));
  };
  filter.addEventListener('input', render);
  try {
    if (!url) {
      const groups = await API.indexRoots();
      entries = groups.flatMap((g) => [{ group: true, name: g.name }, ...g.items]);
    } else {
      entries = await API.listDir(url);
    }
    if (token !== renderToken) return;
    render();
  } catch (e) {
    if (token !== renderToken) return;
    list.innerHTML = '';
    list.append(errorEl(e, () => setTab('ftp', url)));
  }
}

async function openLink() {
  const r = await dialog({ title: 'Open folder or video link', input: '', text: 'Paste a Circle FTP folder or video link.',
    buttons: [{ label: 'Cancel', value: 0 }, { label: 'Open', value: 1, primary: true }] });
  if (!r || !r.value || !r.input.trim()) return;
  let u = r.input.trim();
  if (!/^https?:/.test(u)) u = 'http://' + u;
  if (isVideoFile(u)) Player.open(null, [{ url: u, title: cleanName(decodeURIComponent(u.split('/').pop())), label: '', key: 'f:' + u }], 0);
  else setTab('ftp', u);
}

// ----------------------------------------------------------------------- Settings
const AUDIO_OPTS = [['last', 'Remember my last choice'], ['default', "File's default track"], ['Bengali', 'Bangla (Bengali)'],
  ['Hindi', 'Hindi'], ['English', 'English'], ['Tamil', 'Tamil'], ['Telugu', 'Telugu'], ['Japanese', 'Japanese'], ['Korean', 'Korean']];

async function Settings() {
  const page = h('div', { class: 'page' }, h('h1', { text: 'Settings' }));
  const list = h('div', { class: 'list' });
  page.append(list);
  const sec = (t) => list.append(h('div', { class: 'set-sec', text: t.toUpperCase() }));
  const item = (ic, title, sub, right, click) => list.append(h('div', { class: 'li', onclick: click },
    h('span', { class: 'ico' }, icon(ic)), h('div', { class: 'tx' }, h('b', { text: title }), h('small', { text: sub })), right));
  const toggle = (ic, title, sub, key, def) => {
    const sw = h('span', { class: 'switch' + (S.get(key, def) ? ' on' : '') });
    item(ic, title, sub, sw, () => { const v = !S.get(key, def); S.set(key, v); sw.classList.toggle('on', v); });
  };
  sec('Playback');
  const sel = h('select', { style: 'background:#262632;color:#fff;border:1px solid #444;border-radius:6px;padding:7px 10px' },
    AUDIO_OPTS.map(([v, l]) => h('option', { value: v, text: l })));
  sel.value = S.get('audioLang', 'last');
  sel.onchange = () => S.set('audioLang', sel.value);
  sel.onclick = (e) => e.stopPropagation();
  item('audio', 'Preferred audio language', 'Picked automatically for dual-audio files', sel, () => sel.focus());
  toggle('next', 'Auto-play next episode', 'Start the next episode when one ends', 'autonext', true);
  toggle('external', 'Always use external player', 'Open videos directly in VLC / PotPlayer / MPC-HC', 'external', false);
  const sizes = [['22px', 'Small'], ['30px', 'Medium'], ['38px', 'Large'], ['46px', 'Extra large']];
  const ss = h('select', { style: 'background:#262632;color:#fff;border:1px solid #444;border-radius:6px;padding:7px 10px' },
    sizes.map(([v, l]) => h('option', { value: v, text: l })));
  ss.value = S.get('subSize', '30px');
  ss.onchange = () => S.set('subSize', ss.value);
  ss.onclick = (e) => e.stopPropagation();
  item('subs', 'Subtitle size', 'Size of subtitles in the player', ss, () => ss.focus());

  sec('Server');
  item('server', 'Circle FTP API address', base(), null, async () => {
    const r = await dialog({ title: 'Circle FTP API address', text: 'Only change this if Circle moves its site.\nDefault: ' + DEFAULT_BASE,
      input: base(), buttons: [{ label: 'Reset', value: 2 }, { label: 'Cancel', value: 0 }, { label: 'Save', value: 1, primary: true }] });
    if (!r || !r.value) return;
    S.set('api', r.value === 2 ? DEFAULT_BASE : r.input.trim() || DEFAULT_BASE);
    API._cats = null;
    setTab('settings');
  });

  sec('Storage');
  item('history', 'Clear watch history', 'Removes Continue Watching and resume points', null, async () => {
    const r = await dialog({ title: 'Clear watch history?', buttons: [{ label: 'Cancel', value: 0 }, { label: 'Clear', value: 1, primary: true }] });
    if (r && r.value) { S.set('hist', {}); toast('Watch history cleared'); }
  });
  item('trash', 'Clear My List', 'Removes every saved title', null, async () => {
    const r = await dialog({ title: 'Clear My List?', buttons: [{ label: 'Cancel', value: 0 }, { label: 'Clear', value: 1, primary: true }] });
    if (r && r.value) { S.set('list', []); toast('My List cleared'); }
  });

  sec('About');
  const ver = await window.native.version().catch(() => '1.0.0');
  list.append(h('div', { class: 'about' },
    h('div', { class: 'l', text: 'FUTUREGEN' }), h('div', { class: 'v', text: `F L I X   v${ver}` }),
    h('div', { class: 'by', text: 'Developed by' }), h('div', { class: 'n', text: 'Md Mishkatullah' }), h('div', { class: 'o', text: 'FutureGen Academy' }),
    h('div', { class: 'note', text: 'Keyboard: Space play/pause · ← → 10s · ↑ ↓ volume · F fullscreen · M mute · N next episode · Esc back' }),
    h('div', { class: 'note', text: 'This app does not host any content. It plays files from the Circle Network FTP servers your own connection can reach.' })));
  view.append(page);
}

// ======================================================================= detail
let detailPost = null;

async function openDetail(p, autoplay = false) {
  detailPost = p;
  const box = $('#detail');
  box.classList.remove('hidden');
  box.scrollTop = 0;
  renderDetail(p, true);
  let full = p;
  if (!('content' in p)) {
    try {
      full = await API.post(p.id);
      full = { ...p, ...Object.fromEntries(Object.entries(full).filter(([, v]) => v !== '' && v != null)) };
    } catch (e) {
      if (detailPost !== p) return;
      const slot = $('.d-eps', box);
      if (slot) { slot.innerHTML = ''; slot.append(errorEl(e, () => openDetail(p, autoplay))); }
      return;
    }
  }
  if (detailPost !== p) return;
  detailPost = full;
  renderDetail(full, false);
  if (autoplay) playPost(full);
}

function closeDetail() {
  $('#detail').classList.add('hidden');
  $('#detail').innerHTML = '';
  detailPost = null;
  if (currentTab === 'home' || currentTab === 'mylist') refreshContinue();
}
$('#detail').addEventListener('click', (e) => { if (e.target.id === 'detail') closeDetail(); });

function refreshContinue() {
  // cheap: re-render tab so progress bars stay accurate
  const y = view.scrollTop;
  if (currentTab === 'mylist') { setTab('mylist'); view.scrollTop = y; return; }
  const rows = $$('.row h2', view).filter((x) => x.firstChild && x.firstChild.textContent === 'Continue Watching');
  const cw = Hist.continueList();
  const fresh = cw.length ? row('Continue Watching', cw.map(resumeCard)) : null;
  if (rows.length) {
    const old = rows[0].parentElement;
    if (fresh) old.replaceWith(fresh); else old.remove();
  } else if (fresh) {
    const hero0 = $('.hero', view);
    if (hero0) hero0.after(fresh);
  }
}

function resumeIndex(p, pl) {
  const last = Hist.lastFor(p.id);
  if (!last) return 0;
  const i = pl.findIndex((it) => it.key === last.key);
  if (i < 0) return 0;
  return Hist.finished(last) ? Math.min(i + 1, pl.length - 1) : i;
}

function playPost(p, idx) {
  const pl = playlist(p);
  if (!pl.length) return toast('No playable file found for this title');
  Player.open(p, pl, idx == null ? resumeIndex(p, pl) : idx);
}

function renderDetail(p, loading) {
  const box = $('#detail');
  box.innerHTML = '';
  const pl = loading ? [] : playlist(p);
  const idx = pl.length ? resumeIndex(p, pl) : 0;
  const cur = pl[idx];
  const ent = cur ? Hist.entry(cur.key) : null;
  const resume = ent && !Hist.finished(ent) && ent.pos > 15000;
  let playLabel = loading ? 'Loading...' : !pl.length ? 'Not available' : resume ? 'Resume' : 'Play';
  if (isSeries(p) && cur) playLabel += `  S${cur.season + 1}:E${cur.episode + 1}`;

  const listBtn = h('button', { class: 'round', title: 'My List' }, icon(MyList.has(p.id) ? 'check' : 'plus'));
  listBtn.onclick = () => { const on = MyList.toggle(p); setIcon(listBtn.firstChild, on ? 'check' : 'plus'); toast(on ? 'Added to My List' : 'Removed from My List'); };

  const hero0 = h('div', { class: 'd-hero', style: `background-image:url("${backdrop(p)}")` },
    h('button', { class: 'icon-btn d-close', onclick: closeDetail }, icon('close')),
    h('div', { class: 'd-head' }, h('div', { class: 'title', text: p.name }),
      h('div', { class: 'btns' },
        h('button', { class: 'btn primary', onclick: () => !loading && playPost(p) }, icon('play'), playLabel),
        listBtn,
        h('button', { class: 'round', title: 'Open in VLC / PotPlayer', onclick: () => cur && openPlayer(cur.url) }, icon('external')),
        !isSeries(p) ? h('button', { class: 'round', title: 'Download', onclick: () => cur && download(cur.url) }, icon('download')) : null,
        h('button', { class: 'round', title: 'Copy link', onclick: () => { if (cur) { navigator.clipboard.writeText(fixUrl(cur.url)); toast('Link copied'); } } }, icon('link')))));

  const b = badge(p);
  const body = h('div', { class: 'd-body' },
    h('div', {},
      h('div', { class: 'd-meta' }, p.year ? h('span', { text: p.year }) : null, b ? h('span', { class: 'chip', text: b }) : null,
        p.quality ? h('span', { class: 'chip gray', text: p.quality }) : null, p.watchTime ? h('span', { text: p.watchTime }) : null,
        h('span', { text: isSeries(p) ? `${seasons(p).length || ''} ${seasons(p).length === 1 ? 'Season' : 'Seasons'}` : 'Movie' })),
      resume ? h('div', { class: 'progress' }, h('div', { class: 'bar' }, h('i', { style: `width:${(ent.pos / ent.dur) * 100}%` })),
        `${time(ent.dur - ent.pos)} left`) : null,
      h('div', { class: 'd-desc', text: p.metaData || (loading ? '' : 'No description available.') })),
    h('div', { class: 'd-side' },
      p.tags ? h('div', {}, h('b', { text: 'Tags: ' }), p.tags) : null,
      h('div', {}, h('b', { text: 'Type: ' }), isSeries(p) ? 'TV Series' : 'Movie'),
      p.quality ? h('div', {}, h('b', { text: 'Quality: ' }), p.quality) : null));

  const eps = h('div', { class: 'd-eps' });
  if (loading) eps.append(loadingEl());
  else if (isSeries(p)) eps.append(episodes(p, pl));
  box.append(h('div', { class: 'd-box' }, hero0, body, eps));
}

function episodes(p, pl) {
  const ss = seasons(p);
  if (!ss.length) return h('div');
  const last = Hist.lastFor(p.id);
  let si = last ? Math.min(last.season || 0, ss.length - 1) : 0;
  const list = h('div');
  const select = h('select', { onchange: (e) => { si = +e.target.value; draw(); } },
    ss.map((s, k) => h('option', { value: k, text: `${s[0].seasonName} (${s.length} episodes)` })));
  select.value = si;
  const draw = () => {
    list.innerHTML = '';
    let flat = 0;
    for (let k = 0; k < si; k++) flat += ss[k].length;
    ss[si].forEach((ep, k) => {
      const key = Hist.key(p.id, ep.season, ep.index);
      const e = Hist.entry(key);
      const th = h('div', { class: 'th', style: `background-image:url("${backdrop(p)}")` }, h('span', { class: 'pl' }, icon('play')),
        e && !Hist.finished(e) ? h('div', { class: 'bar' }, h('i', { style: `width:${(e.pos / e.dur) * 100}%` })) : null);
      const sub = e ? (Hist.finished(e) ? 'Watched' : `${time(e.dur - e.pos)} left`) : `S${ep.season + 1} · E${ep.index + 1}`;
      const fi = flat + k;
      list.append(h('div', { class: 'ep' + (last && last.key === key ? ' cur' : ''), onclick: () => playPost(p, fi) },
        h('div', { class: 'n', text: ep.index + 1 }), th,
        h('div', { class: 'tx' }, h('b', { text: ep.title }), h('small', { class: e && Hist.finished(e) ? 'done' : '', text: sub })),
        h('button', { class: 'dl', title: 'Open in VLC / PotPlayer', onclick: (ev) => { ev.stopPropagation(); openPlayer(ep.url); } }, icon('external')),
        h('button', { class: 'dl', title: 'Download', onclick: (ev) => { ev.stopPropagation(); download(ep.url); } }, icon('download'))));
    });
  };
  draw();
  return h('div', { class: 'eps' }, h('div', { class: 'eps-head' }, h('h3', { text: 'Episodes' }), select), list);
}

// ======================================================================= external / download
async function openPlayer(url) {
  const r = await window.native.openPlayer(fixUrl(url));
  if (r) { toast('Opening in ' + r.replace(/\.exe$/i, '')); return true; }
  const d = await dialog({ title: 'No external player found', text: 'Install VLC media player (free) to play every format and audio track.\n\nYou can also copy the link and paste it in any player.',
    buttons: [{ label: 'Copy link', value: 2 }, { label: 'Close', value: 0 }, { label: 'Download VLC', value: 1, primary: true }] });
  if (d && d.value === 1) window.native.openExternal('https://www.videolan.org/vlc/');
  if (d && d.value === 2) { navigator.clipboard.writeText(fixUrl(url)); toast('Link copied'); }
  return false;
}
function download(url) { window.native.download(fixUrl(url)); toast('Download started — choose where to save'); }

// ======================================================================= player
const LANGS = { ben: 'Bengali', bn: 'Bengali', bng: 'Bengali', hin: 'Hindi', hi: 'Hindi', eng: 'English', en: 'English', tam: 'Tamil', ta: 'Tamil',
  tel: 'Telugu', te: 'Telugu', mal: 'Malayalam', ml: 'Malayalam', kan: 'Kannada', kn: 'Kannada', urd: 'Urdu', ur: 'Urdu', jpn: 'Japanese',
  ja: 'Japanese', kor: 'Korean', ko: 'Korean', chi: 'Chinese', zho: 'Chinese', zh: 'Chinese', spa: 'Spanish', es: 'Spanish', fre: 'French',
  fra: 'French', fr: 'French', ger: 'German', deu: 'German', de: 'German', ara: 'Arabic', ar: 'Arabic', rus: 'Russian', ru: 'Russian',
  ita: 'Italian', it: 'Italian', por: 'Portuguese', pt: 'Portuguese', tur: 'Turkish', tr: 'Turkish', ind: 'Indonesian', id: 'Indonesian',
  tha: 'Thai', th: 'Thai', pan: 'Punjabi', pa: 'Punjabi', mar: 'Marathi', mr: 'Marathi' };
function langName(code, label) {
  const c = (code || '').toLowerCase().trim();
  if (LANGS[c]) return LANGS[c];
  if (c && c !== 'und') {
    try { const n = new Intl.DisplayNames(['en'], { type: 'language' }).of(c); if (n && n.toLowerCase() !== c) return n; } catch {}
  }
  return label || 'Unknown';
}

function parseSrt(text) {
  const re = /((?:\d+:)?\d{1,2}:\d{2}[,.]\d{1,3})\s*-->\s*((?:\d+:)?\d{1,2}:\d{2}[,.]\d{1,3})/;
  const ms = (t) => { const p = t.replace(',', '.').split(':').map(Number); return (p.length === 3 ? p[0] * 3600 + p[1] * 60 + p[2] : p[0] * 60 + p[1]) * 1000; };
  const lines = text.replace(/﻿/g, '').replace(/\r/g, '').split('\n');
  const out = [];
  for (let i = 0; i < lines.length; i++) {
    const m = lines[i].match(re);
    if (!m) continue;
    const buf = [];
    let j = i + 1;
    while (j < lines.length && lines[j].trim() && !re.test(lines[j])) buf.push(lines[j++]);
    const t = buf.join('\n').replace(/<[^>]*>/g, '').replace(/\{[^}]*\}/g, '').trim();
    if (t) out.push({ s: ms(m[1]), e: ms(m[2]), t });
    i = j - 1;
  }
  return out.sort((a, b) => a.s - b.s);
}

const Player = {
  el: $('#player'), v: $('#video'), post: null, list: [], i: 0, cur: null, cues: null, subFiles: [], idleT: 0, saveT: 0, speed: 1, fit: 0,

  open(post, list, i) {
    if (S.get('external', false)) { openPlayer(list[i].url); return; }
    this.post = post ? brief(post) : null;
    this.list = list;
    this.el.classList.remove('hidden');
    document.body.style.cursor = '';
    clearInterval(heroTimer);
    this.load(i);
    window.native.setFullscreen(true);
  },

  load(i) {
    this.i = Math.max(0, Math.min(i, this.list.length - 1));
    const it = (this.cur = this.list[this.i]);
    $('#pTitle').textContent = it.title;
    $('#pLabel').textContent = it.label || '';
    $('#pNext').classList.toggle('hidden', this.i + 1 >= this.list.length);
    this.cues = null;
    this.subFiles = [];
    this.showSub('');
    this.closeMenu();
    $('#pSpinner').classList.remove('hidden');
    this.resumeAt = Hist.position(it.key);
    this.v.src = fixUrl(it.url);
    this.v.playbackRate = this.speed;
    this.v.volume = S.get('vol', 1);
    $('#pVol').value = this.v.volume;
    this.v.play().catch(() => {});
    this.findSubs(it.url);
    this.wake();
  },

  close() {
    this.save();
    this.v.pause();
    this.v.removeAttribute('src');
    this.v.load();
    this.el.classList.add('hidden');
    this.closeMenu();
    window.native.setFullscreen(false);
    if (detailPost) renderDetail(detailPost, false);
    refreshContinue();
  },

  meta() {
    const it = this.cur;
    const m = { title: it.title, label: it.label || '', url: it.url, season: it.season || 0, episode: it.episode || 0 };
    if (this.post) Object.assign(m, { postId: this.post.id, image: this.post.image || this.post.imageSm, post: this.post });
    else m.postId = it.key;
    return m;
  },
  save() {
    if (!this.cur || !this.v.duration || !isFinite(this.v.duration)) return;
    Hist.save(this.cur.key, this.meta(), this.v.currentTime * 1000, this.v.duration * 1000);
  },

  toggle() { if (this.v.paused) this.v.play().catch(() => {}); else this.v.pause(); this.wake(); },
  skip(s) { this.v.currentTime = Math.max(0, Math.min(this.v.duration || 0, this.v.currentTime + s)); this.flash(s < 0 ? 'rew' : 'fwd', `${s < 0 ? '-' : '+'} ${Math.abs(s)}s`); },
  next() { if (this.i + 1 < this.list.length) { this.save(); this.load(this.i + 1); } },

  flash(ic, text) {
    const f = $('#pFlash');
    f.innerHTML = '';
    f.append(icon(ic), text);
    f.classList.add('on');
    clearTimeout(this.flashT);
    this.flashT = setTimeout(() => f.classList.remove('on'), 800);
  },

  wake() {
    this.el.classList.remove('idle');
    clearTimeout(this.idleT);
    this.idleT = setTimeout(() => { if (!this.v.paused && $('#pMenu').classList.contains('hidden')) this.el.classList.add('idle'); }, 3200);
  },

  showSub(t) {
    const s = $('#subtitle');
    s.innerHTML = '';
    s.style.setProperty('--subsize', S.get('subSize', '30px'));
    if (t) s.append(h('span', { text: t }));
  },

  // ---------- tracks
  audioTracks() { return this.v.audioTracks ? Array.from(this.v.audioTracks) : []; },
  applyPreferredAudio() {
    let pref = S.get('audioLang', 'last');
    if (pref === 'default') return;
    if (pref === 'last') pref = S.get('lastAudio', '');
    const tracks = this.audioTracks();
    if (!pref || tracks.length < 2) return;
    const k = tracks.findIndex((t) => langName(t.language, t.label).toLowerCase() === pref.toLowerCase());
    if (k >= 0) this.selectAudio(k, false);
  },
  selectAudio(k, remember = true) {
    const tracks = this.audioTracks();
    const t0 = this.v.currentTime;
    tracks.forEach((t, j) => { t.enabled = j === k; });
    this.v.currentTime = t0;
    if (remember) {
      const n = langName(tracks[k].language, tracks[k].label);
      S.set('lastAudio', n);
      this.flash('audio', n);
    }
  },

  async findSubs(url) {
    const dir = url.slice(0, url.lastIndexOf('/') + 1);
    try {
      const es = await API.listDir(dir);
      if (this.cur && this.cur.url === url) this.subFiles = es.filter((e) => !e.folder && isSubFile(e.name));
    } catch {}
  },

  menu(title, items, onPick, note) {
    const m = $('#pMenu');
    m.innerHTML = '';
    m.append(h('div', { class: 'menu-h', text: title }));
    items.forEach((it, k) => m.append(h('div', { class: 'menu-i' + (it.on ? ' on' : ''), onclick: (e) => { e.stopPropagation(); this.closeMenu(); onPick(k); } },
      icon('check', 'ck'), h('span', { text: it.label }))));
    if (note) m.append(h('div', { class: 'menu-note', text: note }));
    m.classList.remove('hidden');
    this.wake();
  },
  closeMenu() { $('#pMenu').classList.add('hidden'); },

  audioMenu() {
    const tracks = this.audioTracks();
    if (!tracks.length) {
      return this.menu('Audio', [{ label: 'Open in VLC / PotPlayer for audio tracks', on: false }], () => openPlayer(this.cur.url),
        'This file shows no switchable audio tracks in the built-in player. VLC can switch every track.');
    }
    this.menu(tracks.length > 1 ? `Audio (${tracks.length} languages)` : 'Audio',
      [...tracks.map((t, k) => ({ label: `Audio ${k + 1}  —  ${langName(t.language, t.label)}${t.label && t.label !== t.language ? '  (' + t.label + ')' : ''}`, on: t.enabled })),
        { label: 'Open in VLC / PotPlayer', on: false }],
      (k) => (k < tracks.length ? this.selectAudio(k) : openPlayer(this.cur.url)),
      'No sound on one track? It may use a format (AC3/DTS) the built-in player can\'t decode — use VLC for that track.');
  },

  subsMenu() {
    const items = [{ label: 'Off', on: !this.cues }];
    this.subFiles.forEach((f) => items.push({ label: 'File: ' + f.name, on: this.cues && this.cues.name === f.name }));
    this.menu('Subtitles', items, async (k) => {
      if (k === 0) { this.cues = null; this.showSub(''); return; }
      const f = this.subFiles[k - 1];
      try {
        const cues = parseSrt(await getText(f.url));
        if (!cues.length) return toast('Subtitle file is empty or unsupported');
        cues.name = f.name;
        this.cues = cues;
        this.flash('subs', 'Subtitles on');
      } catch { toast('Could not load subtitle'); }
    }, this.subFiles.length ? null : 'No .srt/.vtt file was found next to this video. Built-in (embedded) subtitles show in VLC.');
  },

  speedMenu() {
    const sp = [0.5, 0.75, 1, 1.25, 1.5, 1.75, 2];
    this.menu('Playback speed', sp.map((s) => ({ label: s === 1 ? 'Normal (1x)' : s + 'x', on: s === this.speed })), (k) => {
      this.speed = sp[k];
      this.v.playbackRate = this.speed;
      $('#pSpeed b').textContent = this.speed + 'x';
    });
  },

  error() {
    $('#pSpinner').classList.add('hidden');
    const code = this.v.error ? this.v.error.code : 0;
    dialog({ title: "Can't play this video here",
      text: `The built-in player can't open this file (format or codec not supported, or the Circle server is not reachable).\n\nOpen it in VLC — it plays every format and audio track.\n\nError code: ${code}`,
      buttons: [{ label: 'Close', value: 0 }, { label: 'Retry', value: 2 }, { label: 'Open in VLC', value: 1, primary: true }] })
      .then((r) => {
        if (r && r.value === 1) { openPlayer(this.cur.url); this.close(); }
        else if (r && r.value === 2) this.load(this.i);
      });
  },
};

(function wirePlayer() {
  const P0 = Player, v = P0.v;
  v.addEventListener('loadedmetadata', () => {
    if (P0.resumeAt > 5000 && P0.resumeAt < v.duration * 1000 - 8000) { v.currentTime = P0.resumeAt / 1000; toast('Resumed from ' + time(P0.resumeAt)); }
    P0.applyPreferredAudio();
    $('#pDur').textContent = time(v.duration * 1000);
  });
  v.addEventListener('waiting', () => $('#pSpinner').classList.remove('hidden'));
  v.addEventListener('playing', () => { $('#pSpinner').classList.add('hidden'); P0.wake(); });
  v.addEventListener('canplay', () => $('#pSpinner').classList.add('hidden'));
  v.addEventListener('play', () => setIcon($('#pPlay'), 'pause'));
  v.addEventListener('pause', () => { setIcon($('#pPlay'), 'play'); P0.save(); P0.wake(); });
  v.addEventListener('error', () => { if (!P0.el.classList.contains('hidden') && v.getAttribute('src')) P0.error(); });
  v.addEventListener('ended', () => {
    if (P0.cur && v.duration) Hist.save(P0.cur.key, P0.meta(), v.duration * 1000, v.duration * 1000);
    if (P0.i + 1 < P0.list.length && S.get('autonext', true)) { P0.flash('next', 'Playing next episode'); setTimeout(() => P0.next(), 1200); }
  });
  v.addEventListener('timeupdate', () => {
    const d = v.duration || 0, t = v.currentTime;
    if (!seeking) $('#seekFill').style.width = d ? (t / d) * 100 + '%' : 0;
    $('#seekThumb').style.left = d ? (t / d) * 100 + '%' : 0;
    $('#pPos').textContent = time(t * 1000);
    if (v.buffered.length) $('#seekBuf').style.width = d ? (v.buffered.end(v.buffered.length - 1) / d) * 100 + '%' : 0;
    if (P0.cues) {
      const ms = t * 1000;
      const c = P0.cues.find((x) => ms >= x.s && ms <= x.e);
      P0.showSub(c ? c.t : '');
    }
    if (Date.now() - P0.saveT > 5000) { P0.saveT = Date.now(); P0.save(); }
  });
  v.addEventListener('click', () => { if (!$('#pMenu').classList.contains('hidden')) return P0.closeMenu(); P0.toggle(); });
  v.addEventListener('dblclick', () => window.native.isFullscreen().then((f) => window.native.setFullscreen(!f)));

  P0.el.addEventListener('mousemove', () => P0.wake());
  $('#pControls').addEventListener('click', (e) => { if (e.target.id === 'pControls' || e.target.classList.contains('p-center')) { P0.closeMenu(); P0.toggle(); } });
  $('#pControls').addEventListener('dblclick', (e) => { if (e.target.id === 'pControls') window.native.isFullscreen().then((f) => window.native.setFullscreen(!f)); });
  $('#pBack').onclick = () => P0.close();
  $('#pPlay').onclick = () => P0.toggle();
  $('#pRew').onclick = () => P0.skip(-10);
  $('#pFwd').onclick = () => P0.skip(10);
  $('#pNext').onclick = () => P0.next();
  $('#pAudio').onclick = (e) => { e.stopPropagation(); P0.audioMenu(); };
  $('#pSubs').onclick = (e) => { e.stopPropagation(); P0.subsMenu(); };
  $('#pSpeed').onclick = (e) => { e.stopPropagation(); P0.speedMenu(); };
  $('#pVlc').onclick = () => { v.pause(); openPlayer(P0.cur.url); };
  $('#pPip').onclick = () => {
    if (document.pictureInPictureElement) document.exitPictureInPicture();
    else v.requestPictureInPicture().catch(() => toast('Picture-in-picture not available'));
  };
  $('#pFull').onclick = () => window.native.isFullscreen().then((f) => window.native.setFullscreen(!f));
  window.native.onFullscreen((on) => setIcon($('#pFull'), on ? 'exitfull' : 'fullscreen'));
  const setVol = (x) => { v.volume = Math.max(0, Math.min(1, x)); v.muted = false; S.set('vol', v.volume); $('#pVol').value = v.volume; setIcon($('#pMute'), v.volume ? 'volume' : 'mute'); };
  $('#pVol').oninput = (e) => setVol(+e.target.value);
  $('#pMute').onclick = () => { v.muted = !v.muted; setIcon($('#pMute'), v.muted ? 'mute' : 'volume'); };
  P0.el.addEventListener('wheel', (e) => { if ($('#pMenu').classList.contains('hidden')) { setVol(v.volume + (e.deltaY < 0 ? 0.05 : -0.05)); P0.flash('volume', `Volume ${Math.round(v.volume * 100)}%`); } }, { passive: true });

  // seek bar
  let seeking = false;
  const bar = $('#seek');
  const frac = (e) => { const r = bar.getBoundingClientRect(); return Math.max(0, Math.min(1, (e.clientX - r.left) / r.width)); };
  bar.addEventListener('mousemove', (e) => {
    const f = frac(e), tip = $('#seekTip');
    tip.textContent = time(f * (v.duration || 0) * 1000);
    tip.style.left = f * 100 + '%';
    if (seeking) $('#seekFill').style.width = f * 100 + '%';
  });
  bar.addEventListener('mousedown', (e) => { seeking = true; $('#seekFill').style.width = frac(e) * 100 + '%'; });
  window.addEventListener('mouseup', (e) => { if (seeking) { seeking = false; if (v.duration) v.currentTime = frac(e) * v.duration; } });

  // keyboard
  document.addEventListener('keydown', (e) => {
    if (P0.el.classList.contains('hidden')) {
      if (e.key === 'Escape' && !$('#detail').classList.contains('hidden')) closeDetail();
      return;
    }
    if (e.target.tagName === 'INPUT' && e.target.type !== 'range') return;
    const k = e.key.toLowerCase();
    if (k === ' ' || k === 'k') { e.preventDefault(); P0.toggle(); }
    else if (k === 'arrowright') P0.skip(e.shiftKey ? 30 : 10);
    else if (k === 'arrowleft') P0.skip(e.shiftKey ? -30 : -10);
    else if (k === 'arrowup') { e.preventDefault(); setVol(v.volume + 0.05); P0.flash('volume', `Volume ${Math.round(v.volume * 100)}%`); }
    else if (k === 'arrowdown') { e.preventDefault(); setVol(v.volume - 0.05); P0.flash('volume', `Volume ${Math.round(v.volume * 100)}%`); }
    else if (k === 'f') window.native.isFullscreen().then((f) => window.native.setFullscreen(!f));
    else if (k === 'm') $('#pMute').click();
    else if (k === 'n') P0.next();
    else if (k === 'a') P0.audioMenu();
    else if (k === 's') P0.subsMenu();
    else if (k === 'escape') {
      if (!$('#pMenu').classList.contains('hidden')) P0.closeMenu();
      else window.native.isFullscreen().then((f) => (f ? window.native.setFullscreen(false) : P0.close()));
    }
    P0.wake();
  });
  window.addEventListener('beforeunload', () => P0.save());
})();

// ======================================================================= start
setTimeout(() => {
  $('#splash').classList.add('out');
  setTimeout(() => $('#splash').remove(), 700);
}, 2600);
setTab('home');
