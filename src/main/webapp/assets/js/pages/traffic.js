/* Traffic management: road conditions, filters, trends, traffic updates and road records. */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function () {
    var content = US.$('#content');
    var ref = await US.reference();
    var E = ref.enums;
    var state = { q: (US.params().get('q') || '').slice(0, 100), zoneId: '', status: '', level: '' };

    US.set(content, h`
      <div class="page-head">
        <h1>Traffic<span class="sub">Volume against capacity for every monitored road</span></h1>
        <div class="page-actions">
          <button type="button" class="btn" data-export>${US.raw(US.icon('download'))}Export CSV</button>
          ${US.can('ROAD_MANAGE') ? h`<button type="button" class="btn btn-primary" data-new>${US.raw(US.icon('plus'))}Add road</button>` : ''}
        </div>
      </div>
      <div class="kpis" data-kpis style="margin-bottom:16px"></div>
      <div class="grid grid-3" style="margin-bottom:16px">
        <section class="panel span-2"><div class="panel-head"><h2>City congestion trend</h2><span class="hint">Daily average of all open roads, % of capacity</span></div>
          <div class="panel-body"><div data-trend></div></div></section>
        <section class="panel"><div class="panel-head"><h2>Congestion by road</h2><span class="hint">Most loaded roads in view</span></div>
          <div class="panel-body"><div class="hbars" data-top></div>
            <details class="levels"><summary>How levels are defined</summary><dl class="dl" style="margin-top:10px">
            <dt>${US.badge('traffic', 'FREE')}</dt><dd>below 50% of capacity</dd>
            <dt>${US.badge('traffic', 'MODERATE')}</dt><dd>50% to 70%</dd>
            <dt>${US.badge('traffic', 'HEAVY')}</dt><dd>70% to 85%</dd>
            <dt>${US.badge('traffic', 'SEVERE')}</dt><dd>85% and above</dd>
            <dt>${US.badge('traffic', 'CLOSED')}</dt><dd>road closed</dd></dl>
            <p class="small muted" style="margin-top:10px">Capacity is the design capacity; restricted roads count at 60% of it.</p></details></div></section>
      </div>
      <form class="toolbar" data-filters role="search">
        <div class="field search"><label for="q">Search</label><input class="input" id="q" name="q" placeholder="Road name or code" maxlength="100" value="${state.q}"></div>
        ${US.field({ name: 'zoneId', label: 'Zone', type: 'select', options: US.zoneOptions(ref), placeholder: 'All zones', required: true })}
        ${US.field({ name: 'status', label: 'Road status', type: 'select', options: E.roadStatus, placeholder: 'Any status', required: true })}
        ${US.field({ name: 'level', label: 'Traffic level', type: 'select', options: E.trafficLevel, placeholder: 'Any level', required: true })}
      </form>
      <div class="panel"><div data-table></div></div>`);
    US.$$('[data-filters] select', content).forEach(function (s) { s.required = false; });
    var tableEl = US.$('[data-table]', content);

    async function loadTrend() {
      var el = US.$('[data-trend]', content);
      await US.load(el, function () { return US.get('/traffic/trend', { days: 14 }); }, function (t) {
        US.charts.line(el, { labels: t.map(function (p) { return US.fmt.day(p.date); }), unit: '%', max: 100, legend: true,
          label: 'Average congestion per day', series: [{ name: 'Average congestion', color: '--line', values: t.map(function (p) { return p.value; }) }] });
      });
    }

    async function loadRoads() {
      US.loading(tableEl, 6);
      try {
        var r = await US.get('/traffic/roads', state);
        var s = r.summary;
        US.set(US.$('[data-kpis]', content), h`
          <div class="kpi"><div class="kpi-label">Average congestion</div><div class="kpi-value">${Math.round(s.averageRatio * 100)}%</div><div class="kpi-note">${s.roads} roads in view</div></div>
          ${['FREE', 'MODERATE', 'HEAVY', 'SEVERE', 'CLOSED'].map(function (l) {
            var cls = { FREE: 'is-go', MODERATE: '', HEAVY: 'is-amber', SEVERE: 'is-red', CLOSED: '' }[l];
            return h`<div class="kpi ${cls}"><div class="kpi-label">${US.label(l)}</div><div class="kpi-value">${s.byLevel[l]}</div><div class="kpi-note">roads</div></div>`;
          })}`);
        var top = r.items.filter(function (x) { return x.status !== 'CLOSED'; })
          .sort(function (a, b) { return b.congestionRatio - a.congestionRatio; }).slice(0, 6);
        US.set(US.$('[data-top]', content), top.length ? h`${top.map(function (x) {
          var pct = Math.round(x.congestionRatio * 100);
          return h`<div class="hbar"><span class="hbar-name">${x.name}</span><span class="hbar-val num">${pct}%</span>
            <div class="meter"><span style="width:${Math.min(100, pct)}%;background:linear-gradient(90deg, ${US.levelColor(x.trafficLevel)}, ${US.cssVar('--sky')})"></span></div></div>`;
        })}` : US.empty('No open roads in view', 'Change the filters to see road load.', 'traffic'));
        US.table(tableEl, {
          rows: r.items, emptyTitle: 'No roads match these filters', onRow: function (road) { openDetail(road.id); },
          columns: [
            { label: 'Code', className: 'ref', render: function (x) { return x.code; } },
            { label: 'Road', render: function (x) { return h`<span class="title-cell">${x.name}<small>${x.fromZoneId === x.toZoneId ? x.fromZoneName : x.fromZoneName + ' to ' + x.toZoneName}</small></span>`; } },
            { label: 'Volume / capacity', className: 'num', render: function (x) { return US.fmt.num(x.currentVolumeVph) + ' / ' + US.fmt.num(x.capacityVph); } },
            { label: 'Load', render: function (x) {
              var pct = Math.round(x.congestionRatio * 100);
              return h`<div class="row" style="flex-wrap:nowrap"><div class="rank-bar" style="width:90px"><span style="width:${Math.min(100, pct)}%;background:${US.levelColor(x.trafficLevel)}"></span></div><span class="num">${pct}%</span></div>`;
            } },
            { label: 'Level', render: function (x) { return US.badge('traffic', x.trafficLevel); } },
            { label: 'Speed', className: 'num hide-sm', render: function (x) { return Math.round(x.avgSpeedKmph) + ' / ' + x.speedLimitKmph + ' km/h'; } },
            { label: 'Status', render: function (x) { return US.badge('roadStatus', x.status); } },
            { label: 'Updated', className: 'hide-sm', render: function (x) { return US.fmt.ago(x.updatedAt); } }
          ]
        });
      } catch (err) { US.errorBox(tableEl, err, loadRoads); }
    }

    async function openDetail(id) {
      var modal = US.modal({ title: 'Road', wide: true, body: '' });
      async function refresh() {
        US.loading(modal.body, 6);
        try { render(await US.get('/traffic/roads/' + id)); } catch (err) { US.errorBox(modal.body, err, refresh); }
      }
      function render(d) {
        var r = d.road;
        modal.el.querySelector('h2').textContent = r.code + ' ' + r.name;
        US.set(modal.body, h`
          <div class="row" style="margin-bottom:12px">${US.badge('traffic', r.trafficLevel)} ${US.badge('roadStatus', r.status)}
            <span class="muted small">${r.statusReason || ''}</span><span class="spacer"></span>
            ${US.can('ROAD_MANAGE') ? US.raw('<button type="button" class="btn btn-sm" data-edit>Edit road</button>') : ''}</div>
          <div class="grid grid-2">
            <div class="stack">
              <dl class="dl"><dt>Type</dt><dd>${US.label(r.roadType)}, ${r.lanes} lanes</dd>
                <dt>Connects</dt><dd>${r.fromZoneName}${r.toZoneId !== r.fromZoneId ? ' and ' + r.toZoneName : ' (internal road)'}</dd>
                <dt>Capacity</dt><dd>${US.fmt.num(r.capacityVph)} vehicles/hour</dd>
                <dt>Current volume</dt><dd>${US.fmt.num(r.currentVolumeVph)} vehicles/hour (${Math.round(r.congestionRatio * 100)}%)</dd>
                <dt>Average speed</dt><dd>${r.avgSpeedKmph} km/h (limit ${r.speedLimitKmph})</dd></dl>
              <div><h3 style="margin-bottom:6px">Last 14 days</h3><div data-road-trend></div></div>
            </div>
            <div class="stack">
              ${US.can('TRAFFIC_UPDATE') ? h`<form class="panel panel-body stack" data-update novalidate>
                <h3>Record traffic update</h3><div class="form-error" role="alert" hidden></div>
                <div class="form-grid">
                  ${US.field({ name: 'volumeVph', label: 'Volume (vehicles/hour)', type: 'number', min: 0, max: 50000, value: r.currentVolumeVph, required: true })}
                  ${US.field({ name: 'avgSpeedKmph', label: 'Average speed (km/h)', type: 'number', min: 0, max: 200, step: 0.1, value: r.avgSpeedKmph, required: true })}
                  ${US.field({ name: 'status', label: 'Road status', type: 'select', options: E.roadStatus, value: r.status, required: true })}
                  ${US.field({ name: 'statusReason', label: 'Reason (required unless open)', maxlength: 255, value: r.statusReason })}
                  ${US.field({ name: 'note', label: 'Note', maxlength: 255, full: true })}
                </div>
                <p class="small muted">Closing a road raises a public alert; crossing the congestion threshold raises a staff alert.</p>
                <div><button class="btn btn-primary btn-sm" type="submit">Save update</button></div></form>` : ''}
              <section><h3 style="margin-bottom:8px">Recent readings</h3><div class="panel" data-readings></div></section>
            </div>
          </div>`);
        US.charts.line(US.$('[data-road-trend]', modal.body), { labels: d.trend.map(function (p) { return US.fmt.day(p.date); }),
          unit: '%', label: 'Daily congestion for this road', series: [{ name: 'Congestion', color: '--line', values: d.trend.map(function (p) { return p.value; }) }], height: 180 });
        US.table(US.$('[data-readings]', modal.body), { rows: d.readings.slice(0, 12), emptyTitle: 'No readings yet', columns: [
          { label: 'Time', render: function (x) { return US.fmt.dateTime(x.recordedAt); } },
          { label: 'Volume', className: 'num', render: function (x) { return US.fmt.num(x.volumeVph); } },
          { label: 'Speed', className: 'num', render: function (x) { return x.avgSpeedKmph; } },
          { label: 'Status', render: function (x) { return US.badge('roadStatus', x.roadStatus); } },
          { label: 'By', className: 'hide-sm', render: function (x) { return x.recordedByName || x.note || 'Sensor'; } }] });
        var form = US.$('[data-update]', modal.body);
        if (form) form.addEventListener('submit', async function (e) {
          e.preventDefault();
          var res = await US.submit(form, form.querySelector('button'), function (data) {
            return US.post('/traffic/roads/' + r.id + '/update', data);
          }, 'Traffic update saved');
          if (res) { refresh(); loadRoads(); loadTrend(); US.refreshUnread(); }
        });
        var edit = US.$('[data-edit]', modal.body);
        if (edit) edit.addEventListener('click', function () { openRoadForm(r, function () { refresh(); loadRoads(); }); });
      }
      await refresh();
    }

    function openRoadForm(existing, onSaved) {
      var x = existing || {};
      US.modal({
        title: existing ? 'Edit ' + x.code : 'Add road',
        body: h`<form novalidate data-form><div class="form-error" role="alert" hidden></div><div class="form-grid">
          ${US.field({ name: 'code', label: 'Code', required: true, maxlength: 16, value: x.code, help: 'Upper-case letters, digits and dashes, e.g. R17' })}
          ${US.field({ name: 'name', label: 'Name', required: true, maxlength: 120, value: x.name })}
          ${US.field({ name: 'roadType', label: 'Type', type: 'select', options: E.roadType, required: true, value: x.roadType, placeholder: '' })}
          ${US.field({ name: 'lanes', label: 'Lanes', type: 'number', min: 1, max: 12, required: true, value: x.lanes || 2 })}
          ${US.field({ name: 'fromZoneId', label: 'From zone', type: 'select', options: US.zoneOptions(ref), required: true, value: x.fromZoneId, placeholder: '', number: true })}
          ${US.field({ name: 'toZoneId', label: 'To zone (same zone for an internal road)', type: 'select', options: US.zoneOptions(ref), required: true, value: x.toZoneId, placeholder: '', number: true })}
          ${US.field({ name: 'capacityVph', label: 'Capacity (vehicles/hour)', type: 'number', min: 100, max: 20000, required: true, value: x.capacityVph || 1200 })}
          ${US.field({ name: 'speedLimitKmph', label: 'Speed limit (km/h)', type: 'number', min: 10, max: 140, required: true, value: x.speedLimitKmph || 40 })}
        </div></form>`,
        actions: [{ label: 'Cancel', close: true }, { label: existing ? 'Save changes' : 'Add road', kind: 'primary', onClick: async function (m, btn) {
          var form = US.$('[data-form]', m.body);
          var r = await US.submit(form, btn, function (data) {
            return existing ? US.put('/traffic/roads/' + x.id, data) : US.post('/traffic/roads', data);
          }, existing ? 'Road updated' : 'Road added');
          if (r) { m.close(); US.state.reference = null; ref = await US.reference(); onSaved(r); }
        } }]
      });
    }

    var filters = US.$('[data-filters]', content);
    filters.addEventListener('submit', function (e) { e.preventDefault(); });
    US.$('#q', filters).addEventListener('input', US.debounce(function (e) { state.q = e.target.value.trim(); loadRoads(); }, 350));
    ['zoneId', 'status', 'level'].forEach(function (n) {
      US.$('[name="' + n + '"]', filters).addEventListener('change', function (e) { state[n] = e.target.value; loadRoads(); });
    });
    US.$('[data-export]', content).addEventListener('click', function () { US.download('/reports/roads.csv', state).catch(US.fail); });
    var newBtn = US.$('[data-new]', content);
    if (newBtn) newBtn.addEventListener('click', function () { openRoadForm(null, function (r) { loadRoads(); openDetail(r.id); }); });
    loadTrend();
    await loadRoads();
  });
})();
