/* Resident complaints: submit a complaint and follow the status of the resident's OWN complaints.
   The server restricts every list, detail and export to the signed-in resident. */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function (ctx) {
    var content = US.$('#content');
    var ref = await US.reference();
    var E = ref.enums;
    var page = 1;

    US.set(content, h`
      <div class="page-head"><h1>My complaints<span class="sub">Report a problem and follow what the city is doing about it</span></h1>
        <div class="page-actions">
          <button type="button" class="btn" data-export>${US.raw(US.icon('download'))}Download my complaints</button>
          <button type="button" class="btn btn-primary" data-new>${US.raw(US.icon('plus'))}Report a problem</button></div></div>
      <section class="panel"><div data-table></div><div data-pager></div></section>`);
    var tableEl = US.$('[data-table]', content);

    async function load() {
      US.loading(tableEl, 5);
      try {
        var r = await US.get('/complaints', { page: page, size: 10 });
        US.table(tableEl, { rows: r.items, onRow: function (x) { openDetail(x.id); },
          emptyTitle: 'You have not reported anything yet', emptyText: 'Use "Report a problem" to tell the city about an issue in your area.',
          columns: [
            { label: 'Ref', className: 'ref', render: function (x) { return x.referenceCode; } },
            { label: 'Problem', render: function (x) { return h`<span class="title-cell">${x.title}<small>${US.label(x.category)}, ${x.zoneName}</small></span>`; } },
            { label: 'Status', render: function (x) { return US.badge('complaintStatus', x.status); } },
            { label: 'Submitted', className: 'hide-sm', render: function (x) { return US.fmt.date(x.createdAt); } },
            { label: 'Last update', className: 'hide-sm', render: function (x) { return US.fmt.ago(x.updatedAt); } }] });
        US.pager(US.$('[data-pager]', content), r, function (p) { page = p; load(); });
      } catch (err) { US.errorBox(tableEl, err, load); }
    }

    async function openDetail(id) {
      var modal = US.modal({ title: 'Complaint', wide: true, body: '' });
      US.loading(modal.body, 4);
      try {
        var d = await US.get('/complaints/' + id), c = d.complaint;
        modal.el.querySelector('h2').textContent = c.referenceCode + ': ' + c.title;
        US.set(modal.body, h`<div class="row" style="margin-bottom:12px">${US.badge('complaintStatus', c.status)}
            ${c.linkedIncidentRef ? h`<span class="small muted">Being handled as city incident ${c.linkedIncidentRef}</span>` : ''}</div>
          <div class="grid grid-2"><div class="stack">
            <dl class="dl"><dt>Category</dt><dd>${US.label(c.category)}</dd><dt>Zone</dt><dd>${c.zoneName}</dd><dt>Location</dt><dd>${c.locationNote || '—'}</dd>
              <dt>Submitted</dt><dd>${US.fmt.dateTime(c.createdAt)}</dd></dl>
            <p style="white-space:pre-line">${c.description}</p>
            ${c.resolutionNote ? h`<div class="notice"><strong>Response from the city:</strong> ${c.resolutionNote}</div>` : ''}</div>
            <section><h3 style="margin-bottom:8px">Progress</h3><ol class="timeline">${d.history.map(function (e) {
              return h`<li><strong>${US.label(e.toStatus)}</strong>${e.note ? h`<div class="small">${e.note}</div>` : ''}
                <div class="when">${e.actorName}, ${US.fmt.dateTime(e.createdAt)}</div></li>`;
            })}</ol></section></div>`);
      } catch (err) { US.errorBox(modal.body, err); }
    }

    function openForm() {
      US.modal({
        title: 'Report a problem', wide: true,
        body: h`<form novalidate data-form><div class="form-error" role="alert" hidden></div><div class="form-grid">
          ${US.field({ name: 'category', label: 'What kind of problem?', type: 'select', options: E.complaintCategory, required: true, placeholder: '' })}
          ${US.field({ name: 'zoneId', label: 'Zone', type: 'select', options: US.zoneOptions(ref), required: true, value: ctx.user.homeZoneId, placeholder: '', number: true })}
          ${US.field({ name: 'title', label: 'Short title', required: true, maxlength: 160, full: true, placeholder: 'e.g. Streetlight not working near the bus stop' })}
          ${US.field({ name: 'locationNote', label: 'Exact location', maxlength: 255, full: true, placeholder: 'Street, landmark or building' })}
          ${US.field({ name: 'description', label: 'Describe the problem', type: 'textarea', required: true, maxlength: 4000, full: true })}
        </div><p class="small muted">Only you and city staff can see this complaint.</p></form>`,
        actions: [{ label: 'Cancel', close: true }, { label: 'Submit complaint', kind: 'primary', onClick: async function (m, btn) {
          var r = await US.submit(US.$('[data-form]', m.body), btn, function (d) { return US.post('/complaints', d); }, 'Complaint submitted');
          if (r) { m.close(); page = 1; await load(); openDetail(r.id); }
        } }]
      });
    }

    US.$('[data-new]', content).addEventListener('click', openForm);
    US.$('[data-export]', content).addEventListener('click', function () { US.download('/reports/complaints.csv').catch(US.fail); });
    await load();
    if (location.hash === '#new') { history.replaceState(null, '', location.pathname); openForm(); }
  });
})();
