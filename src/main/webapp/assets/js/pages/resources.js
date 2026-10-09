/* Resource management: readiness, registry, status changes and transactional assign/release. */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function () {
    var content = US.$('#content');
    var ref = await US.reference();
    var E = ref.enums;
    var state = { q: (US.params().get('q') || '').slice(0, 100), type: '', status: '', zoneId: '' };

    US.set(content, h`
      <div class="page-head">
        <h1>Resources<span class="sub">Response units, their readiness and assignments</span></h1>
        <div class="page-actions">
          <button type="button" class="btn" data-export>${US.raw(US.icon('download'))}Export CSV</button>
          ${US.can('RESOURCE_MANAGE') ? h`<button type="button" class="btn btn-primary" data-new>${US.raw(US.icon('plus'))}Add resource</button>` : ''}
        </div>
      </div>
      <section class="panel" style="margin-bottom:16px"><div class="panel-head"><h2>Readiness</h2>
        <span class="hint">Readiness = available ÷ all units. Utilisation = assigned ÷ deployable units.</span></div>
        <div class="panel-body" data-readiness></div></section>
      <form class="toolbar" data-filters role="search">
        <div class="field search"><label for="q">Search</label><input class="input" id="q" name="q" placeholder="Code or name" maxlength="100" value="${state.q}"></div>
        ${US.field({ name: 'type', label: 'Type', type: 'select', options: E.resourceType, placeholder: 'All types', required: true })}
        ${US.field({ name: 'status', label: 'Status', type: 'select', options: E.resourceStatus, placeholder: 'Any status', required: true })}
        ${US.field({ name: 'zoneId', label: 'Home zone', type: 'select', options: US.zoneOptions(ref), placeholder: 'All zones', required: true })}
      </form>
      <div class="panel"><div data-table></div></div>`);
    US.$$('[data-filters] select', content).forEach(function (s) { s.required = false; });
    var tableEl = US.$('[data-table]', content);

    async function loadReadiness() {
      var el = US.$('[data-readiness]', content);
      await US.load(el, function () { return US.get('/resources/readiness'); }, function (r) {
        US.set(el, h`<div class="kpis" style="margin-bottom:14px">
            <div class="kpi ${r.readinessPct < r.targetPct ? 'is-red' : 'is-go'}"><div class="kpi-label">Overall readiness</div><div class="kpi-value">${r.readinessPct}%</div><div class="kpi-note">target ${r.targetPct}%</div></div>
            <div class="kpi"><div class="kpi-label">Available</div><div class="kpi-value">${r.available}</div><div class="kpi-note">of ${r.total} units</div></div>
            <div class="kpi"><div class="kpi-label">Assigned</div><div class="kpi-value">${r.assigned}</div><div class="kpi-note">utilisation ${r.utilisationPct}%</div></div>
            <div class="kpi is-amber"><div class="kpi-label">Maintenance</div><div class="kpi-value">${r.maintenance}</div><div class="kpi-note">${r.offline} offline</div></div></div>
          <div class="table-wrap"><table class="table"><thead><tr><th scope="col">Type</th><th scope="col">Available</th><th scope="col">Assigned</th>
            <th scope="col" class="hide-sm">Maintenance</th><th scope="col" class="hide-sm">Offline</th><th scope="col">Readiness</th></tr></thead><tbody>
            ${r.byType.map(function (t) {
              return h`<tr><td>${t.label}</td><td class="num">${t.available}/${t.total}</td><td class="num">${t.assigned}</td>
                <td class="num hide-sm">${t.maintenance}</td><td class="num hide-sm">${t.offline}</td>
                <td><div class="row" style="flex-wrap:nowrap"><div class="rank-bar" style="width:100px"><span style="width:${t.readinessPct}%;background:${US.cssVar(t.belowTarget ? '--red' : '--go')}"></span></div>
                <span class="num">${t.readinessPct}%</span>${t.belowTarget ? US.badge('priority', 'HIGH', 'Below target') : ''}</div></td></tr>`;
            })}</tbody></table></div>`);
      });
    }

    async function loadList() {
      US.loading(tableEl, 6);
      try {
        var rows = await US.get('/resources', state);
        US.table(tableEl, {
          rows: rows, emptyTitle: 'No resources match these filters', onRow: function (r) { openDetail(r.id); },
          columns: [
            { label: 'Code', className: 'ref', render: function (r) { return r.code; } },
            { label: 'Resource', render: function (r) { return h`<span class="title-cell">${r.name}<small>${r.resourceTypeLabel}, crew ${r.crewSize}</small></span>`; } },
            { label: 'Status', render: function (r) { return US.badge('resourceStatus', r.status); } },
            { label: 'Home zone', className: 'hide-sm', render: function (r) { return r.homeZoneName; } },
            { label: 'Current incident', render: function (r) { return r.currentIncidentRef ? h`<a href="${US.url('/app/incidents.html?focus=' + r.currentIncidentId)}">${r.currentIncidentRef}</a>` : '—'; } },
            { label: 'Last maintenance', className: 'hide-sm', render: function (r) { return US.fmt.date(r.lastMaintenanceAt); } }
          ]
        });
      } catch (err) { US.errorBox(tableEl, err, loadList); }
    }

    async function openDetail(id) {
      var modal = US.modal({ title: 'Resource', wide: true, body: '' });
      async function refresh() {
        US.loading(modal.body, 5);
        try { render(await US.get('/resources/' + id)); } catch (err) { US.errorBox(modal.body, err, refresh); }
      }
      async function render(d) {
        var r = d.resource, admin = US.can('RESOURCE_ASSIGN');
        modal.el.querySelector('h2').textContent = r.code + ' ' + r.name;
        var incidents = [];
        if (admin && r.status === 'AVAILABLE') {
          try { incidents = (await US.get('/incidents', { scope: 'active', size: 100, sort: 'severity' })).items; } catch (e) { incidents = []; }
        }
        US.set(modal.body, h`
          <div class="row" style="margin-bottom:12px">${US.badge('resourceStatus', r.status)} <span class="muted small">${r.resourceTypeLabel}, home zone ${r.homeZoneName}</span>
            <span class="spacer"></span>${US.can('RESOURCE_MANAGE') ? US.raw('<button type="button" class="btn btn-sm" data-edit>Edit details</button>') : ''}</div>
          <div class="grid grid-2">
            <div class="stack">
              <dl class="dl"><dt>Crew</dt><dd>${r.crewSize}</dd><dt>Last maintenance</dt><dd>${US.fmt.date(r.lastMaintenanceAt)}</dd>
                <dt>Notes</dt><dd>${r.notes || '—'}</dd><dt>Current incident</dt><dd>${r.currentIncidentRef || '—'}</dd></dl>
              ${admin && r.status === 'ASSIGNED' ? h`<form class="panel panel-body stack" data-release novalidate><h3>Release from ${r.currentIncidentRef}</h3>
                <div class="form-error" role="alert" hidden></div>${US.field({ name: 'note', label: 'Release note', maxlength: 255 })}
                <div><button class="btn btn-primary btn-sm" type="submit">Release resource</button></div></form>` : ''}
              ${admin && r.status === 'AVAILABLE' ? h`<form class="panel panel-body stack" data-assign novalidate><h3>Assign to an incident</h3>
                <div class="form-error" role="alert" hidden></div>
                ${US.field({ name: 'incidentId', label: 'Active incident', type: 'select', required: true, placeholder: '', number: true,
                  options: incidents.map(function (i) { return { value: i.id, label: i.referenceCode + ' ' + i.title + ' (' + US.label(i.severity) + ', ' + i.zoneName + ')' }; }) })}
                <div><button class="btn btn-primary btn-sm" type="submit">Assign</button></div></form>` : ''}
              ${US.can('RESOURCE_MANAGE') && r.status !== 'ASSIGNED' ? h`<form class="panel panel-body stack" data-status novalidate><h3>Availability</h3>
                <div class="form-error" role="alert" hidden></div>
                ${US.field({ name: 'status', label: 'Status', type: 'select', options: ['AVAILABLE', 'MAINTENANCE', 'OFFLINE'], value: r.status, required: true })}
                ${US.field({ name: 'note', label: 'Note', maxlength: 255 })}
                <div><button class="btn btn-sm" type="submit">Save status</button></div></form>` : ''}
              ${admin ? '' : US.raw('<p class="small muted">Only administrators can assign or change resources.</p>')}
            </div>
            <section><h3 style="margin-bottom:8px">Assignment history</h3><div class="panel" data-history></div></section>
          </div>`);
        US.table(US.$('[data-history]', modal.body), { rows: d.assignments, emptyTitle: 'Never assigned', columns: [
          { label: 'Incident', render: function (a) { return h`<span class="title-cell">${a.incidentRef}<small>${a.incidentTitle}</small></span>`; } },
          { label: 'Assigned', render: function (a) { return US.fmt.dateTime(a.assignedAt); } },
          { label: 'Released', render: function (a) { return a.releasedAt ? US.fmt.dateTime(a.releasedAt) : US.badge('resourceStatus', 'ASSIGNED', 'Active'); } }] });
        bind('[data-release]', function (data) { return US.post('/resources/' + r.id + '/release', data); }, 'Resource released');
        bind('[data-assign]', function (data) { return US.post('/resources/' + r.id + '/assign', data); }, 'Resource assigned');
        bind('[data-status]', function (data) { return US.post('/resources/' + r.id + '/status', data); }, 'Status saved');
        var edit = US.$('[data-edit]', modal.body);
        if (edit) edit.addEventListener('click', function () { openForm(r, function () { refresh(); loadList(); }); });
      }
      function bind(sel, fn, msg) {
        var f = US.$(sel, modal.body);
        if (!f) return;
        f.addEventListener('submit', async function (e) {
          e.preventDefault();
          var res = await US.submit(f, f.querySelector('button'), fn, msg);
          if (res) { refresh(); loadList(); loadReadiness(); }
        });
      }
      await refresh();
    }

    function openForm(existing, onSaved) {
      var x = existing || {};
      US.modal({
        title: existing ? 'Edit ' + x.code : 'Add resource',
        body: h`<form novalidate data-form><div class="form-error" role="alert" hidden></div><div class="form-grid">
          ${US.field({ name: 'code', label: 'Code', required: true, maxlength: 16, value: x.code, help: 'e.g. AMB-07' })}
          ${US.field({ name: 'name', label: 'Name', required: true, maxlength: 120, value: x.name })}
          ${US.field({ name: 'resourceType', label: 'Type', type: 'select', options: E.resourceType, required: true, value: x.resourceType, placeholder: '' })}
          ${US.field({ name: 'homeZoneId', label: 'Home zone', type: 'select', options: US.zoneOptions(ref), required: true, value: x.homeZoneId, placeholder: '', number: true })}
          ${US.field({ name: 'crewSize', label: 'Crew size', type: 'number', min: 1, max: 20, required: true, value: x.crewSize || 2 })}
          ${US.field({ name: 'notes', label: 'Notes', maxlength: 255, value: x.notes })}
        </div></form>`,
        actions: [{ label: 'Cancel', close: true }, { label: existing ? 'Save changes' : 'Add resource', kind: 'primary', onClick: async function (m, btn) {
          var form = US.$('[data-form]', m.body);
          var r = await US.submit(form, btn, function (data) {
            return existing ? US.put('/resources/' + x.id, data) : US.post('/resources', data);
          }, existing ? 'Resource updated' : 'Resource added');
          if (r) { m.close(); onSaved(r); loadReadiness(); }
        } }]
      });
    }

    var filters = US.$('[data-filters]', content);
    filters.addEventListener('submit', function (e) { e.preventDefault(); });
    US.$('#q', filters).addEventListener('input', US.debounce(function (e) { state.q = e.target.value.trim(); loadList(); }, 350));
    ['type', 'status', 'zoneId'].forEach(function (n) {
      US.$('[name="' + n + '"]', filters).addEventListener('change', function (e) { state[n] = e.target.value; loadList(); });
    });
    US.$('[data-export]', content).addEventListener('click', function () { US.download('/reports/resources.csv', state).catch(US.fail); });
    var newBtn = US.$('[data-new]', content);
    if (newBtn) newBtn.addEventListener('click', function () { openForm(null, function (r) { loadList(); openDetail(r.id); }); });
    loadReadiness();
    await loadList();
  });
})();
