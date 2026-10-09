/* Scenario simulations: forms generated from the server's parameter specs, single runs with
   before/after comparisons, concurrent vulnerability sweeps, and stored history. */
(function () {
  'use strict';
  var US = window.US, h = US.html;

  US.page(async function () {
    var content = US.$('#content');
    var ref = await US.reference();
    var defs = await US.get('/simulations/definitions');
    var current = defs.find(function (d) { return d.enabled; }) || defs[0];
    var historyPage = 1;

    US.set(content, h`
      <div class="page-head">
        <h1>Simulations<span class="sub">Test a what-if scenario against the current city state. Nothing operational is changed.</span></h1>
        <div class="page-actions"><button type="button" class="btn" data-export>${US.raw(US.icon('download'))}Export history</button></div>
      </div>
      <section class="panel" style="margin-bottom:16px"><div class="panel-head"><h2>Choose a scenario</h2></div>
        <div class="panel-body"><div class="scenario-picker" role="group" aria-label="Scenario">${defs.map(function (d) {
          return h`<button type="button" class="scenario-option" data-code="${d.code}" aria-pressed="${d.code === current.code ? 'true' : 'false'}" ${d.enabled ? '' : US.raw('disabled')}>
            <strong>${d.name}</strong><span>${d.description}</span></button>`;
        })}</div></div></section>
      <div class="grid grid-3">
        <section class="panel"><div class="panel-head"><h2 data-form-title>Parameters</h2></div>
          <div class="panel-body"><form novalidate data-params class="stack"></form></div></section>
        <section class="panel span-2" aria-live="polite"><div class="panel-head"><h2>Result</h2><span class="hint" data-result-meta></span></div>
          <div class="panel-body" data-result></div></section>
      </div>
      <section class="panel" style="margin-top:16px"><div class="panel-head"><h2>Simulation history</h2><span class="hint">Stored runs, newest first</span></div>
        <div data-history></div><div data-history-pager></div></section>`);

    var form = US.$('[data-params]', content);
    var resultEl = US.$('[data-result]', content);
    US.set(resultEl, US.empty('No result yet', 'Set the parameters and run the scenario. Results are estimates from documented rules.', 'simulation'));

    function renderForm() {
      US.$('[data-form-title]', content).textContent = current.name + ' parameters';
      var openRoads = ref.roads.filter(function (r) { return r.status !== 'CLOSED'; });
      US.set(form, h`<div class="form-error" role="alert" hidden></div>
        ${current.parameters.map(function (p) {
          if (p.kind === 'ZONE') {
            return US.field({ name: p.name, label: p.label, type: 'select', options: US.zoneOptions(ref), required: p.required, number: true,
              placeholder: p.required ? '' : 'Whole city', help: p.help });
          }
          if (p.kind === 'ROAD') {
            return US.field({ name: p.name, label: p.label, type: 'select', required: true, number: true, placeholder: '', help: p.help,
              options: openRoads.map(function (r) { return { value: r.id, label: r.name + ' (' + r.lanes + ' lanes)' }; }) });
          }
          return US.field({ name: p.name, label: p.label + (p.unit ? ' (' + p.unit + ')' : ''), type: 'number', min: p.min, max: p.max,
            value: p.defaultValue, required: true, help: p.help + ' Range ' + p.min + '–' + p.max + '.' });
        })}
        <div class="row"><button class="btn btn-primary" type="submit" data-run>${US.raw(US.icon('play'))}Run simulation</button>
          <button class="btn" type="button" data-sweep>Sweep all ${current.targetKind === 'ZONE' ? 'zones' : 'open roads'}</button></div>
        <p class="small muted">A sweep runs this scenario for every ${current.targetKind === 'ZONE' ? 'zone' : 'open road'} in parallel on the server's bounded worker pool and ranks them by impact. The ${current.targetKind === 'ZONE' ? 'zone' : 'road'} chosen above is ignored in a sweep.</p>`);
      US.$('[data-sweep]', form).addEventListener('click', function () { execute(true, US.$('[data-sweep]', form)); });
    }

    async function execute(sweep, button) {
      US.clearErrors(form);
      var params = US.formData(form);
      if (!sweep && !form.checkValidity()) { form.reportValidity(); return; }
      if (sweep) delete params[current.targetParameter];
      button.disabled = true; button.setAttribute('aria-busy', 'true');
      try {
        var r = await US.post('/simulations/' + (sweep ? 'sweep' : 'run'), { scenario: current.code, parameters: params });
        if (sweep) renderSweep(r.sweep, r.runId); else renderResult(r.result, r.runId);
        US.toast((sweep ? 'Sweep' : 'Simulation') + ' saved as run #' + r.runId, 'ok');
        loadHistory();
      } catch (err) {
        US.showErrors(form, err);
      } finally {
        button.disabled = false; button.setAttribute('aria-busy', 'false');
      }
    }

    function delta(m) {
      var d = Math.round((m.after - m.before) * 10) / 10;
      if (d === 0) return h`<td class="num">no change</td>`;
      var worse = m.higherIsWorse ? d > 0 : d < 0;
      return h`<td class="num ${worse ? 'delta-worse' : 'delta-better'}">${d > 0 ? '+' : ''}${US.fmt.num(d)}</td>`;
    }

    function renderResult(r, runId) {
      US.$('[data-result-meta]', content).textContent = 'Run #' + runId + ', ' + r.title + ', ' + r.targetName;
      US.set(resultEl, h`
        <div class="impact" style="margin-bottom:14px"><div class="score">${Math.round(r.impactScore)}</div>
          <div><div>${US.badge('risk', r.riskLevel, US.label(r.riskLevel) + ' impact')}</div><div class="small muted">Impact score out of 100 for ${r.targetName}</div></div></div>
        <p>${r.summary}</p>
        <h3 style="margin:14px 0 6px">Before and after</h3>
        <div class="table-wrap"><table class="compare"><thead><tr><th scope="col">Measure</th><th scope="col">Now</th><th scope="col">Hypothetical</th><th scope="col">Change</th></tr></thead>
          <tbody>${r.metrics.map(function (m) {
            return h`<tr><td>${m.label}</td><td class="num">${US.fmt.num(m.before)} ${m.unit}</td><td class="num">${US.fmt.num(m.after)} ${m.unit}</td>${delta(m)}</tr>`;
          })}</tbody></table></div>
        <div class="grid grid-2" style="margin-top:16px">
          <div><h3 style="margin-bottom:6px">Affected zones</h3><ul class="list">${r.affectedZones.map(function (z) {
            return h`<li style="padding:8px 0"><div class="grow"><strong>${z.zoneName}</strong><div class="meta">${z.detail}</div></div>${US.badge('risk', z.level)}</li>`;
          })}</ul></div>
          <div><h3 style="margin-bottom:6px">Resource needs</h3>${r.resourceNeeds.length ? h`<table class="compare"><thead><tr><th scope="col">Type</th><th scope="col">Needed</th><th scope="col">Available</th><th scope="col">Short</th></tr></thead>
            <tbody>${r.resourceNeeds.map(function (n) {
              return h`<tr><td>${n.label}<div class="small muted">${n.note}</div></td><td class="num">${n.required}</td><td class="num">${n.available}</td>
                <td class="num ${n.deficit ? 'delta-worse' : ''}">${n.deficit}</td></tr>`;
            })}</tbody></table>` : US.raw('<p class="muted small">This scenario does not model unit demand.</p>')}</div>
        </div>
        ${r.roadImpacts.length ? h`<h3 style="margin:16px 0 6px">Road impacts</h3><div class="table-wrap"><table class="compare"><thead><tr><th scope="col">Road</th><th scope="col">Now</th><th scope="col">Hypothetical</th></tr></thead>
          <tbody>${r.roadImpacts.slice(0, 8).map(function (x) {
            return h`<tr><td>${x.roadName}</td><td>${US.badge('traffic', x.before, Math.round(x.beforeRatio * 100) + '%')}</td><td>${US.badge('traffic', x.after, Math.round(x.afterRatio * 100) + '%')}</td></tr>`;
          })}</tbody></table></div>` : ''}
        <div class="grid grid-2" style="margin-top:16px">
          <div><h3 style="margin-bottom:6px">Recommendations</h3><ol class="recs">${r.recommendations.map(function (x) { return h`<li>${x}</li>`; })}</ol></div>
          <div><h3 style="margin-bottom:6px">How this was estimated</h3><ul class="assumptions">${r.assumptions.map(function (x) { return h`<li>${x}</li>`; })}</ul></div>
        </div>
        <p class="disclaimer" style="margin-top:16px">${r.disclaimer}</p>`);
    }

    function renderSweep(s, runId) {
      US.$('[data-result-meta]', content).textContent = 'Run #' + runId + ', vulnerability sweep';
      var top = s.ranking[0];
      US.set(resultEl, h`
        <p>${US.label(s.scenario)} evaluated for ${s.ranking.length} ${s.targetKind === 'ZONE' ? 'zones' : 'roads'} in ${s.elapsedMs} ms on
          ${s.workerThreads.length} worker thread${s.workerThreads.length === 1 ? '' : 's'} (${s.workerThreads.join(', ')}).
          ${top ? h`Most affected: <strong>${top.targetName}</strong>.` : ''}</p>
        <div class="table-wrap"><table class="compare"><thead><tr><th scope="col">${s.targetKind === 'ZONE' ? 'Zone' : 'Road'}</th><th scope="col">Impact</th><th scope="col">Risk</th><th scope="col" class="hide-sm">Computed by</th></tr></thead>
          <tbody>${s.ranking.map(function (e) {
            return h`<tr><td style="text-align:left"><strong>${e.targetName}</strong><div class="small muted">${e.summary}</div></td>
              <td><div class="row" style="justify-content:flex-end;flex-wrap:nowrap"><div class="rank-bar" style="width:90px"><span style="width:${e.impactScore}%;background:${US.levelColor({ LOW: 'FREE', MODERATE: 'HEAVY', HIGH: 'HIGH', SEVERE: 'SEVERE' }[e.riskLevel])}"></span></div>
              <span class="num">${Math.round(e.impactScore)}</span></div></td><td>${US.badge('risk', e.riskLevel)}</td><td class="small muted hide-sm">${e.thread}</td></tr>`;
          })}</tbody></table></div>
        ${s.skipped.length ? h`<h3 style="margin:14px 0 6px">Not evaluated</h3><ul class="assumptions">${s.skipped.map(function (x) { return h`<li>Target ${x.targetId}: ${x.reason}</li>`; })}</ul>` : ''}
        <p class="disclaimer" style="margin-top:16px">${s.disclaimer}</p>`);
    }

    async function loadHistory() {
      var el = US.$('[data-history]', content);
      US.loading(el, 4);
      try {
        var r = await US.get('/simulations/runs', { page: historyPage, size: 8 });
        US.table(el, { rows: r.items, emptyTitle: 'No runs yet', emptyText: 'Runs you start are stored here.', onRow: function (x) { openRun(x.id); }, columns: [
          { label: 'Run', className: 'ref', render: function (x) { return '#' + x.id; } },
          { label: 'Scenario', render: function (x) { return h`<span class="title-cell">${x.scenarioName}${x.runMode === 'SWEEP' ? ' sweep' : ''}<small>${x.summary}</small></span>`; } },
          { label: 'Impact', render: function (x) { return US.badge('risk', x.riskLevel, Math.round(x.impactScore) + ' ' + US.label(x.riskLevel)); } },
          { label: 'By', className: 'hide-sm', render: function (x) { return x.runByName; } },
          { label: 'When', className: 'hide-sm', render: function (x) { return US.fmt.ago(x.createdAt); } }] });
        US.pager(US.$('[data-history-pager]', content), r, function (p) { historyPage = p; loadHistory(); });
      } catch (err) { US.errorBox(el, err, loadHistory); }
    }

    async function openRun(id) {
      try {
        var d = await US.get('/simulations/runs/' + id);
        if (d.sweep) renderSweep(d.sweep, id); else renderResult(d.result, id);
        resultEl.scrollIntoView({ behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth', block: 'start' });
      } catch (err) { US.fail(err); }
    }

    US.$$('[data-code]', content).forEach(function (b) {
      b.addEventListener('click', function () {
        current = defs.find(function (d) { return d.code === b.dataset.code; });
        US.$$('[data-code]', content).forEach(function (x) { x.setAttribute('aria-pressed', x === b ? 'true' : 'false'); });
        renderForm();
      });
    });
    form.addEventListener('submit', function (e) { e.preventDefault(); execute(false, US.$('[data-run]', form)); });
    US.$('[data-export]', content).addEventListener('click', function () { US.download('/reports/simulations.csv').catch(US.fail); });
    renderForm();
    await loadHistory();
    var run = US.params().get('run');
    if (run && /^\d+$/.test(run)) openRun(Number(run));
  });
})();
