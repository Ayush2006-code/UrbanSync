/* Digital twin: a read-only schematic of the city built from live data (/api/twin).
   Zones are blocks, roads are drawn like transit lines through zone "stations",
   and incidents, resources and alerts are overlaid. Viewing never changes data. */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function () {
    var content = US.$('#content');
    var layers = { health: true, traffic: true, incidents: true, resources: true, alerts: true };
    var filters = { severity: '', resourceStatus: '' };
    var data = null, selected = Number(US.params().get('zone')) || null;

    US.set(content, h`
      <div class="page-head">
        <h1>Digital twin<span class="sub" data-sub>Live operational state on a city schematic</span></h1>
        <div class="page-actions"><button type="button" class="btn" data-refresh>${US.raw(US.icon('refresh'))}Refresh</button></div>
      </div>
      <div class="kpis" data-summary style="margin-bottom:16px"></div>
      <div class="twin-layout">
        <div class="stack">
          <div class="panel panel-body">
            <div class="row" style="gap:18px">
              <fieldset class="layer-toggles" style="border:0;padding:0;margin:0"><legend class="label" style="margin-bottom:6px">Layers</legend>
                ${['health', 'traffic', 'incidents', 'resources', 'alerts'].map(function (l) {
                  return h`<label class="check"><input type="checkbox" data-layer="${l}" checked> ${US.label(l === 'health' ? 'zone health' : l)}</label>`;
                })}</fieldset>
              <span class="spacer"></span>
              ${US.field({ name: 'severity', label: 'Incidents', type: 'select', options: ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'], placeholder: 'All severities', required: true })}
              ${US.field({ name: 'resourceStatus', label: 'Resources', type: 'select', options: ['AVAILABLE', 'ASSIGNED', 'MAINTENANCE', 'OFFLINE'], placeholder: 'All statuses', required: true })}
            </div>
          </div>
          <div class="twin-stage"><div data-stage></div><div class="twin-notice" data-notice></div></div>
          <div class="panel panel-body"><div class="legend-grid">
            <span><i class="swatch" data-c="--go"></i>Free-flowing road</span><span><i class="swatch" data-c="--line"></i>Moderate traffic</span>
            <span><i class="swatch" data-c="--amber"></i>Heavy traffic</span><span><i class="swatch" data-c="--red"></i>Severe traffic</span>
            <span><i class="swatch" data-c="--text-3"></i>Closed road (dashed)</span><span><i class="swatch dot" data-c="--red"></i>Critical incident (pulsing)</span>
            <span><i class="swatch dot" data-c="--orange"></i>High / <i class="swatch dot" data-c="--amber" style="margin-left:4px"></i>medium incident</span>
            <span><i class="swatch" data-c="--go" style="width:8px;height:8px"></i>Resource available; blue assigned, amber maintenance</span>
          </div></div>
        </div>
        <aside class="panel" aria-live="polite"><div class="panel-head"><h2 data-zone-title>Zone details</h2></div><div class="panel-body" data-detail></div></aside>
      </div>`);
    US.$$('select', content).forEach(function (s) { s.required = false; });
    US.$$('[data-c]', content).forEach(function (s) { s.style.background = US.cssVar(s.dataset.c); });
    var stage = US.$('[data-stage]', content);

    async function load() {
      US.loading(stage, 8);
      try {
        data = await US.get('/twin');
        US.setTitle(data.cityName);
        US.$('[data-notice]', content).textContent = data.notice;
        renderSummary();
        draw();
        renderDetail();
      } catch (err) { US.errorBox(stage, err, load); }
    }

    function renderSummary() {
      var severe = data.roads.filter(function (r) { return r.trafficLevel === 'SEVERE'; }).length;
      var avail = data.resources.filter(function (r) { return r.status === 'AVAILABLE'; }).length;
      US.set(US.$('[data-summary]', content), h`
        <div class="kpi"><div class="kpi-label">City health</div><div class="kpi-value">${data.health.score}</div><div class="kpi-note">${data.health.grade}</div></div>
        <div class="kpi ${data.incidents.length ? 'is-amber' : 'is-go'}"><div class="kpi-label">Active incidents</div><div class="kpi-value">${data.incidents.length}</div><div class="kpi-note">${data.incidents.filter(function (i) { return i.severity === 'CRITICAL'; }).length} critical</div></div>
        <div class="kpi ${severe ? 'is-red' : 'is-go'}"><div class="kpi-label">Severe roads</div><div class="kpi-value">${severe}</div><div class="kpi-note">of ${data.roads.length} roads</div></div>
        <div class="kpi is-go"><div class="kpi-label">Units available</div><div class="kpi-value">${avail}</div><div class="kpi-note">of ${data.resources.length}</div></div>
        <div class="kpi is-violet"><div class="kpi-label">Active alerts</div><div class="kpi-value">${data.alerts.length}</div><div class="kpi-note">visible to you</div></div>`);
    }

    function zoneById(id) { return data.zones.find(function (z) { return z.zone.id === id; }); }
    function center(z) { return [z.zone.grid.x + z.zone.grid.w / 2, z.zone.grid.y + z.zone.grid.h / 2]; }
    function healthFill(score) { return US.cssVar(score >= 80 ? '--go' : score >= 60 ? '--line' : score >= 40 ? '--amber' : '--red'); }
    function sevColor(s) { return US.cssVar({ CRITICAL: '--red', HIGH: '--orange', MEDIUM: '--amber', LOW: '--text-3' }[s]); }

    /** Decorative, deterministic building footprints inside a zone (illustrative only). */
    function blocks(z) {
      var g = z.zone.grid, sd = z.zone.id * 7919 + 104729, out = '';
      function r() { sd = (sd * 9301 + 49297) % 233280; return sd / 233280; }
      for (var i = 0; i < 16; i++) {
        var bw = 1.4 + r() * 3.4, bh = 1.2 + r() * 2.8, bx = g.x + 1 + r() * (g.w - bw - 2), by = g.y + 7.5 + r() * (g.h - bh - 11);
        out += '<rect class="cm-bld' + (r() < 0.25 ? ' lit' + (r() < 0.4 ? ' t2' : '') : '') + '" x="' + bx.toFixed(2) + '" y="' + by.toFixed(2) + '" width="' + bw.toFixed(2) + '" height="' + bh.toFixed(2) + '" rx=".3"/>';
      }
      return out;
    }

    function draw() {
      var W = data.canvas.width, H = data.canvas.height, p = [];
      p.push('<svg viewBox="0 0 ' + W + ' ' + H + '" role="group" aria-label="City schematic. Select a zone for details.">');
      // zone blocks
      data.zones.forEach(function (z) {
        var g = z.zone.grid;
        var fill = layers.health ? healthFill(z.health.score) : US.cssVar('--text-3');
        p.push('<g class="twin-zone' + (selected === z.zone.id ? ' selected' : '') + '" tabindex="0" role="button" data-zone="' + z.zone.id +
          '" aria-pressed="' + (selected === z.zone.id) + '" aria-label="' + US.esc(z.zone.name + ', health ' + z.health.score + ', ' + z.activeIncidents + ' active incidents') + '">' +
          '<rect class="block" x="' + g.x + '" y="' + g.y + '" width="' + g.w + '" height="' + g.h + '" rx="1.8" fill="' + fill + '" fill-opacity="' + (layers.health ? 0.13 : 0.05) +
          '" stroke="' + US.cssVar('--border-strong') + '"/>' + blocks(z) + '</g>');
      });
      // roads
      if (layers.traffic) {
        var internalCount = {}, pairCount = {};
        data.roads.forEach(function (r) {
          var a = zoneById(r.fromZoneId), b = zoneById(r.toZoneId);
          if (!a || !b) return;
          var ca = center(a), cb = center(b), d;
          if (r.fromZoneId === r.toZoneId) {
            var k = internalCount[r.fromZoneId] = (internalCount[r.fromZoneId] || 0) + 1;
            var yy = ca[1] + 4 + k * 2.2;
            d = 'M' + (ca[0] - 9) + ' ' + yy + ' L' + (ca[0] + 9) + ' ' + yy;
          } else {
            var key = Math.min(r.fromZoneId, r.toZoneId) + '-' + Math.max(r.fromZoneId, r.toZoneId);
            var n = pairCount[key] = (pairCount[key] || 0);
            pairCount[key]++;
            var dx = cb[0] - ca[0], dy = cb[1] - ca[1], len = Math.hypot(dx, dy) || 1, off = n * 1.3;
            var ox = -dy / len * off, oy = dx / len * off;
            d = 'M' + (ca[0] + ox) + ' ' + (ca[1] + oy) + ' L' + (cb[0] + ox) + ' ' + (cb[1] + oy);
          }
          var w = 0.35 + r.lanes * 0.13, col = US.levelColor(r.trafficLevel);
          var label = r.name + ': ' + US.label(r.trafficLevel) + ', ' + Math.round(r.congestionRatio * 100) + '% of capacity';
          if (r.status === 'CLOSED') {
            p.push('<path class="twin-road" d="' + d + '" stroke="' + col + '" stroke-width="' + w + '" stroke-dasharray="1 1"><title>' + US.esc(r.name + ': closed') + '</title></path>');
          } else {
            p.push('<path class="twin-road" d="' + d + '" stroke="' + col + '" stroke-opacity=".35" stroke-width="' + (w + 0.6) + '"><title>' + US.esc(label) + '</title></path>');
            p.push('<path class="twin-road flow ' + r.trafficLevel + '" d="' + d + '" stroke="' + col + '" stroke-width="' + w + '"><title>' + US.esc(label) + '</title></path>');
          }
        });
      }
      // stations, labels, markers
      data.zones.forEach(function (z) {
        var g = z.zone.grid, c = center(z);
        p.push('<circle cx="' + c[0] + '" cy="' + c[1] + '" r="1.3" fill="' + US.cssVar('--surface') + '" stroke="' + US.cssVar('--text-2') + '" stroke-width=".45"/>');
        p.push('<text class="twin-label" x="' + (g.x + 1.6) + '" y="' + (g.y + 3.6) + '" font-size="2.3" paint-order="stroke" stroke="' + US.cssVar('--surface') + '" stroke-width=".6">' + US.esc(z.zone.name) + '</text>');
        if (layers.health) p.push('<text class="twin-sub" x="' + (g.x + 1.6) + '" y="' + (g.y + 6.4) + '" font-size="1.8" paint-order="stroke" stroke="' + US.cssVar('--surface') + '" stroke-width=".5">Health ' + z.health.score + ' (' + US.esc(z.health.grade) + ')</text>');

        if (layers.incidents) {
          data.incidents.filter(function (i) { return i.zoneId === z.zone.id && (!filters.severity || i.severity === filters.severity); })
            .forEach(function (i, k) {
              var ang = k * 2.39996 + 0.6, rad = 5 + (k % 3) * 1.6;
              var x = c[0] + Math.cos(ang) * rad * 1.3, y = c[1] + Math.sin(ang) * rad * 0.8, col = sevColor(i.severity);
              p.push('<g class="twin-incident"><title>' + US.esc(i.referenceCode + ' ' + i.title + ' (' + US.label(i.severity) + ', ' + US.label(i.status) + ')') + '</title>' +
                (i.severity === 'CRITICAL' || i.severity === 'HIGH' ? '<circle class="pulse" cx="' + x + '" cy="' + y + '" r="1.2" fill="' + col + '"/>' : '') +
                '<circle cx="' + x + '" cy="' + y + '" r="1.2" fill="' + col + '" stroke="' + US.cssVar('--surface') + '" stroke-width=".35"/></g>');
            });
        }
        if (layers.resources) {
          data.resources.filter(function (r) { return r.locationZoneId === z.zone.id && (!filters.resourceStatus || r.status === filters.resourceStatus); })
            .forEach(function (r, k) {
              var x = g.x + 1.6 + (k % 9) * 2.3, y = g.y + g.h - 2.6 - Math.floor(k / 9) * 2.3;
              p.push('<rect x="' + x + '" y="' + y + '" width="1.6" height="1.6" rx=".3" fill="' + US.levelColor(r.status) + '"><title>' +
                US.esc(r.code + ' ' + r.name + ': ' + US.label(r.status) + (r.currentIncidentRef ? ' at ' + r.currentIncidentRef : '')) + '</title></rect>');
            });
        }
        if (layers.alerts) {
          var n = data.alerts.filter(function (a) { return a.zoneId === z.zone.id; }).length;
          if (n) p.push('<g><title>' + n + ' active alert' + (n === 1 ? '' : 's') + '</title><circle cx="' + (g.x + g.w - 2.4) + '" cy="' + (g.y + g.h - 2.6) + '" r="1.7" fill="' + US.cssVar('--violet') + '"/>' +
            '<text x="' + (g.x + g.w - 2.4) + '" y="' + (g.y + g.h - 1.95) + '" font-size="1.9" text-anchor="middle" fill="#fff">' + n + '</text></g>');
        }
      });
      p.push('</svg>');
      stage.innerHTML = p.join('');
      // Clicks anywhere inside a zone block (including on its roads and markers) select that zone.
      var svg = stage.querySelector('svg');
      svg.addEventListener('click', function (e) {
        var pt = svg.createSVGPoint();
        pt.x = e.clientX; pt.y = e.clientY;
        var p2 = pt.matrixTransform(svg.getScreenCTM().inverse());
        var hit = data.zones.find(function (z) {
          var g = z.zone.grid;
          return p2.x >= g.x && p2.x <= g.x + g.w && p2.y >= g.y && p2.y <= g.y + g.h;
        });
        if (hit) select(hit.zone.id, false);
      });
      US.$$('[data-zone]', stage).forEach(function (el) {
        el.addEventListener('keydown', function (e) {
          if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); select(Number(el.dataset.zone), true); }
        });
      });
    }

    function select(zoneId, keepFocus) {
      selected = zoneId;
      draw();
      renderDetail();
      if (keepFocus) {
        var g = stage.querySelector('[data-zone="' + zoneId + '"]');
        if (g) g.focus();
      }
    }

    function renderDetail() {
      var el = US.$('[data-detail]', content), title = US.$('[data-zone-title]', content);
      var z = selected ? zoneById(selected) : null;
      if (!z) {
        title.textContent = 'Zone details';
        US.set(el, US.empty('Select a zone', 'Choose a zone on the map to see its health, roads, incidents and units.', 'map'));
        return;
      }
      title.textContent = z.zone.name;
      var roads = data.roads.filter(function (r) { return r.fromZoneId === z.zone.id || r.toZoneId === z.zone.id; });
      var incidents = data.incidents.filter(function (i) { return i.zoneId === z.zone.id; });
      var units = data.resources.filter(function (r) { return r.locationZoneId === z.zone.id; });
      var alerts = data.alerts.filter(function (a) { return a.zoneId === z.zone.id; });
      US.set(el, h`
        <div class="row" style="margin-bottom:10px">${US.badge('grade', z.health.grade, 'Health ' + z.health.score + ', ' + z.health.grade)} ${US.badge('traffic', z.worstTraffic, 'Worst traffic: ' + US.label(z.worstTraffic).toLowerCase())}</div>
        <dl class="dl" style="margin-bottom:14px"><dt>Type</dt><dd>${US.label(z.zone.zoneType)}</dd><dt>Population</dt><dd>${US.fmt.num(z.zone.population)}</dd>
          <dt>Critical facilities</dt><dd>${z.zone.criticalFacilities}</dd><dt>Drainage index</dt><dd>${z.zone.drainageIndex}/100</dd>
          <dt>Power backup</dt><dd>${z.zone.powerBackupIndex}/100</dd><dt>Open complaints</dt><dd>${z.openComplaints}</dd></dl>
        <div class="components" style="margin-bottom:14px">${z.health.components.map(function (c) {
          return h`<div class="component-row"><span class="name small">${c.label}</span><span class="score">${c.score}</span>
            <div class="meter"><span style="width:${c.score}%"></span></div></div>`;
        })}</div>
        <h3 style="margin:10px 0 6px">Incidents (${incidents.length})</h3>
        ${incidents.length ? US.raw('<ul class="list">' + incidents.map(function (i) {
          return US.str(h`<li style="padding:8px 0"><div class="grow"><a class="item-link" href="${US.url('/app/incidents.html?focus=' + i.id)}">${i.referenceCode} ${i.title}</a>
            <div class="meta">${US.label(i.status)}, ${i.activeAssignments} unit(s)</div></div>${US.badge('severity', i.severity)}</li>`);
        }).join('') + '</ul>') : US.raw('<p class="muted small">No active incidents.</p>')}
        <h3 style="margin:10px 0 6px">Roads (${roads.length})</h3>
        <ul class="list">${roads.map(function (r) {
          return h`<li style="padding:6px 0"><div class="grow small">${r.name}</div>${US.badge('traffic', r.trafficLevel, Math.round(r.congestionRatio * 100) + '%')}</li>`;
        })}</ul>
        <h3 style="margin:10px 0 6px">Units here (${units.length})</h3>
        <p class="small">${units.length ? units.map(function (u) { return u.code + ' (' + US.label(u.status).toLowerCase() + ')'; }).join(', ') : 'None'}</p>
        ${alerts.length ? h`<h3 style="margin:10px 0 6px">Alerts</h3>${alerts.map(function (a) { return h`<div class="small" style="margin-bottom:4px">${US.badge('alert', a.severity)} ${a.title}</div>`; })}` : ''}
        <p class="small muted" style="margin-top:12px">Zone health uses the same formula as the city score, applied to this zone's records.</p>`);
    }

    US.$$('[data-layer]', content).forEach(function (cb) {
      cb.addEventListener('change', function () { layers[cb.dataset.layer] = cb.checked; if (data) draw(); });
    });
    US.$('[name="severity"]', content).addEventListener('change', function (e) { filters.severity = e.target.value; if (data) draw(); });
    US.$('[name="resourceStatus"]', content).addEventListener('change', function (e) { filters.resourceStatus = e.target.value; if (data) draw(); });
    US.$('[data-refresh]', content).addEventListener('click', load);
    document.addEventListener('us:theme', function () { if (data) { draw(); } });
    await load();
  });
})();
