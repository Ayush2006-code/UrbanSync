/* Incident management: list/search/filter/sort, PriorityQueue dispatch view, CRUD, status,
   priority, resource assignment and history. All actions call the real API. */
(function () {
  'use strict';
  var US = window.US, h = US.html;
  var CATEGORY_STYLE = { FIRE: ['fire', '--red'], MEDICAL: ['medical', '--red'], ACCIDENT: ['traffic', '--orange'], CRIME: ['shield', '--violet'],
    FLOOD: ['drop', '--sky'], POWER: ['bolt', '--amber'], WATER: ['drop', '--line'], INFRASTRUCTURE: ['settings', '--text-3'], OTHER: ['info', '--text-3'] };
  /** Category label with a matching icon (visual only). */
  function catChip(cat) {
    var st = CATEGORY_STYLE[cat] || CATEGORY_STYLE.OTHER;
    return h`<span class="cat-chip" style="--c:var(${st[1]})">${US.raw(US.icon(st[0]))}${US.label(cat)}</span>`;
  }

  US.page(async function () {
    var content = US.$('#content');
    var ref = await US.reference();
    var E = ref.enums;
    var state = { q: (US.params().get('q') || '').slice(0, 100), scope: 'active', status: '', severity: '', category: '', zoneId: '', page: 1, sort: { key: 'createdAt', asc: false } };
    var tab = US.params().get('tab') === 'queue' ? 'queue' : 'list';

    US.set(content, h`
      <div class="page-head">
        <h1>Incidents<span class="sub">Report, prioritise and dispatch city incidents</span></h1>
        <div class="page-actions">
          <button type="button" class="btn" data-export>${US.raw(US.icon('download'))}Export CSV</button>
          ${US.can('INCIDENT_CREATE') ? h`<button type="button" class="btn btn-primary" data-new>${US.raw(US.icon('plus'))}Report incident</button>` : ''}
        </div>
      </div>
      <div class="tabs" role="tablist">
        <button type="button" role="tab" data-tab="list" aria-selected="${tab === 'list' ? 'true' : 'false'}">All incidents</button>
        <button type="button" role="tab" data-tab="queue" aria-selected="${tab === 'queue' ? 'true' : 'false'}">Dispatch queue</button>
      </div>
      <section data-panel="list" ${tab === 'list' ? '' : US.raw('hidden')}>
        <form class="toolbar" data-filters role="search">
          <div class="field search"><label for="q">Search</label><input class="input" id="q" name="q" placeholder="Title, reference or location" maxlength="100" value="${state.q}"></div>
          <div class="field"><span class="label" id="scope-l">Show</span>
            <div class="segmented" role="group" aria-labelledby="scope-l">
              <button type="button" data-scope="active" aria-pressed="true">Active</button>
              <button type="button" data-scope="closed" aria-pressed="false">Closed</button>
              <button type="button" data-scope="all" aria-pressed="false">All</button></div></div>
          ${US.field({ name: 'status', label: 'Status', type: 'select', options: E.incidentStatus, placeholder: 'Any status', required: true })}
          ${US.field({ name: 'severity', label: 'Severity', type: 'select', options: E.severity, placeholder: 'Any severity', required: true })}
          ${US.field({ name: 'category', label: 'Category', type: 'select', options: E.incidentCategory, placeholder: 'Any category', required: true })}
          ${US.field({ name: 'zoneId', label: 'Zone', type: 'select', options: US.zoneOptions(ref), placeholder: 'All zones', required: true })}
        </form>
        <div class="panel"><div data-table></div><div data-pager></div></div>
      </section>
      <section data-panel="queue" ${tab === 'queue' ? '' : US.raw('hidden')}></section>`);
    // filter selects are optional even though rendered with required:true (to hide the "(optional)" hint)
    US.$$('[data-filters] select', content).forEach(function (s) { s.required = false; });

    var tableEl = US.$('[data-table]', content), pagerEl = US.$('[data-pager]', content);

    async function loadList() {
      US.loading(tableEl, 6);
      try {
        var r = await US.get('/incidents', { q: state.q, scope: state.scope, status: state.status, severity: state.severity,
          category: state.category, zoneId: state.zoneId, page: state.page, size: 15, sort: state.sort.key, dir: state.sort.asc ? 'asc' : 'desc' });
        US.table(tableEl, {
          rows: r.items,
          emptyTitle: 'No incidents match these filters', emptyText: 'Change the filters or report a new incident.',
          sort: state.sort,
          onSort: function (key) { state.sort = { key: key, asc: state.sort.key === key ? !state.sort.asc : false }; loadList(); },
          onRow: function (row) { openDetail(row.id); },
          columns: [
            { label: 'Ref', sort: 'reference', className: 'ref', render: function (i) { return i.referenceCode; } },
            { label: 'Incident', sort: 'title', render: function (i) { return h`<span class="title-cell">${i.title}<small>${i.zoneName}${i.roadName ? ', ' + i.roadName : ''}</small></span>`; } },
            { label: 'Category', className: 'hide-sm', render: function (i) { return catChip(i.category); } },
            { label: 'Severity', sort: 'severity', render: function (i) { return US.badge('severity', i.severity); } },
            { label: 'Urgency', sort: 'urgency', className: 'num hide-sm', render: function (i) { return i.urgency + '/5'; } },
            { label: 'Status', sort: 'status', render: function (i) { return US.badge('incidentStatus', i.status); } },
            { label: 'Units', className: 'num hide-sm', render: function (i) { return i.activeAssignments; } },
            { label: 'Reported', sort: 'createdAt', className: 'hide-sm', render: function (i) { return US.fmt.ago(i.createdAt); } }
          ]
        });
        US.pager(pagerEl, r, function (p) { state.page = p; loadList(); });
      } catch (err) {
        US.errorBox(tableEl, err, loadList);
      }
    }

    async function loadQueue() {
      var el = US.$('[data-panel="queue"]', content);
      await US.load(el, function () { return US.get('/incidents/queue'); }, function (q) {
        US.set(el, h`<div class="grid grid-3">
          <section class="panel span-2"><div class="panel-head"><h2>Awaiting dispatch</h2><span class="hint">Order produced by the PriorityQueue</span></div>
            <div class="panel-body flush" data-q></div></section>
          <section class="panel"><div class="panel-head"><h2>Priority rules</h2></div>
            <div class="panel-body"><ol class="recs">${q.rules.map(function (r) { return h`<li>${r}</li>`; })}</ol>
            <p class="small muted" style="margin-top:12px">Rules are applied in order; the first difference decides. Assigning the first resource moves an incident out of this queue.</p>
            ${q.next ? h`<div class="notice" style="margin-top:8px"><strong>Next to dispatch:</strong> ${q.next.referenceCode}, ${q.next.title}</div>` : ''}</div></section>
        </div>
        <section class="panel" style="margin-top:16px"><div class="panel-head"><h2>All active incidents by priority</h2></div><div class="panel-body flush" data-a></div></section>`);
        var cols = [
          { label: '#', className: 'num', render: function (e) { return e.position; } },
          { label: 'Incident', render: function (e) { return h`<span class="title-cell">${e.incident.referenceCode} ${e.incident.title}<small>${e.reason}</small></span>`; } },
          { label: 'Severity', render: function (e) { return US.badge('severity', e.incident.severity); } },
          { label: 'Status', render: function (e) { return US.badge('incidentStatus', e.incident.status); } },
          { label: 'Zone', className: 'hide-sm', render: function (e) { return e.incident.zoneName; } }
        ];
        US.table(US.$('[data-q]', el), { rows: q.awaitingDispatch, columns: cols, emptyTitle: 'Queue is empty', emptyText: 'All active incidents have resources assigned.', onRow: function (e) { openDetail(e.incident.id); } });
        US.table(US.$('[data-a]', el), { rows: q.active, columns: cols, emptyTitle: 'No active incidents', onRow: function (e) { openDetail(e.incident.id); } });
      });
    }

    // ----- detail -----------------------------------------------------------
    async function openDetail(id) {
      var modal = US.modal({ title: 'Incident', wide: true, body: '', actions: [{ label: 'Close', close: true }] });
      async function refresh() {
        US.loading(modal.body, 6);
        try {
          var d = await US.get('/incidents/' + id);
          renderDetail(modal, d, refresh);
        } catch (err) {
          US.errorBox(modal.body, err, refresh);
        }
      }
      await refresh();
    }

    function renderDetail(modal, d, refresh) {
      var i = d.incident;
      modal.el.querySelector('h2').textContent = i.referenceCode + ': ' + i.title;
      var canStatus = US.can('INCIDENT_STATUS') && i.allowedNextStatuses.length;
      US.set(modal.body, h`
        <div class="row" style="margin-bottom:12px">${US.badge('severity', i.severity)} ${US.badge('incidentStatus', i.status)}
          <span class="muted small">Urgency ${i.urgency}/5, ${US.fmt.num(i.affectedPeople)} people affected</span><span class="spacer"></span>
          ${US.can('INCIDENT_EDIT') && (i.active || i.status === 'RESOLVED') ? US.raw('<button type="button" class="btn btn-sm" data-edit>Edit details</button>') : ''}
          ${US.can('INCIDENT_DELETE') ? US.raw('<button type="button" class="btn btn-sm btn-ghost" data-delete>' + US.icon('trash') + 'Delete</button>') : ''}
        </div>
        <div class="grid grid-2">
          <div class="stack">
            <dl class="dl"><dt>Category</dt><dd>${US.label(i.category)}</dd><dt>Zone</dt><dd>${i.zoneName}</dd>
              <dt>Road</dt><dd>${i.roadName || '—'}</dd><dt>Location</dt><dd>${i.locationNote || '—'}</dd>
              <dt>Reported</dt><dd>${US.fmt.dateTime(i.createdAt)}${i.reportedByName ? ' by ' + i.reportedByName : ''}</dd>
              <dt>Resolved</dt><dd>${US.fmt.dateTime(i.resolvedAt)}</dd></dl>
            <p style="white-space:pre-line">${i.description}</p>
            ${canStatus ? h`<form class="panel panel-body stack" data-status-form>
              <h3>Change status</h3><div class="form-error" role="alert" hidden></div>
              ${US.field({ name: 'status', label: 'New status', type: 'select', options: i.allowedNextStatuses, required: true, placeholder: '' })}
              ${US.field({ name: 'note', label: 'Note', maxlength: 500 })}
              <div><button class="btn btn-primary btn-sm" type="submit">Update status</button></div></form>` : ''}
            ${US.can('INCIDENT_PRIORITY') && i.active ? h`<form class="panel panel-body stack" data-priority-form>
              <h3>Priority</h3><div class="form-error" role="alert" hidden></div>
              <div class="form-grid">${US.field({ name: 'severity', label: 'Severity', type: 'select', options: E.severity, value: i.severity, required: true })}
              ${US.field({ name: 'urgency', label: 'Urgency (1-5)', type: 'number', min: 1, max: 5, value: i.urgency, required: true })}</div>
              ${US.field({ name: 'note', label: 'Reason', maxlength: 500 })}
              <div><button class="btn btn-sm" type="submit">Save priority</button></div></form>` : ''}
          </div>
          <div class="stack">
            <section><h3 style="margin-bottom:8px">Assigned resources</h3>${d.assignments.length ? US.raw('<ul class="list panel">' + d.assignments.map(function (a) {
              return US.str(h`<li><div class="grow"><strong>${a.resourceCode}</strong> ${a.resourceName}
                <div class="meta">${a.releasedAt ? 'Released ' + US.fmt.dateTime(a.releasedAt) + (a.releaseNote ? ': ' + a.releaseNote : '') : 'Assigned ' + US.fmt.ago(a.assignedAt) + (a.assignedByName ? ' by ' + a.assignedByName : '')}</div></div>
                ${!a.releasedAt && US.can('RESOURCE_ASSIGN') ? US.raw('<button type="button" class="btn btn-sm" data-release="' + a.resourceId + '">Release</button>') : US.badge(a.releasedAt ? 'resourceStatus' : 'resourceStatus', a.releasedAt ? 'OFFLINE' : 'ASSIGNED', a.releasedAt ? 'Released' : 'On scene')}</li>`);
            }).join('') + '</ul>') : US.raw('<p class="muted">No resources assigned yet.</p>')}</section>
            ${i.active ? h`<section><h3 style="margin-bottom:8px">Suggested resources</h3>
              <p class="small muted">Available units ranked by a PriorityQueue: matching type first, then estimated arrival.</p>
              ${d.suggestions.length ? US.raw('<ul class="list panel">' + d.suggestions.map(function (s) {
                return US.str(h`<li><div class="grow"><strong>${s.resource.code}</strong> ${s.resource.resourceTypeLabel}
                  <div class="meta">${s.resource.homeZoneName}, about ${Math.round(s.etaMinutes)} min${s.matchesCategory ? '' : ', not a usual responder'}</div></div>
                  ${US.can('RESOURCE_ASSIGN') ? US.raw('<button type="button" class="btn btn-sm btn-primary" data-assign="' + s.resource.id + '">Assign</button>') : ''}</li>`);
              }).join('') + '</ul>') : US.raw('<p class="muted">No resources are available.</p>')}
              ${US.can('RESOURCE_ASSIGN') ? '' : US.raw('<p class="small muted">Only administrators can assign resources.</p>')}</section>` : ''}
            <section><h3 style="margin-bottom:8px">History</h3><ol class="timeline">${d.history.map(function (e) {
              return h`<li><strong>${US.label(e.action)}</strong>${e.fromValue || e.toValue ? ': ' + (e.fromValue || '—') + ' → ' + (e.toValue || '—') : ''}
                ${e.note ? h`<div class="small">${e.note}</div>` : ''}<div class="when">${e.actorName}, ${US.fmt.dateTime(e.createdAt)}</div></li>`;
            })}</ol></section>
          </div>
        </div>`);

      var b = modal.body;
      var statusForm = US.$('[data-status-form]', b);
      if (statusForm) statusForm.addEventListener('submit', async function (e) {
        e.preventDefault();
        var r = await US.submit(statusForm, statusForm.querySelector('button'), function (data) { return US.post('/incidents/' + i.id + '/status', data); }, 'Status updated');
        if (r) { refresh(); loadList(); }
      });
      var prioForm = US.$('[data-priority-form]', b);
      if (prioForm) prioForm.addEventListener('submit', async function (e) {
        e.preventDefault();
        var r = await US.submit(prioForm, prioForm.querySelector('button'), function (data) { return US.post('/incidents/' + i.id + '/priority', data); }, 'Priority saved');
        if (r) { refresh(); loadList(); }
      });
      US.$$('[data-assign]', b).forEach(function (btn) {
        btn.addEventListener('click', async function () {
          btn.disabled = true; btn.setAttribute('aria-busy', 'true');
          try {
            var a = await US.post('/resources/' + btn.dataset.assign + '/assign', { incidentId: i.id });
            US.toast(a.resourceCode + ' assigned to ' + i.referenceCode, 'ok');
            refresh(); loadList();
          } catch (err) { US.fail(err); btn.disabled = false; btn.setAttribute('aria-busy', 'false'); }
        });
      });
      US.$$('[data-release]', b).forEach(function (btn) {
        btn.addEventListener('click', async function () {
          if (!await US.confirm('Release resource', 'The resource becomes available for other incidents.', 'Release')) return;
          try {
            await US.post('/resources/' + btn.dataset.release + '/release', { note: 'Released from ' + i.referenceCode });
            US.toast('Resource released', 'ok'); refresh(); loadList();
          } catch (err) { US.fail(err); }
        });
      });
      var editBtn = US.$('[data-edit]', b);
      if (editBtn) editBtn.addEventListener('click', function () { openForm(i, function () { refresh(); loadList(); }); });
      var delBtn = US.$('[data-delete]', b);
      if (delBtn) delBtn.addEventListener('click', async function () {
        if (!await US.confirm('Delete incident', 'Delete ' + i.referenceCode + ' and its history? This cannot be undone.', 'Delete incident', true)) return;
        try { await US.del('/incidents/' + i.id); US.toast('Incident deleted', 'ok'); modal.close(); loadList(); } catch (err) { US.fail(err); }
      });
    }

    // ----- create / edit form -------------------------------------------------
    function roadOptions(zoneId) {
      return ref.roads.filter(function (r) { return !zoneId || r.fromZoneId === Number(zoneId) || r.toZoneId === Number(zoneId); })
        .map(function (r) { return { value: r.id, label: r.name }; });
    }
    function openForm(existing, onSaved) {
      var x = existing || {};
      var modal = US.modal({
        title: existing ? 'Edit ' + x.referenceCode : 'Report incident', wide: true,
        body: h`<form novalidate data-form><div class="form-error" role="alert" hidden></div><div class="form-grid">
          ${US.field({ name: 'title', label: 'Title', required: true, maxlength: 160, value: x.title, full: true })}
          ${US.field({ name: 'category', label: 'Category', type: 'select', options: E.incidentCategory, required: true, value: x.category, placeholder: '' })}
          ${existing ? '' : US.field({ name: 'severity', label: 'Severity', type: 'select', options: E.severity, required: true, value: 'MEDIUM' })}
          ${existing ? '' : US.field({ name: 'urgency', label: 'Urgency (1 = can wait, 5 = immediate)', type: 'number', min: 1, max: 5, required: true, value: 3 })}
          ${US.field({ name: 'affectedPeople', label: 'People affected', type: 'number', min: 0, max: 10000000, value: x.affectedPeople || 0 })}
          ${US.field({ name: 'zoneId', label: 'Zone', type: 'select', options: US.zoneOptions(ref), required: true, value: x.zoneId, placeholder: '', number: true })}
          ${US.field({ name: 'roadId', label: 'Road', type: 'select', options: roadOptions(x.zoneId), value: x.roadId, placeholder: 'No specific road', number: true })}
          ${US.field({ name: 'locationNote', label: 'Location details', maxlength: 255, value: x.locationNote })}
          ${US.field({ name: 'description', label: 'Description', type: 'textarea', required: true, maxlength: 4000, value: x.description, full: true })}
        </div></form>`,
        actions: [{ label: 'Cancel', close: true }, {
          label: existing ? 'Save changes' : 'Report incident', kind: 'primary', onClick: async function (m, btn) {
            var form = US.$('[data-form]', m.body);
            var r = await US.submit(form, btn, function (data) {
              return existing ? US.put('/incidents/' + x.id, data) : US.post('/incidents', data);
            }, existing ? 'Incident updated' : 'Incident reported');
            if (r) { m.close(); if (onSaved) onSaved(r); }
          }
        }]
      });
      var zoneSel = US.$('[name="zoneId"]', modal.body), roadSel = US.$('[name="roadId"]', modal.body);
      zoneSel.addEventListener('change', function () {
        roadSel.innerHTML = '<option value="">No specific road</option>' + roadOptions(zoneSel.value).map(function (o) {
          return '<option value="' + o.value + '">' + US.esc(o.label) + '</option>';
        }).join('');
      });
      US.$('[name="title"]', modal.body).focus();
    }

    // ----- wiring ---------------------------------------------------------------
    var filters = US.$('[data-filters]', content);
    filters.addEventListener('submit', function (e) { e.preventDefault(); });
    US.$('#q', filters).addEventListener('input', US.debounce(function (e) { state.q = e.target.value.trim(); state.page = 1; loadList(); }, 350));
    ['status', 'severity', 'category', 'zoneId'].forEach(function (n) {
      US.$('[name="' + n + '"]', filters).addEventListener('change', function (e) { state[n] = e.target.value; state.page = 1; loadList(); });
    });
    US.$$('[data-scope]', filters).forEach(function (b) {
      b.addEventListener('click', function () {
        state.scope = b.dataset.scope; state.page = 1;
        US.$$('[data-scope]', filters).forEach(function (x) { x.setAttribute('aria-pressed', x === b ? 'true' : 'false'); });
        loadList();
      });
    });
    US.$$('[data-tab]', content).forEach(function (b) {
      b.addEventListener('click', function () {
        tab = b.dataset.tab;
        US.$$('[data-tab]', content).forEach(function (x) { x.setAttribute('aria-selected', x === b ? 'true' : 'false'); });
        US.$('[data-panel="list"]', content).hidden = tab !== 'list';
        US.$('[data-panel="queue"]', content).hidden = tab !== 'queue';
        if (tab === 'queue') loadQueue(); else loadList();
      });
    });
    US.$('[data-export]', content).addEventListener('click', function () {
      US.download('/reports/incidents.csv', { q: state.q, scope: state.scope, status: state.status, severity: state.severity,
        category: state.category, zoneId: state.zoneId }).catch(US.fail);
    });
    var newBtn = US.$('[data-new]', content);
    if (newBtn) newBtn.addEventListener('click', function () { openForm(null, function (r) { loadList(); openDetail(r.id); }); });

    if (tab === 'queue') loadQueue(); else await loadList();
    if (location.hash === '#new' && newBtn) { history.replaceState(null, '', location.pathname); openForm(null, function (r) { loadList(); openDetail(r.id); }); }
    var focus = US.params().get('focus');
    if (focus && /^\d+$/.test(focus)) openDetail(Number(focus));
  });
})();
