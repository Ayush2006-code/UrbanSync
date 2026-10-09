/* Activity log: administrators see everything; planners see operational activity only (enforced by the server). */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function () {
    var content = US.$('#content');
    var all = US.can('ACTIVITY_VIEW_ALL');
    var types = all ? ['INCIDENT', 'RESOURCE', 'ROAD', 'COMPLAINT', 'SIMULATION', 'ALERT', 'USER', 'AUTH', 'SETTING']
      : ['INCIDENT', 'RESOURCE', 'ROAD', 'COMPLAINT', 'SIMULATION', 'ALERT'];
    var state = { q: (US.params().get('q') || '').slice(0, 100), entityType: '', days: '', page: 1 };

    US.set(content, h`
      <div class="page-head">
        <h1>Activity<span class="sub">${all ? 'Complete audit trail of changes and sign-ins' : 'Operational changes made by city staff'}</span></h1>
        <div class="page-actions"><button type="button" class="btn" data-export>${US.raw(US.icon('download'))}Export CSV</button></div>
      </div>
      <form class="toolbar" data-filters role="search">
        <div class="field search"><label for="q">Search</label><input class="input" id="q" placeholder="Action, details or person" maxlength="100" value="${state.q}"></div>
        ${US.field({ name: 'entityType', label: 'Record type', type: 'select', options: types, placeholder: 'All types', required: true })}
        ${US.field({ name: 'days', label: 'Period', type: 'select', options: [{ value: 1, label: 'Last 24 hours' }, { value: 7, label: 'Last 7 days' }, { value: 30, label: 'Last 30 days' }], placeholder: 'All time', required: true })}
      </form>
      <section class="panel"><div data-table></div><div data-pager></div></section>`);
    US.$$('select', content).forEach(function (s) { s.required = false; });
    var tableEl = US.$('[data-table]', content);

    async function load() {
      US.loading(tableEl, 6);
      try {
        var r = await US.get('/activity', { q: state.q, entityType: state.entityType, days: state.days, page: state.page, size: 20 });
        US.table(tableEl, { rows: r.items, emptyTitle: 'No activity found', columns: [
          { label: 'When', render: function (a) { return h`<span title="${US.fmt.dateTime(a.createdAt)}">${US.fmt.ago(a.createdAt)}</span>`; } },
          { label: 'Who', render: function (a) { return h`<span class="title-cell">${a.actorName}<small>${a.actorRole ? US.label(a.actorRole) : 'System'}</small></span>`; } },
          { label: 'Action', render: function (a) { return US.label(a.action); } },
          { label: 'Record', className: 'hide-sm', render: function (a) { return US.label(a.entityType) + (a.entityId ? ' #' + a.entityId : ''); } },
          { label: 'Details', render: function (a) { return a.details || '—'; } }] });
        US.pager(US.$('[data-pager]', content), r, function (p) { state.page = p; load(); });
      } catch (err) { US.errorBox(tableEl, err, load); }
    }

    US.$('#q', content).addEventListener('input', US.debounce(function (e) { state.q = e.target.value.trim(); state.page = 1; load(); }, 350));
    ['entityType', 'days'].forEach(function (n) {
      US.$('[name="' + n + '"]', content).addEventListener('change', function (e) { state[n] = e.target.value; state.page = 1; load(); });
    });
    US.$('[data-filters]', content).addEventListener('submit', function (e) { e.preventDefault(); });
    US.$('[data-export]', content).addEventListener('click', function () {
      US.download('/reports/activity.csv', { q: state.q, entityType: state.entityType, days: state.days }).catch(US.fail);
    });
    await load();
  });
})();
