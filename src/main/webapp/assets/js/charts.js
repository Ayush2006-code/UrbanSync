/* Lightweight SVG charts (no external library, CSP-safe): line/area, bars, gauge.
   Colours come from CSS variables so charts follow the light/dark theme. */
(function () {
  'use strict';
  var US = window.US;
  var NS = 'http://www.w3.org/2000/svg';

  function tip() {
    var t = document.querySelector('.chart-tip');
    if (!t) { t = document.createElement('div'); t.className = 'chart-tip'; t.hidden = true; document.body.appendChild(t); }
    return t;
  }
  function showTip(e, html) {
    var t = tip(); t.innerHTML = html; t.hidden = false;
    t.style.left = Math.min(window.innerWidth - t.offsetWidth - 8, e.clientX + 12) + 'px';
    t.style.top = (e.clientY - t.offsetHeight - 10) + 'px';
  }
  function hideTip() { tip().hidden = true; }
  function niceMax(v) {
    if (v <= 4) return 4; // keeps whole-number ticks for small counts
    var p = Math.pow(10, Math.floor(Math.log10(v))), n = v / p;
    return (n <= 1 ? 1 : n <= 2 ? 2 : n <= 5 ? 5 : 10) * p;
  }
  function color(c) { return c && c.indexOf('--') === 0 ? US.cssVar(c) : c; }
  var seq = 0;
  function uid(p) { return 'usc' + p + (++seq); }
  function f1(v) { return (Math.round(v * 10) / 10).toString(); }

  /** Smooth path through points (monotone cubic, so the curve never overshoots the data). */
  function smooth(pts) {
    if (pts.length < 3) return pts.map(function (p, i) { return (i ? 'L' : 'M') + f1(p[0]) + ' ' + f1(p[1]); }).join(' ');
    var n = pts.length, dx = [], m = [], t = [];
    for (var i = 0; i < n - 1; i++) { dx[i] = pts[i + 1][0] - pts[i][0]; m[i] = (pts[i + 1][1] - pts[i][1]) / (dx[i] || 1); }
    t[0] = m[0]; t[n - 1] = m[n - 2];
    for (i = 1; i < n - 1; i++) t[i] = (m[i - 1] * m[i] <= 0) ? 0 : (m[i - 1] + m[i]) / 2;
    for (i = 0; i < n - 1; i++) {
      if (m[i] === 0) { t[i] = 0; t[i + 1] = 0; continue; }
      var a = t[i] / m[i], b = t[i + 1] / m[i], h = a * a + b * b;
      if (h > 9) { var k = 3 / Math.sqrt(h); t[i] = k * a * m[i]; t[i + 1] = k * b * m[i]; }
    }
    var d = 'M' + f1(pts[0][0]) + ' ' + f1(pts[0][1]);
    for (i = 0; i < n - 1; i++) {
      var h3 = dx[i] / 3;
      d += ' C' + f1(pts[i][0] + h3) + ' ' + f1(pts[i][1] + t[i] * h3) + ' ' + f1(pts[i + 1][0] - h3) + ' ' + f1(pts[i + 1][1] - t[i + 1] * h3) +
        ' ' + f1(pts[i + 1][0]) + ' ' + f1(pts[i + 1][1]);
    }
    return d;
  }

  /**
   * Line chart. opts: {labels:[], series:[{name, color:'--line', values:[], area:true}], unit:'', max, height}
   * Null values break the line (no data for that day).
   */
  function line(el, opts) {
    var W = Math.max(280, Math.round(el.clientWidth || 640)), H = opts.height || 220, L = 36, R = 12, T = 14, B = 26;
    var all = [];
    opts.series.forEach(function (s) { s.values.forEach(function (v) { if (v != null) all.push(v); }); });
    var max = opts.max || niceMax(Math.max.apply(null, all.concat([1])));
    var n = opts.labels.length;
    var x = function (i) { return L + (n <= 1 ? (W - L - R) / 2 : i * (W - L - R) / (n - 1)); };
    var y = function (v) { return T + (H - T - B) * (1 - v / max); };
    var parts = [], defs = [];
    for (var g = 1; g <= 4; g++) {
      var gv = max * g / 4, gy = y(gv);
      parts.push('<line class="grid-line" x1="' + L + '" x2="' + (W - R) + '" y1="' + f1(gy) + '" y2="' + f1(gy) + '"/>');
      parts.push('<g class="axis"><text x="' + (L - 8) + '" y="' + f1(gy + 4) + '" text-anchor="end">' + Math.round(gv) + (opts.unit || '') + '</text></g>');
    }
    parts.push('<g class="axis"><text x="' + (L - 8) + '" y="' + f1(y(0) + 4) + '" text-anchor="end">0' + (opts.unit || '') + '</text></g>');
    parts.push('<line class="base-line" x1="' + L + '" x2="' + (W - R) + '" y1="' + f1(y(0)) + '" y2="' + f1(y(0)) + '"/>');
    var step = Math.max(1, Math.ceil(n / 7));
    opts.labels.forEach(function (lab, i) {
      if (i === n - 1 || (i % step === 0 && n - 1 - i >= step * .6)) parts.push('<g class="axis"><text x="' + f1(x(i)) + '" y="' + (H - 6) + '" text-anchor="middle">' + US.esc(lab) + '</text></g>');
    });
    var dots = [];
    opts.series.forEach(function (s, si) {
      var c = color(s.color || '--line');
      var gid = uid('a');
      defs.push('<linearGradient id="' + gid + '" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="' + c + '" stop-opacity=".32"/>' +
        '<stop offset=".7" stop-color="' + c + '" stop-opacity=".06"/><stop offset="1" stop-color="' + c + '" stop-opacity="0"/></linearGradient>');
      var segs = [], cur = [];
      s.values.forEach(function (v, i) {
        if (v == null) { if (cur.length) segs.push(cur); cur = []; } else cur.push([x(i), y(v)]);
      });
      if (cur.length) segs.push(cur);
      segs.forEach(function (pts) {
        var d = smooth(pts);
        if (s.area !== false && pts.length > 1) {
          parts.push('<path class="series-area" fill="url(#' + gid + ')" d="' + d + ' L' + f1(pts[pts.length - 1][0]) + ' ' + f1(y(0)) + ' L' + f1(pts[0][0]) + ' ' + f1(y(0)) + ' Z"/>');
        }
        parts.push('<path class="series-line reveal" stroke="' + c + '" d="' + d + '"/>');
        if (pts.length === 1) parts.push('<circle cx="' + f1(pts[0][0]) + '" cy="' + f1(pts[0][1]) + '" r="3.5" fill="' + c + '"/>');
      });
      dots.push('<circle class="hover-dot" data-s="' + si + '" r="4.5" cx="0" cy="0" fill="' + US.cssVar('--surface') + '" stroke="' + c + '" stroke-width="2.5"/>');
    });
    parts.push('<line class="guide" x1="0" x2="0" y1="' + T + '" y2="' + f1(y(0)) + '"/>');
    var hit = opts.labels.map(function (lab, i) {
      var w = n <= 1 ? (W - L - R) : (W - L - R) / (n - 1);
      return '<rect data-i="' + i + '" x="' + f1(x(i) - w / 2) + '" y="' + T + '" width="' + f1(w) + '" height="' + (H - T - B) + '" fill="transparent"/>';
    }).join('');
    el.classList.add('chart');
    el.innerHTML = '<svg viewBox="0 0 ' + W + ' ' + H + '" role="img" aria-label="' + US.esc(opts.label || 'Chart') + '"><defs>' + defs.join('') + '</defs>' +
      parts.join('') + dots.join('') + hit + '</svg>' +
      (opts.series.length > 1 || opts.legend ? '<div class="legend">' + opts.series.map(function (s) {
        return '<span><i style="background:' + color(s.color || '--line') + '"></i>' + US.esc(s.name) + '</span>';
      }).join('') + '</div>' : '');
    US.$$('.series-line', el).forEach(function (p) { p.style.setProperty('--len', Math.ceil(p.getTotalLength ? p.getTotalLength() : 2000)); });
    var guide = US.$('.guide', el), dotEls = US.$$('.hover-dot', el);
    US.$$('rect[data-i]', el).forEach(function (r) {
      r.addEventListener('mousemove', function (e) {
        var i = Number(r.dataset.i), gx = f1(x(i));
        guide.setAttribute('x1', gx); guide.setAttribute('x2', gx);
        dotEls.forEach(function (d) {
          var v = opts.series[Number(d.dataset.s)].values[i];
          d.classList.toggle('on', v != null);
          if (v != null) { d.setAttribute('cx', gx); d.setAttribute('cy', f1(y(v))); }
        });
        el.classList.add('hovering');
        showTip(e, '<strong>' + US.esc(opts.labels[i]) + '</strong>' + opts.series.map(function (s) {
          return '<span class="tip-row"><i style="background:' + color(s.color || '--line') + '"></i>' + US.esc(s.name) + '<b>' +
            (s.values[i] == null ? 'no data' : US.esc(String(s.values[i])) + (opts.unit || '')) + '</b></span>';
        }).join(''));
      });
      r.addEventListener('mouseleave', function () { el.classList.remove('hovering'); hideTip(); });
    });
  }

  /** Bar with rounded top corners only. */
  function barPath(x, y, w, h, r) {
    if (h <= 0) return '';
    r = Math.min(r, w / 2, h);
    return 'M' + f1(x) + ' ' + f1(y + h) + ' V' + f1(y + r) + ' Q' + f1(x) + ' ' + f1(y) + ' ' + f1(x + r) + ' ' + f1(y) +
      ' H' + f1(x + w - r) + ' Q' + f1(x + w) + ' ' + f1(y) + ' ' + f1(x + w) + ' ' + f1(y + r) + ' V' + f1(y + h) + ' Z';
  }

  /** Vertical bar chart. opts: {labels:[], values:[], colors:[] | color, unit, height} */
  function bars(el, opts) {
    var W = Math.max(280, Math.round(el.clientWidth || 640)), H = opts.height || 220, L = 36, R = 10, T = 14, B = 26;
    var max = opts.max || niceMax(Math.max.apply(null, opts.values.concat([1])));
    var n = opts.values.length, slot = (W - L - R) / Math.max(1, n), bw = Math.min(40, slot * .58);
    var parts = [], defs = {}, defList = [];
    for (var g = 1; g <= 4; g++) {
      var gv = max * g / 4, gy = T + (H - T - B) * (1 - g / 4);
      parts.push('<line class="grid-line" x1="' + L + '" x2="' + (W - R) + '" y1="' + f1(gy) + '" y2="' + f1(gy) + '"/>');
      parts.push('<g class="axis"><text x="' + (L - 8) + '" y="' + f1(gy + 4) + '" text-anchor="end">' + Math.round(gv) + '</text></g>');
    }
    parts.push('<g class="axis"><text x="' + (L - 8) + '" y="' + (H - B + 4) + '" text-anchor="end">0</text></g>');
    var step = Math.max(1, Math.ceil(n / 8));
    opts.values.forEach(function (v, i) {
      var h = (H - T - B) * v / max, bx = L + i * slot + (slot - bw) / 2;
      var c = color(Array.isArray(opts.colors) ? opts.colors[i] : (opts.color || '--line'));
      if (!defs[c]) {
        defs[c] = uid('b');
        defList.push('<linearGradient id="' + defs[c] + '" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="' + c + '"/>' +
          '<stop offset="1" stop-color="' + c + '" stop-opacity=".55"/></linearGradient>');
      }
      parts.push('<rect class="bar-track" x="' + f1(bx) + '" y="' + T + '" width="' + f1(bw) + '" height="' + (H - T - B) + '" rx="6"/>');
      if (h > 0) parts.push('<path class="bar" data-i="' + i + '" d="' + barPath(bx, H - B - h, bw, h, 6) + '" fill="url(#' + defs[c] + ')" style="animation-delay:' + (i * 30) + 'ms"/>');
      if (i % step === 0) parts.push('<g class="axis"><text x="' + f1(bx + bw / 2) + '" y="' + (H - 6) + '" text-anchor="middle">' + US.esc(opts.labels[i]) + '</text></g>');
    });
    parts.push('<line class="base-line" x1="' + L + '" x2="' + (W - R) + '" y1="' + (H - B) + '" y2="' + (H - B) + '"/>');
    var hit = opts.values.map(function (v, i) {
      return '<rect data-i="' + i + '" x="' + f1(L + i * slot) + '" y="' + T + '" width="' + f1(slot) + '" height="' + (H - T - B) + '" fill="transparent"/>';
    }).join('');
    el.classList.add('chart');
    el.innerHTML = '<svg viewBox="0 0 ' + W + ' ' + H + '" role="img" aria-label="' + US.esc(opts.label || 'Bar chart') + '"><defs>' + defList.join('') + '</defs>' + parts.join('') + hit + '</svg>';
    US.$$('rect[data-i]', el).forEach(function (r) {
      var i = Number(r.dataset.i), bar = US.$('.bar[data-i="' + i + '"]', el);
      r.addEventListener('mousemove', function (e) {
        if (bar) bar.classList.add('is-hover');
        showTip(e, '<strong>' + US.esc(opts.labels[i]) + '</strong>' + US.esc(String(opts.values[i])) + (opts.unit || ''));
      });
      r.addEventListener('mouseleave', function () { if (bar) bar.classList.remove('is-hover'); hideTip(); });
    });
  }

  /** Ring gauge for a 0-100 score. */
  function gauge(el, score, colorVar) {
    var r = 70, c = 2 * Math.PI * r, frac = Math.max(0, Math.min(100, score)) / 100;
    var col = color(colorVar || (score >= 80 ? '--go' : score >= 60 ? '--line' : score >= 40 ? '--amber' : '--red'));
    var gid = uid('g'), ticks = '';
    for (var i = 0; i < 40; i++) {
      var a = (i / 40) * 2 * Math.PI - Math.PI / 2, r1 = 84, r2 = i % 5 === 0 ? 89 : 87;
      ticks += '<line x1="' + f1(90 + r1 * Math.cos(a)) + '" y1="' + f1(90 + r1 * Math.sin(a)) + '" x2="' + f1(90 + r2 * Math.cos(a)) + '" y2="' + f1(90 + r2 * Math.sin(a)) + '"/>';
    }
    el.innerHTML = '<svg viewBox="0 0 180 180" aria-hidden="true"><defs>' +
      '<linearGradient id="' + gid + '" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="' + col + '"/>' +
      '<stop offset="1" stop-color="' + US.cssVar('--sky') + '"/></linearGradient></defs>' +
      '<g class="gauge-ticks">' + ticks + '</g>' +
      '<circle cx="90" cy="90" r="' + r + '" fill="none" stroke="' + US.cssVar('--grey-soft') + '" stroke-width="12"/>' +
      '<circle cx="90" cy="90" r="' + r + '" fill="none" stroke="' + col + '" stroke-opacity=".18" stroke-width="22" stroke-linecap="round" ' +
      'transform="rotate(-90 90 90)" style="stroke-dasharray:' + (c * frac).toFixed(1) + ' ' + c.toFixed(1) + '"/>' +
      '<circle cx="90" cy="90" r="' + r + '" fill="none" stroke="url(#' + gid + ')" stroke-width="12" stroke-linecap="round" ' +
      'transform="rotate(-90 90 90)" class="reveal gauge-arc" style="--len:' + c.toFixed(1) + ';stroke-dasharray:' + (c * frac).toFixed(1) + ' ' + c.toFixed(1) + '"/></svg>';
    el.classList.add('chart');
  }


  /** Tiny trend line for KPI tiles (returns SVG markup). Values come straight from the API. */
  function spark(values, colorVar) {
    var vals = (values || []).map(function (v) { return v == null ? null : Number(v); });
    var real = vals.filter(function (v) { return v != null; });
    if (real.length < 2) return '';
    var W = 120, H = 30, max = Math.max.apply(null, real), min = Math.min.apply(null, real), span = (max - min) || 1;
    var pts = [];
    vals.forEach(function (v, i) { if (v != null) pts.push([i * W / (vals.length - 1), H - 3 - (v - min) / span * (H - 6)]); });
    var c = color(colorVar || '--line'), id = uid('s'), d = smooth(pts);
    return '<svg class="kpi-spark" viewBox="0 0 ' + W + ' ' + H + '" preserveAspectRatio="none" aria-hidden="true"><defs><linearGradient id="' + id +
      '" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="' + c + '" stop-opacity=".35"/><stop offset="1" stop-color="' + c + '" stop-opacity="0"/></linearGradient></defs>' +
      '<path d="' + d + ' L' + W + ' ' + H + ' L0 ' + H + ' Z" fill="url(#' + id + ')"/>' +
      '<path d="' + d + '" fill="none" stroke="' + c + '" stroke-width="1.6" stroke-linecap="round" vector-effect="non-scaling-stroke"/></svg>';
  }

  /**
   * City map overview: an illustrative schematic of the live twin data (/api/twin):
   * zones (links to the digital twin), roads coloured by traffic level, incident pins and units.
   */
  function cityMap(el, data, opts) {
    opts = opts || {};
    var Wd = data.canvas.width, Hd = data.canvas.height, p = [];
    var zone = {};
    data.zones.forEach(function (z) { zone[z.zone.id] = z; });
    function center(z) { var g = z.zone.grid; return [g.x + g.w / 2, g.y + g.h / 2]; }
    var sev = { CRITICAL: '--red', HIGH: '--orange', MEDIUM: '--amber', LOW: '--line' };
    p.push('<svg viewBox="0 0 ' + Wd + ' ' + Hd + '" role="img" aria-label="' + US.esc(opts.label || 'City map overview') + '">');
    for (var gx = 0; gx <= Wd; gx += 4) p.push('<line class="cm-grid" x1="' + gx + '" y1="0" x2="' + gx + '" y2="' + Hd + '"/>');
    for (var gy = 0; gy <= Hd; gy += 4) p.push('<line class="cm-grid" x1="0" y1="' + gy + '" x2="' + Wd + '" y2="' + gy + '"/>');
    // zones with a deterministic, decorative block pattern
    data.zones.forEach(function (z) {
      var g = z.zone.grid, sd = z.zone.id * 9301 + 49297;
      function r() { sd = (sd * 9301 + 49297) % 233280; return sd / 233280; }
      var blds = '';
      for (var i = 0; i < 14; i++) {
        var bw = 1.4 + r() * 3.2, bh = 1.2 + r() * 2.6, bx = g.x + 1 + r() * (g.w - bw - 2), by = g.y + 5 + r() * (g.h - bh - 7);
        blds += '<rect class="cm-bld' + (r() < 0.25 ? ' lit' + (r() < 0.4 ? ' t2' : '') : '') + '" x="' + f1(bx) + '" y="' + f1(by) + '" width="' + f1(bw) + '" height="' + f1(bh) + '" rx=".3"/>';
      }
      p.push('<a href="' + US.url('/app/twin.html?zone=' + z.zone.id) + '" aria-label="' + US.esc(z.zone.name + ': health ' + z.health.score + ', ' + z.activeIncidents + ' active incidents. Open in the digital twin') + '">' +
        '<rect class="cm-zone" x="' + g.x + '" y="' + g.y + '" width="' + g.w + '" height="' + g.h + '" rx="1.6"/>' + blds + '</a>');
    });
    // roads
    var internal = {}, pairs = {};
    data.roads.forEach(function (rd) {
      var a = zone[rd.fromZoneId], b = zone[rd.toZoneId];
      if (!a || !b) return;
      var ca = center(a), cb = center(b), d;
      if (rd.fromZoneId === rd.toZoneId) {
        var k = internal[rd.fromZoneId] = (internal[rd.fromZoneId] || 0) + 1, yy = ca[1] + 4 + k * 2.2;
        d = 'M' + f1(ca[0] - 9) + ' ' + f1(yy) + ' L' + f1(ca[0] + 9) + ' ' + f1(yy);
      } else {
        var key = Math.min(rd.fromZoneId, rd.toZoneId) + '-' + Math.max(rd.fromZoneId, rd.toZoneId), n = pairs[key] = (pairs[key] || 0);
        pairs[key]++;
        var dx = cb[0] - ca[0], dy = cb[1] - ca[1], len = Math.hypot(dx, dy) || 1, off = n * 1.4;
        d = 'M' + f1(ca[0] - dy / len * off) + ' ' + f1(ca[1] + dx / len * off) + ' L' + f1(cb[0] - dy / len * off) + ' ' + f1(cb[1] + dx / len * off);
      }
      var c = US.levelColor(rd.status === 'CLOSED' ? 'CLOSED' : rd.trafficLevel), w = 0.45 + rd.lanes * 0.14;
      var tip = '<title>' + US.esc(rd.name + ': ' + (rd.status === 'CLOSED' ? 'closed' : US.label(rd.trafficLevel) + ', ' + Math.round(rd.congestionRatio * 100) + '% of capacity')) + '</title>';
      p.push('<path class="cm-road-base" d="' + d + '" stroke-width="' + f1(w + 1.1) + '"/>');
      if (rd.status === 'CLOSED') {
        p.push('<path class="cm-road" d="' + d + '" stroke="' + c + '" stroke-width="' + f1(w) + '" stroke-dasharray="1 1">' + tip + '</path>');
      } else {
        p.push('<path class="cm-road" d="' + d + '" stroke="' + c + '" color="' + c + '" stroke-width="' + f1(w) + '">' + tip + '</path>');
        p.push('<path class="cm-flow ' + rd.trafficLevel + '" d="' + d + '" stroke="#fff" stroke-opacity=".75" stroke-width="' + f1(w * 0.45) + '"/>');
      }
    });
    // units
    data.zones.forEach(function (z) {
      var g = z.zone.grid;
      data.resources.filter(function (r) { return r.locationZoneId === z.zone.id; }).forEach(function (r, k) {
        p.push('<circle class="cm-unit" cx="' + f1(g.x + g.w - 2 - (k % 6) * 1.9) + '" cy="' + f1(g.y + g.h - 1.8 - Math.floor(k / 6) * 1.9) + '" r=".75" fill="' + US.levelColor(r.status) + '"><title>' +
          US.esc(r.code + ' ' + r.name + ': ' + US.label(r.status)) + '</title></circle>');
      });
    });
    // incident pins
    data.zones.forEach(function (z) {
      var c = center(z);
      data.incidents.filter(function (i) { return i.zoneId === z.zone.id; }).forEach(function (i, k) {
        var ang = k * 2.39996 + 0.9, rad = 4.5 + (k % 3) * 1.8, x = c[0] + Math.cos(ang) * rad * 1.3, y = c[1] + Math.sin(ang) * rad * 0.7, col = US.cssVar(sev[i.severity] || '--line');
        p.push('<g class="cm-pin"><title>' + US.esc(i.referenceCode + ' ' + i.title + ' (' + US.label(i.severity) + ', ' + US.label(i.status) + ')') + '</title>' +
          (i.severity === 'CRITICAL' || i.severity === 'HIGH' ? '<circle class="cm-pulse" cx="' + f1(x) + '" cy="' + f1(y) + '" r="1.4" stroke="' + col + '"/>' : '') +
          '<path d="M' + f1(x) + ' ' + f1(y) + 'c-1.1-1.5-1.9-2.3-1.9-3.3a1.9 1.9 0 1 1 3.8 0c0 1-.8 1.8-1.9 3.3z" fill="' + col + '" stroke="#fff" stroke-width=".3"/>' +
          '<circle cx="' + f1(x) + '" cy="' + f1(y - 3.3) + '" r=".7" fill="#fff"/></g>');
      });
    });
    data.zones.forEach(function (z) {
      var g = z.zone.grid;
      p.push('<text class="cm-label" x="' + (g.x + 1.4) + '" y="' + (g.y + 3.4) + '" font-size="2.1">' + US.esc(z.zone.name) + '</text>');
    });
    p.push('</svg>');
    el.innerHTML = p.join('');
  }

  US.charts = { line: line, bars: bars, gauge: gauge, spark: spark, cityMap: cityMap };
})();
