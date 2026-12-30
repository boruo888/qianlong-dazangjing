/* 乾隆大藏经 · 阅读交互 */
(function () {
  'use strict';

  var $ = function (s, r) { return (r || document).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };

  /* ---------- Toast ---------- */
  var toastTimer = null;
  function toast(msg) {
    var t = $('#toast');
    if (!t) return;
    t.textContent = msg;
    t.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(function () { t.classList.remove('show'); }, 2400);
  }
  window.qldToast = toast;

  /* ---------- 主题（日间 / 夜间） ---------- */
  var themeBtn = $('#themeBtn');
  function syncThemeBtn() {
    if (!themeBtn) return;
    themeBtn.textContent = document.documentElement.dataset.theme === 'night' ? '☀' : '☾';
  }
  syncThemeBtn();
  if (themeBtn) {
    themeBtn.addEventListener('click', function () {
      var cur = document.documentElement.dataset.theme === 'night' ? 'light' : 'night';
      document.documentElement.dataset.theme = cur;
      try { localStorage.setItem('qld_theme', cur); } catch (e) {}
      syncThemeBtn();
    });
  }

  /* ---------- 上次阅读（localStorage） ---------- */
  var last = null;
  try { last = JSON.parse(localStorage.getItem('qld_last') || 'null'); } catch (e) { last = null; }

  var contCard = $('#continueCard');
  if (contCard && last && last.page_id) {
    $('#continueTitle').textContent = '《' + last.book_title + '》' + (last.vol ? ' · ' + last.vol : '') + ' · 第 ' + last.pseq + ' 页';
    $('#continueLink').href = '/read.php?page=' + last.page_id;
    contCard.hidden = false;
  }

  var contBtn = $('#bookContinue');
  if (contBtn && last && last.page_id && document.body.dataset.bookId &&
      String(last.book_id) === String(document.body.dataset.bookId)) {
    contBtn.href = '/read.php?page=' + last.page_id;
    contBtn.hidden = false;
  }

  /* ---------- 阅读页 ---------- */
  var body = document.body;
  if (body.classList.contains('reader-body')) {
    var pageId = parseInt(body.dataset.pageId, 10) || 0;
    var bookId = parseInt(body.dataset.bookId, 10) || 0;

    // 记住本次阅读位置
    try {
      localStorage.setItem('qld_last', JSON.stringify({
        page_id: pageId,
        book_id: bookId,
        book_title: body.dataset.bookTitle || '',
        vol: body.dataset.volLabel || '',
        pseq: parseInt(body.dataset.pseq, 10) || 1,
        ts: Date.now()
      }));
    } catch (e) {}

    // —— 书签（toggle）——
    var bmBtn = $('#btnBm');
    if (bmBtn) {
      bmBtn.addEventListener('click', function () {
        if (bmBtn.disabled) return;
        bmBtn.disabled = true;
        fetch('/api/bookmark.php', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          credentials: 'same-origin',
          body: JSON.stringify({ page_id: pageId })
        }).then(function (r) { return r.json(); }).then(function (j) {
          if (j.ok) {
            toast(j.bookmarked ? '已收藏本页书签 ⚑' : '已取消本页书签');
            setTimeout(function () { location.reload(); }, 350);
          } else {
            toast(j.err || '操作失败');
            bmBtn.disabled = false;
          }
        }).catch(function () { toast('网络异常，请重试'); bmBtn.disabled = false; });
      });
    }

    // —— 笔记（dialog）——
    var dlg = $('#noteDialog');
    var noteText = $('#noteText');

    function openNote() {
      if (!dlg || !noteText) return;
      var ncb = $('.note-body');
      noteText.value = ncb ? ncb.innerText.trim() : '';
      if (dlg.showModal) { dlg.showModal(); setTimeout(function () { noteText.focus(); }, 50); }
      else { dlg.setAttribute('open', 'open'); }
    }

    var btnNote = $('#btnNote');
    if (btnNote) btnNote.addEventListener('click', openNote);

    if (dlg) {
      var cancel = $('#noteCancel');
      if (cancel) cancel.addEventListener('click', function () { dlg.close ? dlg.close() : dlg.removeAttribute('open'); });
      var form = $('#noteForm');
      if (form) form.addEventListener('submit', function (ev) {
        ev.preventDefault();
        var txt = (noteText.value || '').trim();
        if (!txt) { toast('请先写点内容'); return; }
        fetch('/api/note.php', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          credentials: 'same-origin',
          body: JSON.stringify({ page_id: pageId, content: txt })
        }).then(function (r) { return r.json(); }).then(function (j) {
          if (j.ok) { toast('笔记已保存 ✎'); setTimeout(function () { location.reload(); }, 350); }
          else toast(j.err || '保存失败');
        }).catch(function () { toast('网络异常，请重试'); });
      });
    }

    function bindNoteCard() {
      $$('[data-note-edit]').forEach(function (b) {
        if (b.dataset.bound) return; b.dataset.bound = '1';
        b.addEventListener('click', openNote);
      });
      $$('[data-note-del]').forEach(function (b) {
        if (b.dataset.bound) return; b.dataset.bound = '1';
        b.addEventListener('click', function () {
          if (!confirm('确定删除这一页的笔记吗？')) return;
          fetch('/api/note.php', {
            method: 'POST', headers: { 'Content-Type': 'application/json' }, credentials: 'same-origin',
            body: JSON.stringify({ page_id: pageId, del: true })
          }).then(function (r) { return r.json(); }).then(function (j) {
            if (j.ok) { toast('笔记已删除'); setTimeout(function () { location.reload(); }, 300); }
            else toast(j.err || '删除失败');
          }).catch(function () { toast('网络异常，请重试'); });
        });
      });
    }
    bindNoteCard();

    // —— AI 解读（本卷 / 全经，流式）——
    var aiDlg = $('#aiDialog');
    var aiBody = $('#aiBody');
    var aiCtx = $('#aiCtx');
    var aiCopyBtn = $('#aiCopy');
    var aiCloseBtn = $('#aiClose');
    var aiReadBtn = $('#aiRead');
    var aiTabs = $$('.ai-tab');
    var AI = { tab: 'vol', store: {}, activeKey: '', loadingKey: '', ctrl: null };

    function aiEsc(s) {
      return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
    }
    function aiFmt(s) {
      return aiEsc(s).replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>');
    }
    function aiRender(raw, pending) {
      if (!aiBody) return;
      raw = String(raw || '');
      var lines = raw.split(/\r?\n/);
      var secs = [];
      var cur = null;
      for (var i = 0; i < lines.length; i++) {
        var ln = lines[i].replace(/\s+$/, '');
        var m = ln.match(/^【(.{1,24}?)】\s*(.*)$/);
        if (m) { cur = { t: m[1], lines: [] }; secs.push(cur); if (m[2]) cur.lines.push(m[2]); continue; }
        if (!cur) { cur = { t: '', lines: [] }; secs.push(cur); }
        cur.lines.push(ln);
      }
      var html = '';
      secs.forEach(function (sec) {
        html += '<div class="ai-sec">';
        if (sec.t) html += '<h4 class="ai-h">' + aiEsc(sec.t === '痛点' ? '主旨' : (sec.t === '一句话主旨' ? '概览' : sec.t)) + '</h4>';
        var buf = [];
        function flush() {
          if (!buf.length) return;
          var t = buf.join('');
          buf = [];
          if (t.trim()) html += '<p>' + aiFmt(t) + '</p>';
        }
        sec.lines.forEach(function (l) {
          if (/^\s*[-•·]\s+/.test(l)) { flush(); html += '<p class="ai-li">' + aiFmt(l.replace(/^\s*[-•·]\s+/, '')) + '</p>'; }
          else if (!l.trim()) { flush(); }
          else { buf.push(l); }
        });
        flush();
        html += '</div>';
      });
      if (pending) html += '<span class="ai-cursor"></span>';
      aiBody.innerHTML = html;
      aiBody.scrollTop = aiBody.scrollHeight;
    }
    function aiScopeKey(scope) {
      if (scope === 'book') return 'book:' + bookId;
      return 'vol:' + (body.dataset.volId || '0');
    }
    function aiScopeCtx(scope) {
      var bt = body.dataset.bookTitle || '';
      if (scope === 'book') return '《' + bt + '》· 全经';
      var vl = body.dataset.volLabel || '';
      return '《' + bt + '》' + (vl ? ' · ' + vl : '');
    }
    function aiSetTab(scope) {
      AI.tab = scope === 'book' ? 'book' : 'vol';
      aiTabs.forEach(function (b) {
        var on = b.getAttribute('data-scope') === AI.tab;
        b.classList.toggle('on', on);
        b.setAttribute('aria-selected', on ? 'true' : 'false');
      });
      if (aiCtx) aiCtx.textContent = aiScopeCtx(AI.tab);
    }
    function aiFail(obj, msg) {
      obj.done = true; obj.fail = true;
      if (AI.loadingKey === obj.key) AI.loadingKey = '';
      if (AI.activeKey === obj.key && aiBody) aiBody.innerHTML = '<p class="ai-err">' + aiEsc(msg || 'AI 解读失败，请稍后重试') + '</p>';
    }
    function aiFinish(obj, text) {
      obj.done = true; obj.fail = false;
      if (text) obj.text = text;
      if (AI.loadingKey === obj.key) AI.loadingKey = '';
      if (AI.activeKey === obj.key) aiRender(obj.text, false);
    }
    function aiLoad(scope) {
      aiReadStop();
      var key = aiScopeKey(scope);
      AI.activeKey = key;
      if (aiCtx) aiCtx.textContent = aiScopeCtx(scope);
      var st = AI.store[key];
      if (st && st.done && !st.fail) { aiRender(st.text, false); return; }
      if (AI.loadingKey === key) return;

      if (AI.ctrl) { try { AI.ctrl.abort(); } catch (e) {} }
      var ctrl = (typeof AbortController !== 'undefined') ? new AbortController() : null;
      AI.ctrl = ctrl;
      AI.loadingKey = key;
      var obj = { key: key, text: '', done: false, fail: false };
      AI.store[key] = obj;
      aiBody.innerHTML = '<p class="ai-loading">AI 正在整理' + (scope === 'book' ? '全经速览' : '本卷解读') + '，请稍候…</p>';

      var vid = parseInt(body.dataset.volId, 10) || 0;
      var payload = scope === 'book' ? { scope: 'book', id: bookId } : { scope: 'vol', id: vid };
      var opts = { method: 'POST', headers: { 'Content-Type': 'application/json' }, credentials: 'same-origin', body: JSON.stringify(payload) };
      if (ctrl) opts.signal = ctrl.signal;

      function pushDelta(txt) {
        obj.text += txt;
        if (AI.activeKey === obj.key) aiRender(obj.text, true);
      }
      fetch('/api/ai.php', opts).then(function (r) {
        var ct = (r.headers.get('content-type') || '');
        if (ct.indexOf('application/json') !== -1) {
          return r.json().then(function (j) { if (j.ok) aiFinish(obj, j.content); else aiFail(obj, j.err); });
        }
        if (!r.body || !r.body.getReader) {
          return r.text().then(function (t) {
            var out = '';
            t.split('\n').forEach(function (line) {
              if (line.indexOf('data:') === 0) {
                try {
                  var j = JSON.parse(line.slice(5).trim());
                  if (j.t) out += j.t;
                  if (j.done) aiFinish(obj, j.content || out);
                  if (j.error) aiFail(obj, j.error);
                } catch (e) {}
              }
            });
            if (!obj.done && out) aiFinish(obj, out);
          });
        }
        var reader = r.body.getReader();
        var dec = new TextDecoder('utf-8');
        var sbuf = '';
        function pump() {
          return reader.read().then(function (res) {
            if (res.done) { if (!obj.done) aiFinish(obj, obj.text); return; }
            sbuf += dec.decode(res.value, { stream: true });
            var ix;
            while ((ix = sbuf.indexOf('\n')) >= 0) {
              var line = sbuf.slice(0, ix).trim(); sbuf = sbuf.slice(ix + 1);
              if (line.indexOf('data:') !== 0) continue;
              var data = line.slice(5).trim();
              if (!data) continue;
              try {
                var j = JSON.parse(data);
                if (j.t) pushDelta(j.t);
                else if (j.error) { aiFail(obj, j.error); return; }
                else if (j.done) { aiFinish(obj, j.content || obj.text); return; }
              } catch (e) {}
            }
            return pump();
          });
        }
        return pump();
      }).catch(function (err) {
        if (err && err.name === 'AbortError') return;
        aiFail(obj, '网络异常，请稍后重试');
      });
    }
    /* —— AI 解读朗读（复用正文朗读的音色/语速） —— */
    var AI_READ = { on: false, idx: 0, sents: [], utter: null };
    function aiReadUI() {
      if (!aiReadBtn) return;
      aiReadBtn.textContent = AI_READ.on ? '⏹ 停止朗读' : '🔊 朗读';
      aiReadBtn.classList.toggle('on', AI_READ.on);
    }
    function aiReadStop() {
      AI_READ.on = false; AI_READ.idx = 0; AI_READ.sents = [];
      if (AI_READ.utter) {
        AI_READ.utter = null;
        if (typeof synth !== 'undefined' && synth) { try { synth.cancel(); } catch (e) {} }
      }
      aiReadUI();
    }
    function aiReadSpeak(i) {
      if (!AI_READ.on) return;
      if (i >= AI_READ.sents.length) {
        AI_READ.on = false; AI_READ.idx = 0; AI_READ.utter = null;
        aiReadUI();
        toast('朗读完毕');
        return;
      }
      AI_READ.idx = i;
      var u = new SpeechSynthesisUtterance(AI_READ.sents[i]);
      u.lang = 'zh-CN';
      u.rate = TTS.rate || 1;
      try { if (TTS.voice) u.voice = TTS.voice; } catch (e) {}
      AI_READ.utter = u;
      u.onend = function () {
        if (AI_READ.utter !== u) return;
        AI_READ.utter = null;
        aiReadSpeak(i + 1);
      };
      u.onerror = function (ev) {
        if (AI_READ.utter !== u) return;
        AI_READ.utter = null;
        var err = ev && ev.error;
        if (err === 'interrupted' || err === 'canceled') return;
        AI_READ.on = false;
        aiReadUI();
        toast('朗读中断（' + (err || '未知错误') + '）');
      };
      try { synth.speak(u); } catch (e) { AI_READ.on = false; aiReadUI(); toast('无法开始朗读'); }
    }
    function aiTextForRead(txt) {
      var s = String(txt || '');
      s = s.replace(/【痛点】/g, '【主旨】');
      s = s.replace(/【一句话主旨】/g, '【概览】');
      s = s.replace(/【([^】]{1,24})】/g, '$1，');
      s = s.replace(/^\s*[-•·]\s*/gm, '');
      s = s.replace(/\*\*/g, '');
      return s.trim();
    }
    function aiReadToggle() {
      if (!synth) { toast('当前浏览器不支持语音朗读'); return; }
      if (AI_READ.on) { aiReadStop(); toast('已停止朗读'); return; }
      var st = AI.store[AI.activeKey] || {};
      var txt = (st.text || '').trim();
      if (!txt) { toast('暂无内容可朗读'); return; }
      if (!st.done) { toast('内容还在生成，请稍候'); return; }
      if (typeof TTS !== 'undefined' && TTS && TTS.active) ttsStop();
      if (!TTS.voice && typeof ttsLoadVoices === 'function') ttsLoadVoices();
      AI_READ.sents = ttsSplit(aiTextForRead(txt));
      if (!AI_READ.sents.length) { toast('没有可朗读的文字'); return; }
      AI_READ.on = true;
      aiReadUI();
      aiReadSpeak(0);
      toast('正在朗读 AI 解读');
    }
    if (aiReadBtn) aiReadBtn.addEventListener('click', function () { aiReadToggle(); });
    if (aiDlg) aiDlg.addEventListener('close', function () { aiReadStop(); });

    function aiOpen() {
      if (!aiDlg) return;
      aiSetTab(AI.tab);
      if (aiDlg.showModal) { try { aiDlg.showModal(); } catch (e) { aiDlg.setAttribute('open', 'open'); } }
      else aiDlg.setAttribute('open', 'open');
      aiLoad(AI.tab);
    }
    var btnAi = $('#btnAi');
    if (btnAi) btnAi.addEventListener('click', aiOpen);
    aiTabs.forEach(function (b) {
      b.addEventListener('click', function () {
        var sc = b.getAttribute('data-scope');
        if (sc === AI.tab) return;
        aiSetTab(sc);
        aiLoad(sc);
      });
    });
    if (aiCloseBtn) aiCloseBtn.addEventListener('click', function () { aiReadStop(); aiDlg.close ? aiDlg.close() : aiDlg.removeAttribute('open'); });
    if (aiCopyBtn) aiCopyBtn.addEventListener('click', function () {
      var st = AI.store[AI.activeKey] || {};
      var t = st.text || '';
      if (!t) { toast('暂无内容可复制'); return; }
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(t).then(function () { toast('已复制解读内容'); }, function () { toast('复制失败'); });
      } else { toast('当前浏览器不支持复制'); }
    });

    // —— 键盘翻页 ——
    document.addEventListener('keydown', function (e) {
      if ((dlg && dlg.open) || (aiDlg && aiDlg.open)) return;
      var tag = (e.target && e.target.tagName) || '';
      if (tag === 'INPUT' || tag === 'TEXTAREA') return;
      if (e.key === 'ArrowLeft' || e.key === 'PageUp') {
        var p = $('.pager-btn.prev[href]'); if (p) location.href = p.href;
      } else if (e.key === 'ArrowRight' || e.key === 'PageDown' || e.key === ' ') {
        var n = $('.pager-btn.next[href]'); if (n) { e.preventDefault(); location.href = n.href; }
      }
    });

    // —— 触摸滑动翻页 ——
    var sheet = $('#sheet');
    var lastSwipeTs = 0;
    if (sheet) {
      var sx = 0, sy = 0, tracking = false;
      sheet.addEventListener('touchstart', function (e) {
        var t = e.changedTouches[0]; sx = t.clientX; sy = t.clientY; tracking = true;
      }, { passive: true });
      sheet.addEventListener('touchend', function (e) {
        if (!tracking) return; tracking = false;
        var t = e.changedTouches[0];
        var dx = t.clientX - sx, dy = t.clientY - sy;
        if (Math.abs(dx) > 70 && Math.abs(dx) > Math.abs(dy) * 1.5) {
          lastSwipeTs = Date.now();
          if (dx < 0) { var n = $('.pager-btn.next[href]'); if (n) location.href = n.href; }
          else { var p = $('.pager-btn.prev[href]'); if (p) location.href = p.href; }
        }
      }, { passive: true });
    }

    // —— 点击屏幕左右两侧翻页（左 28% 上一页 / 右 28% 下一页）——
    document.addEventListener('click', function (e) {
      if (e.defaultPrevented) return;
      var t = e.target;
      var inTtsUi = !!(t && t.closest && t.closest('.tts-bar, .tts-voices'));
      var vpOpen = $('#ttsVoices');
      if (!inTtsUi && vpOpen && !vpOpen.hidden) { vpOpen.hidden = true; return; }   // 点别处：先收起声音面板
      if (inTtsUi) return;
      if (Date.now() - lastSwipeTs < 900) return;           // 刚滑动翻页，忽略随后的 click
      if (t && t.closest && t.closest('a, button, input, textarea, select, label, dialog, .pager, .note-card, .bm-bar, .reader-top, .reader-tip, .reader-foot')) return;
      if ((dlg && dlg.open) || (aiDlg && aiDlg.open)) return;
      var sel = window.getSelection ? String(window.getSelection()) : '';
      if (sel.trim().length > 0) return;                     // 正在选字时不翻页
      var w = window.innerWidth || document.documentElement.clientWidth;
      var x = e.clientX;
      if (x <= w * 0.28) {
        var pv = $('.pager-btn.prev[href]');
        if (pv) location.href = pv.href; else toast('已是第一页');
      } else if (x >= w * 0.72) {
        var nx = $('.pager-btn.next[href]');
        if (nx) location.href = nx.href; else toast('已是最后一页');
      }
    });

    /* ================= 正文字号缩放（A- / A / A+ 连续无级） ================= */
    var fsDecBtn = $('#fontDec');
    var fsResetBtn = $('#fontReset');
    var fsIncBtn = $('#fontInc');
    var FS_MIN = 8, FS_MAX = 400, FS_KEY = 'qld_fs';

    function fsApply(px) {
      if (px == null) document.documentElement.style.removeProperty('--prose-fs');
      else document.documentElement.style.setProperty('--prose-fs', px + 'px');
    }
    function fsCurrent() {
      var p = $('.prose');
      return p ? (parseFloat(getComputedStyle(p).fontSize) || 18) : 18;
    }
    function fsStep(dir) {
      var cur = fsCurrent();
      var step = Math.max(1, Math.round(cur * 0.1));
      var next = Math.min(FS_MAX, Math.max(FS_MIN, cur + dir * step));
      if (Math.abs(next - cur) < 0.01) { toast(dir > 0 ? '已是最大字号' : '已是最小字号'); return; }
      next = Math.round(next * 10) / 10;
      fsApply(next);
      try { localStorage.setItem(FS_KEY, String(next)); } catch (e) {}
      toast('字号 ' + Math.round(next) + 'px');
    }
    try {
      var savedFs = parseFloat(localStorage.getItem(FS_KEY) || '');
      if (savedFs >= FS_MIN && savedFs <= FS_MAX) fsApply(savedFs);
    } catch (e) {}
    // 事件委托：无缝翻页（applyPage）会整块重建 #sheet，按钮监听不能绑死在节点上
    document.addEventListener('click', function (e) {
      var b = e.target && e.target.closest ? e.target.closest('#fontDec, #fontReset, #fontInc') : null;
      if (!b) return;
      if (b.id === 'fontDec') fsStep(-1);
      else if (b.id === 'fontInc') fsStep(1);
      else {
        fsApply(null);
        try { localStorage.removeItem(FS_KEY); } catch (e2) {}
        toast('已恢复默认字号');
      }
    });

    /* ================= 移动端屏幕常亮（Wake Lock，防止看着看着息屏） ================= */
    var wakeLock = null;
    var isMobileUA = (window.matchMedia && window.matchMedia('(pointer: coarse)').matches) ||
      (navigator.maxTouchPoints || 0) > 0 ||
      /Android|iPhone|iPad|iPod|Mobile|HarmonyOS/i.test(navigator.userAgent || '');
    function wakeAcquire() {
      if (!isMobileUA) return;
      if (!('wakeLock' in navigator)) return;
      if (wakeLock || document.visibilityState !== 'visible') return;
      try {
        navigator.wakeLock.request('screen').then(function (wl) {
          wakeLock = wl;
          wl.addEventListener('release', function () { wakeLock = null; });
        }).catch(function () {});
      } catch (e) {}
    }
    wakeAcquire();
    // 有些浏览器（如 Safari）要求先有用户手势才允许申请，首次触摸后再试一次
    ['pointerdown', 'touchstart', 'keydown'].forEach(function (ev) {
      document.addEventListener(ev, wakeAcquire, { once: true, passive: true });
    });
    document.addEventListener('visibilitychange', function () {
      if (document.visibilityState === 'visible') wakeAcquire();
    });
    window.addEventListener('pagehide', function () {
      if (wakeLock) { try { wakeLock.release(); } catch (e) {} wakeLock = null; }
    });

    /* ================= 语音朗读（浏览器内置语音合成） ================= */
    var synth = window.speechSynthesis || null;
    var ttsBtn = $('#btnTts');
    var ttsBar = $('#ttsBar');
    var ttsToggleBtn = $('#ttsToggle');
    var ttsStopBtn = $('#ttsStop');
    var ttsRateBtn = $('#ttsRate');
    var ttsVoiceBtn = $('#ttsVoice');
    var ttsContBtn = $('#ttsCont');
    var ttsStateEl = $('#ttsState');
    var ttsPosEl = $('#ttsPos');
    var ttsFillEl = $('#ttsFill');

    var TTS = {
      active: false, playing: false, idx: 0,
      sents: [], saved: [], curEl: null,
      rate: 1, autoNext: true,
      voices: [], voice: null
    };
    var curUtter = null;
    var TTS_RATES = [0.8, 1, 1.25, 1.5, 1.75, 2, 2.5, 3];

    try {
      var tcfg = JSON.parse(localStorage.getItem('qld_tts') || 'null');
      if (tcfg) {
        if (typeof tcfg.rate === 'number' && tcfg.rate >= 0.5 && tcfg.rate <= 3) TTS.rate = tcfg.rate;
        if (typeof tcfg.auto === 'boolean') TTS.autoNext = tcfg.auto;
      }
    } catch (e) {}

    function ttsSaveCfg() {
      try { localStorage.setItem('qld_tts', JSON.stringify({ rate: TTS.rate, auto: TTS.autoNext })); } catch (e) {}
    }

    function ttsFmtRate(r) {
      return (Math.round(r * 100) / 100) + '×';
    }

    // 把正文切成适合朗读的短句：按句末标点断句，过长的再按逗号类标点切块
    function ttsSplit(text) {
      var out = [];
      var cur = '';
      for (var i = 0; i < text.length; i++) {
        var ch = text.charAt(i);
        cur += ch;
        if ('。！？!?…；'.indexOf(ch) >= 0) {
          while (i + 1 < text.length && '。！？!?…”’」』）)》"；'.indexOf(text.charAt(i + 1)) >= 0) cur += text.charAt(++i);
          if (cur.trim()) out.push(cur.trim());
          cur = '';
        }
      }
      if (cur.trim()) out.push(cur.trim());
      var chunks = [];
      out.forEach(function (s) {
        while (s.length > 80) {
          var cut = -1;
          for (var k = 19; k < Math.min(s.length, 70); k++) {
            if ('，、：,;:'.indexOf(s.charAt(k)) >= 0) cut = k;
          }
          if (cut < 0) cut = 59;
          chunks.push(s.slice(0, cut + 1));
          s = s.slice(cut + 1);
        }
        if (s.trim()) chunks.push(s);
      });
      return chunks;
    }

    // 把正文段落拆成逐句 <span class="tts-s">，同时保存原文以便停止时还原
    function ttsBuild() {
      TTS.sents = []; TTS.saved = []; TTS.curEl = null;
      $$('.prose p').forEach(function (p) {
        TTS.saved.push(p.innerHTML);
        var chunks = ttsSplit(p.textContent || '');
        p.innerHTML = '';
        chunks.forEach(function (c) {
          var sp = document.createElement('span');
          sp.className = 'tts-s';
          sp.textContent = c;
          p.appendChild(sp);
          TTS.sents.push({ el: sp, text: c });
        });
      });
    }

    function ttsRestore() {
      var ps = $$('.prose p');
      for (var i = 0; i < ps.length && i < TTS.saved.length; i++) ps[i].innerHTML = TTS.saved[i];
      TTS.saved = []; TTS.sents = []; TTS.curEl = null;
    }

    function ttsVoiceScore(v) {
      var lang = String(v.lang || '').toLowerCase();
      var name = String(v.name || '').toLowerCase();
      var s = 0;
      if (lang === 'zh-cn' || lang === 'zh_cn' || lang === 'zh-hans-cn') s += 20;
      else if (lang.indexOf('zh') === 0) s += 5;
      if (/xiaoxiao|yunxi|xiaoyi|yunyang|huihui|yaoyao|kangkang|tingting|ting-ting|lili|google/.test(name)) s += 6;
      if (v.localService) s += 1;
      return s;
    }

    function ttsLoadVoices() {
      if (!synth) return;
      var all = synth.getVoices() || [];
      var zh = [];
      for (var i = 0; i < all.length; i++) {
        if (/^zh/i.test(all[i].lang || '') || /chinese|中文|普通话/i.test(all[i].name || '')) zh.push(all[i]);
      }
      zh.sort(function (a, b) { return ttsVoiceScore(b) - ttsVoiceScore(a); });
      TTS.voices = zh;
      var savedName = '';
      try { savedName = localStorage.getItem('qld_tts_voice') || ''; } catch (e) {}
      TTS.voice = null;
      for (var j = 0; j < zh.length; j++) if (savedName && zh[j].name === savedName) TTS.voice = zh[j];
      if (!TTS.voice && zh.length) TTS.voice = zh[0];
      if (ttsVoiceBtn) {
        ttsVoiceBtn.hidden = zh.length < 1;
        ttsVoiceBtn.title = TTS.voice ? ('当前声音：' + TTS.voice.name + '（点按切换）') : '未检测到中文语音，将用系统默认声音';
      }
      ttsRenderVoices();
    }

    function ttsShortName(v) {
      var n = String(v.name || '');
      n = n.replace(/^Microsoft\s+/i, '').replace(/^Google\s+/i, '');
      var cut = n.indexOf(' - ');
      if (cut > 0) n = n.slice(0, cut);
      return n || '默认声音';
    }

    function ttsGender(v) {
      var n = String(v.name || '').toLowerCase();
      if (/kangkang|yunxi|yunyang|yunjian|yunxia|yunhao/.test(n)) return '男声';
      if (/huihui|yaoyao|xiaoxiao|xiaoyi|tingting|ting-ting|meijia|sinji|lili|google/.test(n)) return '女声';
      return '';
    }

    function ttsRenderVoices() {
      var list = $('#ttsVoiceList');
      var tip = $('#ttsVoiceTip');
      if (!list) return;
      list.innerHTML = '';
      if (!TTS.voices.length) {
        if (tip) tip.textContent = '未检测到中文语音，当前将使用系统默认声音。可在系统设置中添加中文语音后再试。';
        return;
      }
      TTS.voices.forEach(function (v, i) {
        var b = document.createElement('button');
        b.type = 'button';
        b.className = 'tts-voice-item' + (TTS.voice === v ? ' on' : '');
        var g = ttsGender(v);
        b.textContent = ttsShortName(v) + (g ? ' · ' + g : '') + '（' + (v.lang || 'zh') + '）';
        b.addEventListener('click', function (ev) { ev.stopPropagation(); ttsPickVoice(i); });
        list.appendChild(b);
      });
      if (tip) {
        tip.textContent = TTS.voices.length > 1
          ? '共检测到 ' + TTS.voices.length + ' 个中文声音（来自本机系统/浏览器自带语音），点选即切换。'
          : '本机目前只提供这 1 个中文声音。iPhone 可到「设置 → 辅助功能 → 朗读内容 → 声音 → 中文」下载更多；安卓可在系统「文字转语音」设置里添加。';
      }
    }

    function ttsPickVoice(i) {
      var v = TTS.voices[i];
      if (!v) return;
      TTS.voice = v;
      try { localStorage.setItem('qld_tts_voice', v.name); } catch (e) {}
      if (ttsVoiceBtn) ttsVoiceBtn.title = '当前声音：' + v.name + '（点按切换）';
      var vp = $('#ttsVoices'); if (vp) vp.hidden = true;
      ttsRenderVoices();
      if (TTS.active && TTS.playing) {
        curUtter = null;
        try { synth.cancel(); } catch (e) {}
        ttsSpeak(TTS.idx);
      }
      var g = ttsGender(v);
      toast('已切换声音：' + ttsShortName(v) + (g ? ' · ' + g : ''));
    }
    if (synth) {
      ttsLoadVoices();
      if ('onvoiceschanged' in synth) synth.onvoiceschanged = function () { ttsLoadVoices(); };
    }

    function ttsUI() {
      if (!ttsBar) return;
      document.body.classList.toggle('tts-on', TTS.active);
      ttsBar.hidden = !TTS.active;
      if (ttsBtn) ttsBtn.classList.toggle('on', TTS.active);
      if (!TTS.active) {
        var vp0 = $('#ttsVoices');
        if (vp0) vp0.hidden = true;
        return;
      }
      if (ttsToggleBtn) {
        ttsToggleBtn.textContent = TTS.playing ? '⏸' : '▶';
        ttsToggleBtn.setAttribute('aria-label', TTS.playing ? '暂停朗读' : '继续朗读');
      }
      if (ttsStateEl) ttsStateEl.textContent = TTS.playing ? '正在朗读' : '已暂停';
      var total = TTS.sents.length;
      var cur = total ? Math.min(TTS.idx + 1, total) : 0;
      if (ttsPosEl) ttsPosEl.textContent = cur + ' / ' + total + ' 句';
      if (ttsFillEl) ttsFillEl.style.width = (total ? Math.round((TTS.idx / total) * 100) : 0) + '%';
      if (ttsRateBtn) ttsRateBtn.textContent = ttsFmtRate(TTS.rate);
      if (ttsContBtn) {
        ttsContBtn.classList.toggle('on', TTS.autoNext);
        ttsContBtn.setAttribute('aria-pressed', TTS.autoNext ? 'true' : 'false');
      }
    }

    function ttsMark(i) {
      if (TTS.curEl) TTS.curEl.classList.remove('on');
      var s = TTS.sents[i];
      TTS.curEl = s ? s.el : null;
      if (!s) return;
      s.el.classList.add('on');
      var r = s.el.getBoundingClientRect();
      if (r.top < 90 || r.bottom > (window.innerHeight || 800) - 110) {
        try { s.el.scrollIntoView({ block: 'center', behavior: 'smooth' }); } catch (e) { s.el.scrollIntoView(); }
      }
    }

    function ttsSpeak(i) {
      if (!synth) return;
      if (i >= TTS.sents.length) { ttsPageEnd(); return; }
      TTS.idx = i;
      // 读到接近本页末尾时，提前把下一页取回来存好（翻页无缝衔接）
      if (TTS.autoNext && TTS.sents.length && i >= TTS.sents.length - 4) ttsPrefetchNext();
      var it = TTS.sents[i];
      var u = new SpeechSynthesisUtterance(it.text);
      u.lang = 'zh-CN';
      u.rate = TTS.rate;
      if (TTS.voice) u.voice = TTS.voice;
      curUtter = u;
      u.onend = function () {
        if (curUtter !== u) return;
        curUtter = null;
        ttsSpeak(i + 1);
      };
      u.onerror = function (ev) {
        if (curUtter !== u) return;
        curUtter = null;
        var err = ev && ev.error;
        if (err === 'interrupted' || err === 'canceled') return;
        TTS.playing = false;
        ttsUI();
        toast('朗读中断（' + (err || '未知错误') + '）');
      };
      TTS.playing = true;
      ttsMark(i);
      ttsUI();
      try { synth.speak(u); } catch (e) { toast('无法开始朗读'); }
    }

    function ttsPause() {
      if (!curUtter) return;
      curUtter = null;
      try { synth.cancel(); } catch (e) {}
      TTS.playing = false;
      ttsUI();
    }

    function ttsStop() {
      curUtter = null;
      if (synth) { try { synth.cancel(); } catch (e) {} }
      TTS.active = false; TTS.playing = false; TTS.idx = 0;
      ttsRestore();
      ttsUI();
    }

    function ttsStart() {
      if (!synth) { toast('当前浏览器不支持语音朗读'); return; }
      if (AI_READ.on) aiReadStop();
      if (TTS.active && TTS.sents.length && $('.prose .tts-s')) {
        if (TTS.playing) ttsPause();
        else ttsSpeak(Math.min(TTS.idx, TTS.sents.length - 1));
        return;
      }
      TTS.active = true;
      ttsBuild();
      if (!TTS.sents.length) { TTS.active = false; ttsUI(); toast('本页没有可朗读的文字'); return; }
      ttsLoadVoices();
      ttsSpeak(0);
      ttsPrefetchNext();
    }

    function ttsPageEnd() {
      var nx = $('.pager-btn.next[href]');
      if (TTS.autoNext && nx) {
        toast('本页读完，翻到下一页继续…');
        ttsTurnTo(nx.href);
        return;
      }
      toast('本页已朗读完');
      ttsStop();
    }

    // 预取下一页 HTML 存起来：读完本页时直接用它，翻页不等待
    var ttsNextCache = {}, ttsPrefetchUrl = '';
    function ttsPrefetchNext() {
      var nx = $('.pager-btn.next[href]');
      if (!nx) return;
      var url = nx.href;
      if (ttsPrefetchUrl === url || ttsNextCache[url]) return;
      ttsPrefetchUrl = url;
      fetch(url, { credentials: 'same-origin' }).then(function (r) {
        if (!r.ok) throw new Error('HTTP ' + r.status);
        return r.text();
      }).then(function (html) {
        ttsNextCache[url] = html;
      }).catch(function () {
        if (ttsPrefetchUrl === url) ttsPrefetchUrl = '';
      });
    }

    // 读完一页后不整页刷新，取下一页内容就地替换后接着读（保持浏览器“用户已交互”状态，朗读不被打断）
    function ttsTurnTo(url) {
      var cached = ttsNextCache[url];
      if (cached) {
        delete ttsNextCache[url];
        ttsPrefetchUrl = '';
        ttsUsePage(cached);
        return;
      }
      fetch(url, { credentials: 'same-origin' }).then(function (r) {
        if (!r.ok) throw new Error('HTTP ' + r.status);
        return r.text();
      }).then(ttsUsePage).catch(function () {
        toast('翻页失败，已停止朗读');
        ttsStop();
      });
    }

    function ttsUsePage(html) {
      var doc = null;
      try { doc = new DOMParser().parseFromString(html, 'text/html'); } catch (e) {}
      if (!doc || !doc.querySelector('#sheet .prose')) { toast('翻页失败，已停止朗读'); ttsStop(); return; }
      applyPage(doc);
      ttsBuild();
      if (TTS.sents.length) { ttsSpeak(0); ttsPrefetchNext(); }
      else ttsPageEnd();
    }

    // 用下一页的 HTML 就地更新阅读页（正文、卷题、页码、翻页链接、书签/笔记状态、地址栏）
    function applyPage(doc) {
      var newSheet = doc.querySelector('#sheet');
      var oldSheet = $('#sheet');
      if (!newSheet || !oldSheet) return false;
      oldSheet.innerHTML = newSheet.innerHTML;

      var npager = doc.querySelector('.pager');
      var opager = $('.pager');
      if (npager && opager) opager.innerHTML = npager.innerHTML;

      var npos = doc.querySelector('.reader-pos');
      var opos = $('.reader-pos');
      if (npos && opos) opos.innerHTML = npos.innerHTML;

      var oldNote = $('#myNote');
      if (oldNote && oldNote.parentNode) oldNote.parentNode.removeChild(oldNote);
      var newNote = doc.querySelector('#myNote');
      if (newNote && opager && opager.parentNode) opager.parentNode.insertBefore(document.importNode(newNote, true), opager);

      var nbBm = doc.querySelector('#btnBm');
      if (nbBm && bmBtn) {
        var isOn = nbBm.classList.contains('on');
        bmBtn.classList.toggle('on', isOn);
        bmBtn.setAttribute('aria-pressed', isOn ? 'true' : 'false');
        var labNew = nbBm.querySelector('.tb-label');
        var labOld = bmBtn.querySelector('.tb-label');
        if (labNew && labOld) labOld.textContent = labNew.textContent;
      }
      var nn = doc.querySelector('#btnNote .tb-label');
      var on = $('#btnNote .tb-label');
      if (nn && on) on.textContent = nn.textContent;

      var db = (doc.body && doc.body.dataset) || {};
      if (db.pageId) body.dataset.pageId = db.pageId;
      if (db.pseq) body.dataset.pseq = db.pseq;
      if (db.volLabel) body.dataset.volLabel = db.volLabel;
      if (db.volId) body.dataset.volId = db.volId;
      pageId = parseInt(db.pageId || '0', 10) || pageId;
      if (doc.title) document.title = doc.title;
      var nmd = doc.querySelector('meta[name="description"]');
      var omd = document.querySelector('meta[name="description"]');
      if (nmd && omd) omd.setAttribute('content', nmd.getAttribute('content') || '');
      try { history.replaceState(null, '', '/read.php?page=' + pageId); } catch (e) {}
      try {
        localStorage.setItem('qld_last', JSON.stringify({
          page_id: pageId, book_id: bookId, book_title: body.dataset.bookTitle || '',
          vol: body.dataset.volLabel || '', pseq: parseInt(body.dataset.pseq, 10) || 1, ts: Date.now()
        }));
      } catch (e) {}
      bindNoteCard();
      return true;
    }

    if (ttsBtn) ttsBtn.addEventListener('click', function () { ttsStart(); });
    if (ttsToggleBtn) ttsToggleBtn.addEventListener('click', function () {
      if (!TTS.active) { ttsStart(); return; }
      if (TTS.playing) ttsPause();
      else ttsSpeak(Math.min(TTS.idx, Math.max(0, TTS.sents.length - 1)));
    });
    if (ttsStopBtn) ttsStopBtn.addEventListener('click', function () { ttsStop(); });
    if (ttsRateBtn) ttsRateBtn.addEventListener('click', function () {
      var i = TTS_RATES.indexOf(TTS.rate);
      TTS.rate = TTS_RATES[(i + 1) % TTS_RATES.length];
      ttsSaveCfg();
      if (TTS.active && TTS.playing) {
        curUtter = null;
        try { synth.cancel(); } catch (e) {}
        ttsSpeak(TTS.idx);
      } else {
        ttsUI();
      }
      toast('语速 ' + ttsFmtRate(TTS.rate));
    });
    if (ttsVoiceBtn) ttsVoiceBtn.addEventListener('click', function () {
      var vp = $('#ttsVoices');
      if (!vp) return;
      vp.hidden = !vp.hidden;
      ttsRenderVoices();
    });
    if (ttsContBtn) ttsContBtn.addEventListener('click', function () {
      TTS.autoNext = !TTS.autoNext;
      ttsSaveCfg();
      ttsUI();
      toast(TTS.autoNext ? '连读已开启：读完自动翻下一页' : '连读已关闭：读完本页即停');
    });
    window.addEventListener('pagehide', function () {
      if (synth) { try { synth.cancel(); } catch (e) {} }
    });

    // 调试/自测接口
    window.qldTts = {
      state: function () {
        return {
          active: TTS.active, playing: TTS.playing, idx: TTS.idx, total: TTS.sents.length,
          rate: TTS.rate, auto: TTS.autoNext, voices: TTS.voices.length,
          voice: TTS.voice ? TTS.voice.name : null, pageId: pageId
        };
      },
      next: function () { var nx = $('.pager-btn.next[href]'); if (nx) ttsTurnTo(nx.href); }
    };
  }

  /* ---------- 书签页：删除 ---------- */
  $$('[data-del-bm]').forEach(function (b) {
    b.addEventListener('click', function () {
      if (!confirm('删除这个书签？')) return;
      b.disabled = true;
      fetch('/api/bookmark.php', {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, credentials: 'same-origin',
        body: JSON.stringify({ page_id: parseInt(b.dataset.delBm, 10) })
      }).then(function (r) { return r.json(); }).then(function (j) {
        if (j.ok) { toast('书签已删除'); setTimeout(function () { location.reload(); }, 300); }
        else { toast(j.err || '删除失败'); b.disabled = false; }
      }).catch(function () { toast('网络异常，请重试'); b.disabled = false; });
    });
  });

  /* ---------- 笔记页：删除 ---------- */
  $$('[data-del-note]').forEach(function (b) {
    b.addEventListener('click', function () {
      if (!confirm('删除这条笔记？')) return;
      b.disabled = true;
      fetch('/api/note.php', {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, credentials: 'same-origin',
        body: JSON.stringify({ page_id: parseInt(b.dataset.page, 10), del: true })
      }).then(function (r) { return r.json(); }).then(function (j) {
        if (j.ok) { toast('笔记已删除'); setTimeout(function () { location.reload(); }, 300); }
        else { toast(j.err || '删除失败'); b.disabled = false; }
      }).catch(function () { toast('网络异常，请重试'); b.disabled = false; });
    });
  });
})();