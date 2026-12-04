/* Shared by the sign-in, forgot-password and reset-password pages:
   brand marks, field icons and the animated night-city scene behind the page.
   The scene is drawn procedurally on a <canvas> (no external images): a static
   layer (sky, skyline, lit windows, ground grid, roads) is rendered once per
   resize, and a light dynamic layer animates traffic light-trails, pulsing
   nodes, data arcs, tower beacons and drifting particles. It pauses when the
   tab is hidden and stays still under prefers-reduced-motion. */
(function () {
  'use strict';
  var US = window.US;

  US.$$('[data-mark]').forEach(function (el) { el.outerHTML = US.brandMark(); });
  US.$$('[data-icon]').forEach(function (el) { el.innerHTML = US.icon(el.getAttribute('data-icon')); });

  var canvas = US.$('[data-city-scene]');
  if (!canvas || !canvas.getContext) return;
  var ctx = canvas.getContext('2d');
  var reduce = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  var W = 0, H = 0, DPR = 1, horizon = 0, vp = { x: 0, y: 0 };
  var layer = null, roads = [], cars = [], motes = [], beacons = [], flickers = [], arcs = [], nodes = [];
  var seed = 1;
  function rnd() { seed = (seed * 16807) % 2147483647; return (seed - 1) / 2147483646; }
  function pick(a) { return a[Math.floor(rnd() * a.length)]; }
  function depth(y) { return Math.max(0, Math.min(1, (y - horizon) / (H - horizon))); }

  var WINDOW_COLORS = ['rgba(207,232,255,A)', 'rgba(207,232,255,A)', 'rgba(103,232,249,A)', 'rgba(255,214,150,A)', 'rgba(240,171,252,A)', 'rgba(147,197,253,A)'];
  function win(alpha) { return pick(WINDOW_COLORS).replace('A', alpha.toFixed(2)); }

  function bezier(p0, p1, p2, p3, n) {
    n = n || 90;
    var pts = [];
    for (var i = 0; i <= n; i++) {
      var t = i / n, u = 1 - t;
      pts.push({
        x: u * u * u * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t * t * t * p3[0],
        y: u * u * u * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t * t * t * p3[1]
      });
    }
    return pts;
  }
  function at(pts, t) {
    var f = Math.max(0, Math.min(1, t)) * (pts.length - 1), i = Math.floor(f), k = f - i, a = pts[i], b = pts[Math.min(pts.length - 1, i + 1)];
    return { x: a.x + (b.x - a.x) * k, y: a.y + (b.y - a.y) * k };
  }

  var L = null; // light layer: everything that glows is also drawn here, then blurred on top (bloom)

  function building(g, x, base, w, h, opts) {
    var top = base - h;
    var grad = g.createLinearGradient(x, top, x + w, base);
    grad.addColorStop(0, opts.top);
    grad.addColorStop(1, opts.bottom);
    g.fillStyle = grad;
    g.fillRect(x, top, w, h);
    // glass reflection band
    var refl = g.createLinearGradient(x, 0, x + w, 0);
    refl.addColorStop(0, 'rgba(120,170,255,0)'); refl.addColorStop(0.5, 'rgba(120,170,255,' + (opts.refl || 0.06) + ')'); refl.addColorStop(1, 'rgba(120,170,255,0)');
    g.fillStyle = refl; g.fillRect(x, top, w, h);
    // stepped crown / spire on some towers
    if (opts.crown && rnd() < 0.5) {
      var cw = w * (0.45 + rnd() * 0.3), ch = 4 + rnd() * h * 0.07;
      g.fillStyle = opts.top;
      g.fillRect(x + (w - cw) / 2, top - ch, cw, ch);
      if (rnd() < 0.65) {
        var sx = x + w / 2, sh = 8 + rnd() * 30;
        g.fillRect(sx - 0.7, top - ch - sh, 1.4, sh);
        beacons.push({ x: sx, y: top - ch - sh, phase: rnd() * 6, c: rnd() < 0.7 ? '255,80,90' : '103,232,249' });
      }
    }
    // windows: rows of lit panes, some floors fully lit
    var ww = opts.win, wh = opts.win * 1.4, gx = ww + opts.gap, gy = wh + opts.gap;
    for (var yy = top + 4; yy < base - wh - 2; yy += gy) {
      var band = rnd() < opts.band, rowTone = win(1);
      for (var xx = x + 2; xx < x + w - ww - 1; xx += gx) {
        if (band || rnd() < opts.lit) {
          var al = opts.alpha * (0.45 + rnd() * 0.55);
          var col = band ? rowTone.replace('1.00', al.toFixed(2)) : win(al);
          g.fillStyle = col; g.fillRect(xx, yy, ww, wh);
          if (opts.glow) { L.fillStyle = col; L.fillRect(xx, yy, ww, wh); }
          if (opts.flicker && rnd() < 0.02 && flickers.length < 70) flickers.push({ x: xx, y: yy, w: ww, h: wh, phase: rnd() * 10 });
        }
      }
    }
    // neon edge lines and rim light facing the vanishing point
    var left = x + w / 2 < vp.x, rim = left ? '103,232,249' : '232,121,249';
    g.fillStyle = 'rgba(' + rim + ',' + opts.rim + ')';
    g.fillRect(left ? x + w - 1 : x, top, 1.2, h);
    if (opts.neon && rnd() < opts.neon) {
      var nc = pick(['34,211,238', '232,121,249', '129,140,248', '45,212,191']);
      L.fillStyle = g.fillStyle = 'rgba(' + nc + ',.85)';
      var ex = left ? x + w - 1.6 : x;
      g.fillRect(ex, top, 1.6, h); L.fillRect(ex, top, 1.6, h);
      g.fillRect(x, top, w, 1.4); L.fillRect(x, top, w, 1.4);
    }
  }

  function buildStatic() {
    layer = document.createElement('canvas');
    layer.width = canvas.width; layer.height = canvas.height;
    var g = layer.getContext('2d');
    g.setTransform(DPR, 0, 0, DPR, 0, 0);
    var lights = document.createElement('canvas');
    lights.width = canvas.width; lights.height = canvas.height;
    L = lights.getContext('2d');
    L.setTransform(DPR, 0, 0, DPR, 0, 0);
    beacons = []; flickers = []; arcs = []; nodes = [];

    // sky
    var sky = g.createLinearGradient(0, 0, 0, horizon);
    sky.addColorStop(0, '#02040d'); sky.addColorStop(0.4, '#06102e'); sky.addColorStop(0.75, '#141a5a');
    sky.addColorStop(0.93, '#3a1f78'); sky.addColorStop(1, '#6a2b8c');
    g.fillStyle = sky; g.fillRect(0, 0, W, horizon + 2);
    var glow = g.createRadialGradient(vp.x, horizon, 0, vp.x, horizon, W * 0.75);
    glow.addColorStop(0, 'rgba(255,90,210,.42)'); glow.addColorStop(0.3, 'rgba(120,80,255,.2)'); glow.addColorStop(1, 'rgba(0,0,0,0)');
    g.fillStyle = glow; g.fillRect(0, 0, W, H);
    var glow2 = g.createRadialGradient(W * 0.2, horizon, 0, W * 0.2, horizon, W * 0.5);
    glow2.addColorStop(0, 'rgba(34,211,238,.24)'); glow2.addColorStop(1, 'rgba(0,0,0,0)');
    g.fillStyle = glow2; g.fillRect(0, 0, W, H);

    // stars
    for (var s = 0; s < 160; s++) {
      g.fillStyle = 'rgba(200,220,255,' + (0.15 + rnd() * 0.5).toFixed(2) + ')';
      var r = rnd() < 0.9 ? 0.6 : 1.2;
      g.fillRect(rnd() * W, rnd() * horizon * 0.5, r, r);
    }

    // far skyline
    for (var x = -20; x < W + 20;) {
      var w = 8 + rnd() * 20, bell = Math.exp(-Math.pow((x - vp.x) / (W * 0.45), 2));
      var h = H * (0.04 + rnd() * 0.08 + bell * 0.12);
      building(g, x, horizon + 1, w, h, { top: '#1b2366', bottom: '#241f66', win: 1.3, gap: 2, lit: 0.22, band: 0.04, alpha: 0.55, rim: 0.14, crown: false, refl: 0.04 });
      x += w + rnd() * 2;
    }
    var haze = g.createLinearGradient(0, horizon - H * 0.18, 0, horizon + 4);
    haze.addColorStop(0, 'rgba(110,70,190,0)'); haze.addColorStop(1, 'rgba(160,90,210,.38)');
    g.fillStyle = haze; g.fillRect(0, horizon - H * 0.18, W, H * 0.18 + 4);

    // ground plane with perspective grid
    var ground = g.createLinearGradient(0, horizon, 0, H);
    ground.addColorStop(0, '#24185a'); ground.addColorStop(0.15, '#0c1240'); ground.addColorStop(1, '#03060f');
    g.fillStyle = ground; g.fillRect(0, horizon, W, H - horizon);
    g.strokeStyle = 'rgba(110,150,255,.09)'; g.lineWidth = 1;
    for (var i = -26; i <= 26; i++) { g.beginPath(); g.moveTo(vp.x, horizon); g.lineTo(vp.x + i * W * 0.085, H); g.stroke(); }
    for (var k = 1; k <= 18; k++) {
      var gy = horizon + (H - horizon) * Math.pow(k / 18, 2.1);
      g.beginPath(); g.moveTo(0, gy); g.lineTo(W, gy); g.stroke();
    }

    // low-rise city blocks spread over the ground in perspective (back to front)
    var rows = 22;
    for (var rr = 1; rr <= rows; rr++) {
      var t = rr / rows, by = horizon + (H - horizon) * Math.pow(t, 1.7), d = depth(by), sc = 0.18 + d * 1.25;
      for (x = -30 + rnd() * 20; x < W + 30;) {
        var bw = (10 + rnd() * 16) * sc * 1.4, bh = (5 + rnd() * 18) * sc * (1 + 0.8 * Math.exp(-Math.pow((x - vp.x) / (W * 0.3), 2)));
        if (rnd() < 0.82) {
          building(g, x, by, bw, bh, { top: '#16205a', bottom: '#0a0f30', win: Math.max(0.9, 1.6 * sc), gap: Math.max(1.4, 2 * sc), lit: 0.3, band: 0.05, alpha: 0.75, rim: 0.2, glow: d > 0.15, refl: 0.05 });
          g.fillStyle = 'rgba(150,170,255,.10)'; g.fillRect(x, by - bh - 1.2 * sc, bw, 1.2 * sc);
        }
        x += bw + (3 + rnd() * 10) * sc;
      }
    }

    // mid skyline on the horizon, taller towards the centre
    for (x = -10; x < W + 10;) {
      w = 14 + rnd() * 30; bell = Math.exp(-Math.pow((x - vp.x) / (W * 0.3), 2));
      h = H * (0.07 + rnd() * 0.1 + bell * 0.24);
      building(g, x, horizon + H * 0.012, w, h, { top: '#1a2770', bottom: '#0b1238', win: 1.7, gap: 2.2, lit: 0.36, band: 0.06, alpha: 0.9, rim: 0.3, crown: true, flicker: true, glow: true, neon: 0.18, refl: 0.07 });
      x += w + 1 + rnd() * 6;
    }

    // downtown towers in front of the vanishing point
    var count = Math.max(7, Math.round(W / 130)), towers = [];
    for (var tt = 0; tt < count; tt++) {
      var cx = vp.x + (tt - count / 2) * (W * 0.6 / count) + (rnd() - 0.5) * 30;
      var tw = 28 + rnd() * 36, base = horizon + H * (0.035 + rnd() * 0.05);
      var th = H * (0.22 + rnd() * 0.26) * (0.75 + 0.55 * Math.exp(-Math.pow((cx - vp.x) / (W * 0.22), 2)));
      building(g, cx - tw / 2, base, tw, th, { top: '#20307e', bottom: '#0a1034', win: 2.1, gap: 2.4, lit: 0.48, band: 0.08, alpha: 1, rim: 0.5, crown: true, flicker: true, glow: true, neon: 0.45, refl: 0.1 });
      towers.push({ x: cx, y: base - th });
    }
    for (var a2 = 0; a2 + 1 < towers.length; a2 += 2) {
      var p0 = towers[a2], p1 = towers[Math.min(towers.length - 1, a2 + 2)];
      if (p0 === p1) continue;
      var mid = { x: (p0.x + p1.x) / 2, y: Math.min(p0.y, p1.y) - 30 - rnd() * 40 };
      arcs.push({ a: p0, m: mid, b: p1, phase: rnd() });
      g.strokeStyle = 'rgba(103,232,249,.22)'; g.setLineDash([3, 5]); g.lineWidth = 1;
      g.beginPath(); g.moveTo(p0.x, p0.y); g.quadraticCurveTo(mid.x, mid.y, p1.x, p1.y); g.stroke();
      g.setLineDash([]);
    }

    // highways: dark deck, glowing edges, faint lane line
    roads.forEach(function (rd) {
      var i, p, q, d;
      for (i = 1; i < rd.pts.length; i++) {
        p = rd.pts[i - 1]; q = rd.pts[i]; d = depth((p.y + q.y) / 2);
        g.strokeStyle = 'rgba(4,6,20,.95)'; g.lineWidth = 3 + 40 * d; g.lineCap = 'round';
        g.beginPath(); g.moveTo(p.x, p.y); g.lineTo(q.x, q.y); g.stroke();
      }
      for (i = 1; i < rd.pts.length; i++) {
        p = rd.pts[i - 1]; q = rd.pts[i]; d = depth((p.y + q.y) / 2);
        var col = 'rgba(' + rd.glow + ',' + (0.25 + 0.4 * d).toFixed(2) + ')';
        L.strokeStyle = g.strokeStyle = col; g.lineWidth = L.lineWidth = 0.7 + 2.2 * d; L.lineCap = 'round';
        // two edge lines
        var nx = -(q.y - p.y), ny = q.x - p.x, nl = Math.hypot(nx, ny) || 1, off = (1.5 + 20 * d);
        nx = nx / nl * off; ny = ny / nl * off;
        [1, -1].forEach(function (sgn) {
          g.beginPath(); g.moveTo(p.x + nx * sgn, p.y + ny * sgn); g.lineTo(q.x + nx * sgn, q.y + ny * sgn); g.stroke();
          L.beginPath(); L.moveTo(p.x + nx * sgn, p.y + ny * sgn); L.lineTo(q.x + nx * sgn, q.y + ny * sgn); L.stroke();
        });
      }
    });

    // ground nodes (sensors / junctions)
    [[0.32, 0.78], [0.5, 0.7], [0.68, 0.82], [0.2, 0.9], [0.82, 0.72]].forEach(function (n, i) {
      nodes.push({ x: W * n[0], y: horizon + (H - horizon) * (n[1] - 0.56) / 0.44, c: i % 2 ? '232,121,249' : '34,211,238', phase: i * 0.7 });
    });

    // bloom: blurred light layer added on top
    g.save();
    g.setTransform(1, 0, 0, 1, 0, 0);
    g.globalCompositeOperation = 'lighter';
    if ('filter' in g) {
      g.filter = 'blur(' + Math.round(10 * DPR) + 'px)'; g.globalAlpha = 0.75; g.drawImage(lights, 0, 0);
      g.filter = 'blur(' + Math.round(3 * DPR) + 'px)'; g.globalAlpha = 0.55; g.drawImage(lights, 0, 0);
      g.filter = 'none';
    }
    g.restore();

    // vignette
    var vg = g.createRadialGradient(W * 0.58, H * 0.5, Math.min(W, H) * 0.3, W * 0.58, H * 0.5, Math.max(W, H) * 0.85);
    vg.addColorStop(0, 'rgba(0,0,0,0)'); vg.addColorStop(1, 'rgba(1,3,10,.6)');
    g.fillStyle = vg; g.fillRect(0, 0, W, H);
  }

  function buildDynamic() {
    cars = [];
    roads.forEach(function (rd, ri) {
      var n = Math.round(rd.cars * Math.max(0.6, Math.min(1.4, W / 1400)));
      for (var i = 0; i < n; i++) {
        var away = rnd() < 0.5;
        cars.push({
          r: ri, t: rnd(), dir: away ? 1 : -1,
          speed: 0.05 + rnd() * 0.06,
          len: 0.02 + rnd() * 0.035,
          c: away ? pick(['255,92,92', '255,122,89', '255,79,216']) : pick(['200,235,255', '103,232,249', '255,220,170'])
        });
      }
    });
    motes = [];
    for (var m = 0; m < Math.round(W / 22); m++) {
      motes.push({ x: rnd() * W, y: rnd() * H, r: 0.6 + rnd() * 1.6, vy: 4 + rnd() * 10, vx: (rnd() - 0.5) * 4, a: 0.15 + rnd() * 0.45, c: rnd() < 0.6 ? '103,232,249' : '196,181,253', ph: rnd() * 6 });
    }
  }

  function layout() {
    DPR = Math.min(window.devicePixelRatio || 1, 1.5);
    W = canvas.clientWidth; H = canvas.clientHeight;
    if (!W || !H) return false;
    canvas.width = Math.round(W * DPR); canvas.height = Math.round(H * DPR);
    seed = 20261009;
    horizon = H * 0.56;
    vp = { x: W * 0.6, y: horizon };
    var hz = horizon + H * 0.015;
    roads = [
      { pts: bezier([-W * 0.08, H * 1.02], [W * 0.22, H * 0.82], [W * 0.46, H * 0.66], [vp.x - W * 0.03, hz]), glow: '255,122,89', cars: 26 },
      { pts: bezier([W * 0.4, H * 1.04], [W * 0.5, H * 0.84], [W * 0.57, H * 0.68], [vp.x, hz]), glow: '103,232,249', cars: 24 },
      { pts: bezier([W * 1.08, H * 0.98], [W * 0.86, H * 0.8], [W * 0.7, H * 0.66], [vp.x + W * 0.03, hz]), glow: '232,121,249', cars: 24 },
      { pts: bezier([-W * 0.08, H * 0.72], [W * 0.3, H * 0.62], [W * 0.66, H * 0.9], [W * 1.08, H * 0.7]), glow: '103,232,249', cars: 22 },
      { pts: bezier([W * 0.12, H * 1.06], [W * 0.3, H * 0.78], [W * 0.78, H * 0.96], [W * 1.08, H * 0.86]), glow: '255,79,216', cars: 18 }
    ];
    buildStatic();
    buildDynamic();
    return true;
  }

  function drawFrame(time, dt) {
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.drawImage(layer, 0, 0);
    ctx.setTransform(DPR, 0, 0, DPR, 0, 0);
    ctx.globalCompositeOperation = 'lighter';
    ctx.lineCap = 'round';

    // traffic light-trails
    for (var i = 0; i < cars.length; i++) {
      var c = cars[i], rd = roads[c.r];
      var p = at(rd.pts, c.t), d = depth(p.y);
      c.t += c.dir * c.speed * (0.35 + d * 1.3) * dt;
      if (c.t > 1) c.t -= 1; else if (c.t < 0) c.t += 1;
      var q = at(rd.pts, c.t - c.dir * c.len * (0.6 + d));
      var wdt = 0.7 + 3.4 * d;
      ctx.strokeStyle = 'rgba(' + c.c + ',.22)'; ctx.lineWidth = wdt * 3.6;
      ctx.beginPath(); ctx.moveTo(q.x, q.y); ctx.lineTo(p.x, p.y); ctx.stroke();
      ctx.strokeStyle = 'rgba(' + c.c + ',.9)'; ctx.lineWidth = wdt;
      ctx.beginPath(); ctx.moveTo(q.x, q.y); ctx.lineTo(p.x, p.y); ctx.stroke();
    }

    var ts = time / 1000;
    // window flicker
    for (i = 0; i < flickers.length; i++) {
      var f = flickers[i], v = 0.5 + 0.5 * Math.sin(ts * 0.9 + f.phase);
      if (v > 0.6) { ctx.fillStyle = 'rgba(255,230,180,' + ((v - 0.6) * 1.6).toFixed(2) + ')'; ctx.fillRect(f.x, f.y, f.w, f.h); }
    }
    // beacons
    for (i = 0; i < beacons.length; i++) {
      var b = beacons[i], on = Math.max(0, Math.sin(ts * 2.2 + b.phase));
      var gr = ctx.createRadialGradient(b.x, b.y, 0, b.x, b.y, 7);
      gr.addColorStop(0, 'rgba(' + b.c + ',' + (0.9 * on).toFixed(2) + ')'); gr.addColorStop(1, 'rgba(' + b.c + ',0)');
      ctx.fillStyle = gr; ctx.fillRect(b.x - 7, b.y - 7, 14, 14);
    }
    // data arcs with a travelling pulse
    for (i = 0; i < arcs.length; i++) {
      var ar = arcs[i], u = (ts * 0.22 + ar.phase) % 1, iu = 1 - u;
      var px = iu * iu * ar.a.x + 2 * iu * u * ar.m.x + u * u * ar.b.x, py = iu * iu * ar.a.y + 2 * iu * u * ar.m.y + u * u * ar.b.y;
      var g2 = ctx.createRadialGradient(px, py, 0, px, py, 8);
      g2.addColorStop(0, 'rgba(103,232,249,.95)'); g2.addColorStop(1, 'rgba(103,232,249,0)');
      ctx.fillStyle = g2; ctx.fillRect(px - 8, py - 8, 16, 16);
    }
    // pulsing ground nodes
    for (i = 0; i < nodes.length; i++) {
      var n = nodes[i], ph = ((ts * 0.5 + n.phase) % 1), dd = depth(n.y), rr = (4 + 26 * ph) * (0.5 + dd);
      ctx.strokeStyle = 'rgba(' + n.c + ',' + (0.7 * (1 - ph)).toFixed(2) + ')'; ctx.lineWidth = 1.2;
      ctx.beginPath(); ctx.ellipse(n.x, n.y, rr, rr * 0.38, 0, 0, Math.PI * 2); ctx.stroke();
      ctx.fillStyle = 'rgba(' + n.c + ',.95)';
      ctx.beginPath(); ctx.arc(n.x, n.y, 2 + 1.5 * dd, 0, Math.PI * 2); ctx.fill();
    }
    // drifting particles
    for (i = 0; i < motes.length; i++) {
      var m = motes[i];
      m.y -= m.vy * dt; m.x += m.vx * dt;
      if (m.y < -5) { m.y = H + 5; m.x = Math.random() * W; }
      var al = m.a * (0.6 + 0.4 * Math.sin(ts * 1.5 + m.ph));
      ctx.fillStyle = 'rgba(' + m.c + ',' + al.toFixed(2) + ')';
      ctx.beginPath(); ctx.arc(m.x, m.y, m.r, 0, Math.PI * 2); ctx.fill();
    }
    ctx.globalCompositeOperation = 'source-over';
  }

  var last = 0, running = false, rafId = 0, FRAME = 1000 / 40;
  function loop(now) {
    rafId = requestAnimationFrame(loop);
    if (now - last < FRAME) return;
    var dt = Math.min(0.1, (now - (last || now)) / 1000);
    last = now;
    drawFrame(now, dt);
  }
  function start() {
    if (running || reduce || document.hidden) return;
    running = true; last = 0; rafId = requestAnimationFrame(loop);
  }
  function stop() { running = false; cancelAnimationFrame(rafId); }

  if (!layout()) return;
  drawFrame(performance.now(), 0);
  canvas.classList.add('is-drawn');
  start();

  document.addEventListener('visibilitychange', function () { if (document.hidden) stop(); else start(); });
  var resizeTimer = 0;
  window.addEventListener('resize', function () {
    clearTimeout(resizeTimer);
    resizeTimer = setTimeout(function () { if (layout()) drawFrame(performance.now(), 0); }, 150);
  });
})();
