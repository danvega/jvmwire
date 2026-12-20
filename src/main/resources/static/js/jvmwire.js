(() => {
  // Resolve the edition before the first paint, even if storage is blocked.
  const root = document.documentElement;
  let theme;
  try { theme = localStorage.getItem('jvmwire-theme'); } catch {}
  root.dataset.theme = ['light', 'dark'].includes(theme)
    ? theme : matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';

  const editions = ['newspaper', 'minimal', 'machines'];
  // The Pressworks showcase previews one edition for this page only.
  const pageUrl = new URL(location.href);
  let preview = pageUrl.searchParams.get('edition') === 'newspaper';
  let edition;
  try { edition = localStorage.getItem('jvmwire-edition'); } catch {}
  if (preview) root.dataset.edition = 'newspaper';
  else if (editions.includes(edition)) root.dataset.edition = edition;

  const byId = id => document.getElementById(id);
  // Sends an event only when the analytics tag is on the page.
  const track = (name, params) => { if (typeof window.gtag === 'function') window.gtag('event', name, params); };
  document.addEventListener('DOMContentLoaded', () => {
    const toggle = byId('theme-toggle');
    const labelTheme = () => toggle.setAttribute('aria-pressed', root.dataset.theme === 'dark');
    labelTheme();
    toggle.addEventListener('click', () => {
      root.dataset.theme = root.dataset.theme === 'dark' ? 'light' : 'dark';
      labelTheme();
      try { localStorage.setItem('jvmwire-theme', root.dataset.theme); } catch {}
      track('color_mode_change', {color_mode: root.dataset.theme});
    });

    const picker = byId('edition-picker');
    const chooser = picker.querySelector('summary');
    const choices = picker.querySelectorAll('[data-choice]');
    function showEdition(value) {
      root.dataset.edition = value;
      choices.forEach(choice => {
        const active = choice.dataset.choice === value;
        choice.setAttribute('aria-pressed', active);
        if (active) chooser.setAttribute('aria-label', 'Choose a theme. Current theme is ' + choice.querySelector('strong').textContent);
      });
      document.querySelectorAll('.theme-credit').forEach(link => {
        link.href = 'https://pressworks.dev/templates' + (value === 'machines' ? '/small-machines' : value === 'newspaper' ? '/broadsheet' : '');
      });
    }
    showEdition(root.dataset.edition);
    function closePicker() {
      picker.open = false;
      chooser.focus({preventScroll: true});
    }
    choices.forEach(choice => choice.addEventListener('click', () => {
      if (preview) {
        preview = false;
        pageUrl.searchParams.delete('edition');
        history.replaceState(history.state, '', pageUrl);
      }
      showEdition(choice.dataset.choice);
      try { localStorage.setItem('jvmwire-edition', root.dataset.edition); } catch {}
      track('theme_select', {theme_name: root.dataset.edition});
      closePicker();
    }));
    document.addEventListener('click', event => {
      if (picker.open && !picker.contains(event.target)) picker.open = false;
    });
    picker.addEventListener('focusout', event => {
      if (event.relatedTarget && !picker.contains(event.relatedTarget)) picker.open = false;
    });
    window.addEventListener('pageshow', () => {
      try {
        if (preview) return;
        const saved = localStorage.getItem('jvmwire-edition');
        if (editions.includes(saved)) showEdition(saved);
      } catch {}
    });

    const search = byId('wire-search-input');
    const menu = byId('menu-toggle');
    const setMenu = open => menu.setAttribute('aria-expanded', open);
    menu.addEventListener('click', () => setMenu(menu.getAttribute('aria-expanded') !== 'true'));
    document.addEventListener('keydown', event => {
      if (event.key === '/' && !event.metaKey && !event.altKey && !event.ctrlKey &&
          !event.target.matches('input,textarea,select') && !event.target.isContentEditable) {
        event.preventDefault();
        setMenu(false);
        search.focus();
      } else if (event.key === 'Escape') {
        if (picker.open) closePicker();
        else if (event.target === search) search.blur();
        else if (menu.getAttribute('aria-expanded') === 'true') {
          setMenu(false);
          menu.focus();
        }
      }
    });

    document.querySelectorAll('[data-copy-target]').forEach(button => {
      const target = byId(button.dataset.copyTarget);
      let reset;
      button.addEventListener('click', async () => {
        track('copy_snippet', {snippet_id: button.dataset.copyTarget});
        try {
          await navigator.clipboard.writeText(target.textContent.trim());
          button.textContent = 'Copied';
        } catch {
          const range = document.createRange();
          range.selectNodeContents(target);
          window.getSelection().removeAllRanges();
          window.getSelection().addRange(range);
          button.textContent = 'Selected';
        }
        clearTimeout(reset);
        reset = setTimeout(() => button.textContent = 'Copy', 1800);
      });
    });

    const filter = byId('filter-sources');
    if (filter) {
      const state = byId('filter-state');
      const rows = document.querySelectorAll('.source-list tbody tr');
      const applyFilters = () => {
        let visible = 0;
        const term = filter.value.trim().toLowerCase();
        rows.forEach(row => {
          row.hidden = (state.value && state.value !== row.dataset.enabled) ||
            !row.textContent.toLowerCase().includes(term);
          if (!row.hidden) visible++;
        });
        byId('empty-filter').hidden = visible !== 0;
      };
      filter.addEventListener('input', applyFilters);
      state.addEventListener('change', applyFilters);
      window.addEventListener('pageshow', applyFilters);
    }

    const refresh = document.querySelector('[action="/sources/refresh"]');
    refresh?.addEventListener('submit', () => {
      const button = refresh.querySelector('button');
      button.disabled = true;
      button.textContent = 'Refreshing…';
    });
    if (refresh) window.addEventListener('pageshow', () => {
      const button = refresh.querySelector('button');
      button.disabled = false;
      button.textContent = 'Refresh all feeds';
    });

    updateTimes();
    setInterval(updateTimes, 30000);
    connect();
  });

  const date = new Intl.DateTimeFormat('en-US', { dateStyle: 'medium', timeZone: 'UTC' });
  function updateTimes() {
    const now = Date.now();
    document.querySelectorAll('time[data-published-iso]').forEach(el => {
      const ms = Date.parse(el.dataset.publishedIso);
      if (Number.isNaN(ms)) return;
      const seconds = (now - ms) / 1000;
      el.textContent = seconds < 60 ? 'just now'
        : seconds < 3600 ? Math.floor(seconds / 60) + 'm ago'
        : seconds < 86400 ? Math.floor(seconds / 3600) + 'h ago'
        : seconds < 604800 ? Math.floor(seconds / 86400) + 'd ago'
        : date.format(ms);
    });
  }

  function wireItem(article) {
    const item = document.createElement('article');
    item.className = 'wire-item fresh';
    item.dataset.id = article.id;
    const meta = document.createElement('div');
    meta.className = 'byline';
    const time = document.createElement('time');
    time.dateTime = time.dataset.publishedIso = article.publishedIso;
    time.title = article.editorialDate;
    time.textContent = article.relativeTime || 'just now';
    const source = document.createElement('span');
    source.textContent = article.sourceName;
    meta.append(time, source);
    if (article.relatedCount > 0) {
      const related = document.createElement('a');
      related.href = '/story/' + article.id;
      related.textContent = '+' + article.relatedCount + ' related';
      meta.append(related);
    }
    const title = document.createElement('h3');
    const link = document.createElement('a');
    link.href = article.url;
    link.target = '_blank';
    link.rel = 'noopener noreferrer';
    link.textContent = article.title;
    title.append(link);
    item.append(meta, title);
    return item;
  }

  function connect() {
    const list = byId('live-wire-list');
    const banner = byId('new-stories-banner');
    const pager = document.querySelector('.pager');
    const pageSize = 5;
    let page = 0;
    const pending = new Map();
    const showPage = index => {
      page = index;
      const count = Math.ceil(list.children.length / pageSize);
      [...list.children].forEach((item, i) => item.hidden = Math.floor(i / pageSize) !== page);
      pager.hidden = count <= 1;
      pager.querySelector('span').textContent = (page + 1) + ' / ' + count;
      byId('newer').disabled = page === 0;
      byId('older').disabled = page >= count - 1;
    };
    const reveal = () => byId('wire').scrollIntoView({ block: 'start' });
    if (list) {
      showPage(0);
      byId('newer').onclick = () => { showPage(page - 1); reveal(); };
      byId('older').onclick = () => { showPage(page + 1); reveal(); };
    }

    function flush() {
      if (!list) return location.reload();
      const incoming = [...pending.values()].sort((a, b) => Date.parse(b.publishedIso) - Date.parse(a.publishedIso));
      list.prepend(...incoming.map(wireItem));
      while (list.children.length > 20) list.lastElementChild.remove();
      pending.clear();
      banner.hidden = true;
      showPage(0);
      updateTimes();
    }
    banner.onclick = () => {
      flush();
      if (list) reveal();
    };

    const status = label => {
      byId('live-status-pill').classList.toggle('live', label === 'Live');
      byId('live-status-text').textContent = label;
    };
    if (!window.EventSource) return status('Offline');
    const events = new EventSource('/events/stream');
    events.addEventListener('connected', () => status('Live'));
    events.addEventListener('heartbeat', () => status('Live'));
    events.onerror = () => status('Reconnecting');
    events.addEventListener('article', event => {
      if (!list && !byId('waiting-for-feed')) return;
      let article;
      try { article = JSON.parse(event.data); } catch { return; }
      if (!article?.id || !/^https?:\/\//i.test(article.url) || !article.title) return;
      if (list && [...list.children].some(item => item.dataset.id === String(article.id))) return;
      pending.set(article.id, article);
      if (pending.size > 100) pending.delete(pending.keys().next().value);
      if (list && !page && scrollY < 100 && banner.hidden && !list.matches(':hover, :focus-within')) {
        flush();
      } else {
        banner.textContent = '↑ ' + (pending.size === 100 ? '100+' : pending.size) + (pending.size === 1 ? ' new story' : ' new stories');
        banner.hidden = false;
      }
    });
  }
})();
