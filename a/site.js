/* The page reads fine without any of this. No libraries, and nothing goes anywhere. Written for Chrome 63 too: that is what many of the radios have. */
(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var calm = window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches;
  var narrow = window.matchMedia && matchMedia('(max-width: 760px)').matches;
  var watch = function (el, near, seen) {
    if (!('IntersectionObserver' in window)) { seen(true); return; }
    new IntersectionObserver(function (e) { e.forEach(function (x) { seen(x.isIntersecting, x); }); }, near).observe(el);
  };
  var play = function (v) { var p = v.play(); if (p && p.catch) p.catch(function () {}); };

  var loaded = function (then) { if (document.readyState === 'complete') then(); else window.addEventListener('load', then); };

  /* On a phone the radio's app must not land on the phone: the step says where to go on the radio instead. The radio itself is 600 high or more */
  if (window.screen && Math.min(screen.width, screen.height) < 540) document.documentElement.className += ' phone';

  /* first screen: the picture is there right away. The clip is fetched after the page is through, and comes over the picture when it runs */
  var hero = $('heroClip');
  if (!calm) loaded(function () {
    hero.src = narrow ? 'a/hero-phone.mp4' : 'a/hero.mp4';
    hero.addEventListener('playing', function () { hero.classList.add('on'); });
    watch(hero, { threshold: 0.05 }, function (on) { if (on) play(hero); else hero.pause(); });
  });

  /* the clock of the bar */
  var clock = $('clock'), tick = function () { var d = new Date(), h = d.getHours() % 12 || 12, m = d.getMinutes(); clock.textContent = h + ':' + (m < 10 ? '0' : '') + m; };
  tick(); setInterval(tick, 5000);

  /* which part of the page is in front */
  var links = [].slice.call(document.querySelectorAll('.dock a')), at = function () {
    var y = window.innerHeight * 0.45, now = 0;
    ['top', 'car', 'start', 'questions'].forEach(function (id, i) { if ($(id).getBoundingClientRect().top < y) now = i; });
    links.forEach(function (a, i) { a.classList.toggle('at', i === now); });
  }, wait = 0;
  window.addEventListener('scroll', function () { if (!wait) wait = requestAnimationFrame(function () { wait = 0; at(); }); }, { passive: true });
  at();

  /* ---------- the car: 72 pictures all around, in two files of 36, so it can be turned after the first one ---------- */
  var N = 72, FW = 560, FH = 310, paints = [
    ['black', 'Black Raven', '#0b0c0e'], ['platinum', 'Light Platinum', '#aeb2b6'], ['redline', 'Red Line', '#7e1418'], ['stealth', 'Stealth Gray', '#4d5359'],
    ['infrared', 'Infrared', '#a5131b'], ['thunder', 'Thunder Gray', '#36383c'], ['white', 'White Diamond', '#e9e8e3'], ['blue', 'Blue', '#1445a8']];
  var spin = $('spin'), sx = spin.getContext('2d'), sheets = [null, null], angle = 0, speed = 0, held = false, picked = -1, turning = 0, last = 0, touched = false, name = $('paintName'), hint = $('hint');
  function car() {
    var f = ((Math.round(angle / 360 * N) % N) + N) % N, part = f % 2;
    if (!sheets[part]) { part = 0; f = f - f % 2; }
    var s = sheets[part];
    if (!s) return;
    var k = (f - part) / 2;
    sx.clearRect(0, 0, spin.width, spin.height);
    sx.drawImage(s, k % 6 * FW, Math.floor(k / 6) * FH, FW, FH, 0, 0, spin.width, spin.height);
  }
  function load(i) {
    var mine = picked = i, p = paints[i], got = [null, null];
    [].forEach.call($('paints').children, function (b, n) { b.setAttribute('aria-pressed', n === i ? 'true' : 'false'); });
    name.textContent = sheets[0] ? p[1] + ', loading' : p[1];
    var one = function (part, then) {
      var im = new Image();
      im.onload = function () { if (picked !== mine) return; got[part] = im; then(); };
      im.onerror = function () { if (picked === mine && part === 0) name.textContent = p[1] + ' didn\'t load. Tap it again'; };
      im.src = 'a/' + p[0] + '-' + part + '.webp';
    };
    one(0, function () {
      sheets = [got[0], null]; name.textContent = p[1]; car();
      one(1, function () { sheets[1] = got[1]; car(); });
    });
  }
  paints.forEach(function (p, i) {
    var b = document.createElement('button');
    b.type = 'button'; b.setAttribute('aria-label', p[1]); b.setAttribute('aria-pressed', i === 0 ? 'true' : 'false'); b.style.setProperty('--c', p[2]);
    b.onclick = function () { load(i); };
    $('paints').appendChild(b);
  });
  function coast(t) {
    turning = 0;
    if (held) return;
    var dt = Math.min(50, t - last) / 1000; last = t;
    angle += speed * dt; speed *= Math.pow(0.12, dt);
    car();
    if (Math.abs(speed) > 4) turning = requestAnimationFrame(coast); else speed = 0;
  }
  function roll() { if (!turning && !held) { last = performance.now(); turning = requestAnimationFrame(coast); } }
  function once(t0) {
    requestAnimationFrame(function step(t) {
      var k = Math.max(0, Math.min(1, (t - t0) / 3600));
      if (held || turning) return;
      angle = -360 * (k < 0.5 ? 2 * k * k : 1 - 2 * (1 - k) * (1 - k)); car();
      if (k < 1) requestAnimationFrame(step); else angle = 0;
    });
  }
  var px = 0, pt = 0;
  spin.addEventListener('pointerdown', function (e) { held = touched = true; speed = 0; px = e.clientX; pt = e.timeStamp; if (spin.setPointerCapture) spin.setPointerCapture(e.pointerId); hint.classList.add('gone'); });
  spin.addEventListener('pointermove', function (e) {
    if (!held) return;
    var d = (e.clientX - px) * 360 / (spin.clientWidth * 1.15), dt = Math.max(8, e.timeStamp - pt);
    angle -= d; speed = 0.6 * speed - 0.4 * d / dt * 1000; px = e.clientX; pt = e.timeStamp; car();
  });
  var let_go = function () { if (!held) return; held = false; speed = Math.max(-420, Math.min(420, speed)); roll(); };
  spin.addEventListener('pointerup', let_go); spin.addEventListener('pointercancel', let_go);
  spin.addEventListener('keydown', function (e) { var d = e.key === 'ArrowLeft' ? 10 : e.key === 'ArrowRight' ? -10 : 0; if (d) { e.preventDefault(); touched = true; angle += d; car(); hint.classList.add('gone'); } });
  /* after the first screen is there: as soon as somebody scrolls, or a moment later */
  var near = false, ready = false, begin = function () { if (near && ready && picked < 0) load(0); };
  watch($('car'), { rootMargin: '900px 0px' }, function (on) { near = near || on; begin(); });
  window.addEventListener('scroll', function once2() { ready = true; begin(); window.removeEventListener('scroll', once2); }, { passive: true });
  loaded(function () { setTimeout(function () { ready = true; begin(); }, 2500); });
  /* it shows once that it turns */
  if (!calm) watch(spin, { threshold: 0.6 }, function (on) { if (on && !touched && sheets[1]) { touched = true; once(performance.now()); } });

  /* ---------- the RPM gauge of the Track page ---------- */
  var ring = $('ring'), g = ring.getContext('2d'), glow = $('glow'), hold = $('hold'), rpm = 850, foot = false, shown = -1, run = 0, was = 0, cut = 0;
  var SHIFT = 6200, FROM = 4200, TOP = 7000, A0 = Math.PI * 0.75, A = Math.PI * 1.5, F = 'Saira,"Segoe UI",Roboto,Arial,sans-serif';
  function gauge() {
    var c = 500, r = 372, part = rpm / TOP, hot = Math.max(0, Math.min(1, (rpm - FROM) / (SHIFT - FROM))), i, a, x;
    g.clearRect(0, 0, 1000, 1000);
    if (hot > 0) {
      x = g.createRadialGradient(c, c, r * 0.86, c, c, 500); x.addColorStop(0, 'rgba(255,160,24,' + 0.62 * hot + ')'); x.addColorStop(0.4, 'rgba(255,130,0,' + 0.24 * hot + ')'); x.addColorStop(1, 'rgba(255,120,0,0)');
      g.fillStyle = x; g.beginPath(); g.arc(c, c, 500, 0, 7); g.arc(c, c, r - 24, 0, 7, true); g.fill();
    }
    g.lineWidth = 40; g.lineCap = 'round';
    g.strokeStyle = '#1d1f22'; g.beginPath(); g.arc(c, c, r, A0, A0 + A); g.stroke();
    g.strokeStyle = 'rgba(255,160,24,.3)'; g.lineCap = 'butt'; g.beginPath(); g.arc(c, c, r, A0 + A * FROM / TOP, A0 + A * SHIFT / TOP); g.stroke();
    g.lineCap = 'round';
    x = g.createLinearGradient(120, 700, 700, 120); x.addColorStop(0, '#6d7178'); x.addColorStop(1, '#ffffff');
    g.strokeStyle = x; g.beginPath(); g.arc(c, c, r, A0, A0 + A * Math.max(0.02, Math.min(part, FROM / TOP))); g.stroke();
    if (rpm > FROM) { g.strokeStyle = '#ffae2b'; g.beginPath(); g.arc(c, c, r, A0 + A * FROM / TOP, A0 + A * Math.min(1, part)); g.stroke(); }
    a = A0 + A * Math.min(1, part);
    g.fillStyle = 'rgba(255,255,255,.2)'; g.beginPath(); g.arc(c + r * Math.cos(a), c + r * Math.sin(a), 40, 0, 7); g.fill();
    g.fillStyle = hot > 0 ? '#ffcf7a' : '#fff'; g.beginPath(); g.arc(c + r * Math.cos(a), c + r * Math.sin(a), 21, 0, 7); g.fill();
    g.textAlign = 'center'; g.textBaseline = 'middle'; g.font = '350 40px ' + F;
    for (i = 0; i <= 28; i++) {
      a = A0 + A * i / 28; x = i % 4 === 0;
      g.strokeStyle = x ? 'rgba(255,255,255,.72)' : 'rgba(255,255,255,.28)'; g.lineWidth = x ? 4 : 2.5; g.lineCap = 'butt';
      g.beginPath(); g.moveTo(c + 408 * Math.cos(a), c + 408 * Math.sin(a)); g.lineTo(c + (x ? 432 : 422) * Math.cos(a), c + (x ? 432 : 422) * Math.sin(a)); g.stroke();
      if (x) { g.fillStyle = 'rgba(255,255,255,.66)'; g.fillText(String(i / 4), c + 466 * Math.cos(a), c + 466 * Math.sin(a) + 2); }
    }
    a = A0 + A * SHIFT / TOP; g.strokeStyle = '#ffae2b'; g.lineWidth = 9; g.beginPath(); g.moveTo(c + 402 * Math.cos(a), c + 402 * Math.sin(a)); g.lineTo(c + 446 * Math.cos(a), c + 446 * Math.sin(a)); g.stroke();
    var n = Math.round(rpm / 50) * 50, s = String(n); if (n >= 1000) s = s.slice(0, -3) + ',' + s.slice(-3);
    g.fillStyle = '#fff'; g.font = '300 176px ' + F; g.fillText(s, c, c + 4, 620);
    g.font = '400 42px ' + F; g.fillStyle = 'rgba(255,255,255,.62)'; g.fillText('RPM', c, c + 124);
    if (rpm >= SHIFT) { g.font = '600 60px ' + F; g.fillStyle = '#ffae2b'; g.fillText('SHIFT', c, c - 138); }
    glow.style.opacity = calm ? 0 : (0.95 * hot * hot).toFixed(3);
  }
  function engine(t) {
    var dt = Math.min(50, t - was) / 1000; was = t;
    if (foot && t > cut) { rpm += (5200 - rpm * 0.42) * dt; if (rpm > 6620) { rpm = 6620; cut = t + 70; if (navigator.vibrate && !calm) navigator.vibrate(12); } }
    else if (foot) rpm -= 3600 * dt;
    else rpm += (850 - rpm) * Math.min(1, 2.1 * dt);
    gauge();
    run = foot || rpm > 870 ? requestAnimationFrame(engine) : 0;
    if (!run) { rpm = 850; gauge(); }
  }
  function press(on) { return function (e) { if (on && e.cancelable) e.preventDefault(); foot = on; if (on && e.target.focus) e.target.focus({ preventScroll: true }); if (!run && (on || rpm > 870)) { was = performance.now(); run = requestAnimationFrame(engine); } }; }
  [hold, ring].forEach(function (el) {
    el.addEventListener('pointerdown', press(true));
    ['pointerup', 'pointercancel', 'pointerleave'].forEach(function (n) { el.addEventListener(n, press(false)); });
    el.addEventListener('contextmenu', function (e) { e.preventDefault(); });
  });
  hold.addEventListener('keydown', function (e) { if ((e.key === ' ' || e.key === 'Enter') && !e.repeat) press(true)(e); });
  hold.addEventListener('keyup', press(false)); hold.addEventListener('blur', press(false)); window.addEventListener('blur', press(false));
  // drawn again when it comes into view: a phone may have let go of what was drawn while nobody saw it. The first time it blips once by itself
  var blipped = false;
  watch(ring, { threshold: 0.75 }, function (on) {
    if (!on) { foot = false; return; }
    gauge();
    if (blipped || calm || foot) return;
    blipped = true; foot = true; was = performance.now(); if (!run) run = requestAnimationFrame(engine);
    setTimeout(function () { foot = false; }, 620);
  });
  watch($('rev'), {}, function (on) { if (on) gauge(); });
  gauge(); if (document.fonts && document.fonts.load) document.fonts.load('300 20px Saira').then(gauge, gauge);

  /* ---------- the clips of the Tech 2 ---------- */
  [].forEach.call(document.querySelectorAll('.clip'), function (v) {
    var stopped = false;
    if (calm) { v.controls = true; v.src = v.getAttribute('data-src'); return; }
    v.addEventListener('click', function () { stopped = !v.paused; if (stopped) v.pause(); else play(v); });
    watch(v, { threshold: 0.45 }, function (on) { if (on && !stopped) { if (!v.src) v.src = v.getAttribute('data-src'); play(v); } else v.pause(); });
  });

  /* ---------- the light show: a big hit on the beat, a small one between every second pair ---------- */
  var lamps = [].slice.call(document.querySelectorAll('#lamps img')), go = $('play'), beat = 0, step = 0, BEAT = 600;
  function light(i) { lamps.forEach(function (l, k) { l.className = k % 4 === i || k % 4 === 0 ? 'on' : ''; }); }
  function hit() {
    var big = step % 2 === 0 ? 1 : 2, small = step % 2 === 1; step++;
    light(big); setTimeout(function () { if (beat) light(0); }, 200);
    if (small) setTimeout(function () { if (beat) { light(3); setTimeout(function () { if (beat) light(0); }, 120); } }, BEAT * 0.55);
  }
  function show(on) {
    if (beat) clearInterval(beat);
    beat = 0; step = 0; light(0);
    if (on) { beat = 1; hit(); beat = setInterval(hit, calm ? 2400 : BEAT); }
    go.textContent = on ? 'Stop' : 'Start the light show'; go.setAttribute('aria-pressed', on ? 'true' : 'false');
  }
  go.onclick = function () { show(!beat); };
  watch($('lights'), {}, function (on) { if (!on && beat) show(false); });

  /* ---------- the row to swipe ---------- */
  var rail = $('rail'), by = function (d) { return function () { var f = rail.children[0]; var w = f.offsetWidth + 26; if (rail.scrollBy) rail.scrollBy({ left: d * w, behavior: calm ? 'auto' : 'smooth' }); else rail.scrollLeft += d * w; }; };
  $('prev').onclick = by(-1); $('next').onclick = by(1);
})();
