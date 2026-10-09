/* Staff complaint review: filters, status workflow, priority, escalation to incidents. */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function () {
    var content = US.$('#content');
    var ref = await US.reference();
    var E = ref.enums;
    var state = { q: (US.params().get('q') || '').slice(0, 100), status: '', category: '', priority: '', zoneId: '', openOnly: true, page: 1, sort: { key: 'createdAt', asc: false } };

    US.set(content, h`
      <div class="page-head">
        <h1>Complaints<span class="sub">Problems reported by residents</span></h1>
        <div class="page-actions"><button type="button" class="btn" data-export>${US.raw(US.icon('download'))}Export CSV</button></div>
      </div>
      <div class="kpis" data-counts style="margin-bottom:16px"></div>
      <form class="toolbar" data-filters role="search">
        <div class="field search"><label for="q">Search</label><input class="input" id="q" name="q" placeholder="Title, reference or text" maxlength="100" value="${state.q}"></div>
        ${US.field({ name: 'status', label: 'Status', type: 'select', options: E.complaintStatus, placeholder: 'Any status', required: true })}
        ${US.field({ name: 'category', label: 'Category', type: 'select', options: E.complaintCategory, placeholder: 'Any category', required: true })}
        ${US.field({ name: 'priority', label: 'Priority', type: 'select', options: E.complaintPriority, placeholder: 'Any priority', required: true })}
        ${US.field({ name: 'zoneId', label: 'Zone', type: 'select', options: US.zoneOptions(ref), placeholder: 'All zones', required: true })}
        <label class="check" style="margin-bottom:10px"><input type="checkbox" name="openOnly" checked> Open only</label>
      </form>
      <div class="panel"><div data-table></div><div data-pager></div></div>`);
    US.$$('[data-filters] select', content).forEach(function (s) { s.required = false; });
    var tableEl = US.$('[data-table]', content), pagerEl = US.$('[data-pager]', content);

    async function loadCounts() {
      try {
        var c = await US.get('/complaints/counts');
        US.set(US.$('[data-counts]', content), E.complaintStatus.map(function (s) {
          var cls = { SUBMITTED: 'is-violet', UNDER_REVIEW: 'is-amber', IN_PROGRESS: '', RESOLVED: 'is-go', REJECTED: '' }[s];
          return h`<div class="kpi ${cls}"><div class="kpi-label">${US.label(s)}</div><div class="kpi-value">${c[s] || 0}</div></div>`;
        }));
      } catch (e) { /* counts are secondary */ }
    }

    function params() {
      return { q: state.q, status: state.status, category: state.category, priority: state.priority, zoneId: state.zoneId,
        openOnly: state.openOnly ? 'true' : '' };
    }

    async function loadList() {
      US.loading(tableEl, 6);
      try {
        var p = params(); p.page = state.page; p.size = 15; p.sort = state.sort.key; p.dir = state.sort.asc ? 'asc' : 'desc';
        var r = await US.get('/complaints', p);
        US.table(tableEl, {
          rows: r.items, sort: state.sort, emptyTitle: 'No complaints match these filters',
          onSort: function (k) { state.sort = { key: k, asc: state.sort.key === k ? !state.sort.asc : false }; loadList(); },
          onRow: function (x) { openDetail(x.id); },
          columns: [
            { label: 'Ref', sort: 'reference', className: 'ref', render: function (x) { return x.referenceCode; } },
            { label: 'Complaint', render: function (x) { return h`<span class="title-cell">${x.title}<small>${x.residentName}, ${x.zoneName}</small></span>`; } },
            { label: 'Category', sort: 'category', className: 'hide-sm', render: function (x) { return US.label(x.category); } },
            { label: 'Priority', sort: 'priority', render: function (x) { return US.badge('priority', x.priority); } },
            { label: 'Status', sort: 'status', render: function (x) { return US.badge('complaintStatus', x.status); } },
            { label: 'Submitted', sort: 'createdAt', className: 'hide-sm', render: function (x) { return US.fmt.ago(x.createdAt); } }
          ]
        });
        US.pager(pagerEl, r, function (pg) { state.page = pg; loadList(); });
      } catch (err) { US.errorBox(tableEl, err, loadList); }
    }

    async function openDetail(id) {
      var modal = US.modal({ title: 'Complaint', wide: true, body: '' });
      async function refresh() {
        US.loading(modal.body, 5);
        try { render(await US.get('/complaints/' + id)); } catch (err) { US.errorBox(modal.body, err, refresh); }
      }
      function render(d) {
        var c = d.complaint;
        modal.el.querySelector('h2').textContent = c.referenceCode + ': ' + c.title;
        US.set(modal.body, h`
          <div class="row" style="margin-bottom:12px">${US.badge('complaintStatus', c.status)} ${US.badge('priority', c.priority, US.label(c.priority) + ' priority')}
            ${c.linkedIncidentRef ? h`<a href="${US.url('/app/incidents.html?focus=' + c.linkedIncidentId)}">Linked incident ${c.linkedIncidentRef}</a>` : ''}</div>
          <div class="grid grid-2">
            <div class="stack">
              <dl class="dl"><dt>Resident</dt><dd>${c.residentName}</dd><dt>Category</dt><dd>${US.label(c.category)}</dd>
                <dt>Zone</dt><dd>${c.zoneName}</dd><dt>Location</dt><dd>${c.locationNote || '—'}</dd>
                <dt>Submitted</dt><dd>${US.fmt.dateTime(c.createdAt)}</dd><dt>Resolution</dt><dd>${c.resolutionNote || '—'}</dd></dl>
              <p style="white-space:pre-line">${c.description}</p>
              <section><h3 style="margin-bottom:8px">History</h3><ol class="timeline">${d.history.map(function (e) {
                return h`<li><strong>${e.fromStatus ? US.label(e.fromStatus) + ' → ' : ''}${US.label(e.toStatus)}</strong>
                  ${e.note ? h`<div class="small">${e.note}</div>` : ''}<div class="when">${e.actorName}, ${US.fmt.dateTime(e.createdAt)}</div></li>`;
              })}</ol></section>
            </div>
            <div class="stack">
              ${d.allowedNextStatuses.length ? h`<form class="panel panel-body stack" data-status novalidate><h3>Update status</h3>
                <div class="form-error" role="alert" hidden></div>
                ${US.field({ name: 'status', label: 'New status', type: 'select', options: d.allowedNextStatuses, required: true, placeholder: '' })}
                ${US.field({ name: 'note', label: 'Internal note', maxlength: 1000 })}
                ${US.field({ name: 'resolutionNote', label: 'Message to the resident (required when resolving or rejecting)', type: 'textarea', maxlength: 1000 })}
                <div><button class="btn btn-primary btn-sm" type="submit">Update status</button></div></form>` : ''}
              ${c.open ? h`<form class="panel panel-body stack" data-priority novalidate><h3>Priority</h3>
                <div class="form-error" role="alert" hidden></div>
                ${US.field({ name: 'priority', label: 'Priority', type: 'select', options: E.complaintPriority, value: c.priority, required: true })}
                <div><button class="btn btn-sm" type="submit">Save priority</button></div></form>` : ''}
              ${US.can('COMPLAINT_ESCALATE') && c.open && !c.linkedIncidentId ? h`<form class="panel panel-body stack" data-escalate novalidate>
                <h3>Escalate to an incident</h3><p class="small muted">Creates a city incident from this complaint and links them.</p>
                <div class="form-error" role="alert" hidden></div><div class="form-grid">
                ${US.field({ name: 'category', label: 'Incident category', type: 'select', options: E.incidentCategory, required: true, placeholder: '' })}
                ${US.field({ name: 'severity', label: 'Severity', type: 'select', options: E.severity, value: 'MEDIUM', required: true })}
                ${US.field({ name: 'urgency', label: 'Urgency (1-5)', type: 'number', min: 1, max: 5, value: 3, required: true })}</div>
                <div><button class="btn btn-sm" type="submit">Create incident</button></div></form>` : ''}
            </div>
          </div>`);
        bind('[data-status]', function (data) { return US.post('/complaints/' + c.id + '/status', data); }, 'Complaint updated');
        bind('[data-priority]', function (data) { return US.post('/complaints/' + c.id + '/priority', data); }, 'Priority saved');
        bind('[data-escalate]', function (data) { return US.post('/complaints/' + c.id + '/escalate', data); }, 'Incident created and linked');
      }
      function bind(sel, fn, msg) {
        var f = US.$(sel, modal.body);
        if (!f) return;
        f.addEventListener('submit', async function (e) {
          e.preventDefault();
          var r = await US.submit(f, f.querySelector('button'), fn, msg);
          if (r) { refresh(); loadList(); loadCounts(); }
        });
      }
      await refresh();
    }

    var filters = US.$('[data-filters]', content);
    filters.addEventListener('submit', function (e) { e.preventDefault(); });
    US.$('#q', filters).addEventListener('input', US.debounce(function (e) { state.q = e.target.value.trim(); state.page = 1; loadList(); }, 350));
    ['status', 'category', 'priority', 'zoneId'].forEach(function (n) {
      US.$('[name="' + n + '"]', filters).addEventListener('change', function (e) { state[n] = e.target.value; state.page = 1; loadList(); });
    });
    US.$('[name="openOnly"]', filters).addEventListener('change', function (e) { state.openOnly = e.target.checked; state.page = 1; loadList(); });
    US.$('[data-export]', content).addEventListener('click', function () { US.download('/reports/complaints.csv', params()).catch(US.fail); });
    loadCounts();
    await loadList();
    var focus = US.params().get('focus');
    if (focus && /^\d+$/.test(focus)) openDetail(Number(focus));
  });
})();
