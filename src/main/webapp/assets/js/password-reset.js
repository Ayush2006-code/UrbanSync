/* Forgot-password and reset-password pages. */
(function () {
  'use strict';
  var US = window.US;

  var forgot = US.$('[data-forgot]');
  if (forgot) {
    forgot.addEventListener('submit', async function (e) {
      e.preventDefault();
      var btn = forgot.querySelector('button[type="submit"]');
      var r = await US.submit(forgot, btn, async function (data) {
        await US.csrf(true);
        return US.post('/auth/forgot', { email: data.email });
      });
      if (r) {
        var n = US.$('[data-notice]');
        n.textContent = r.message;
        n.hidden = false;
        forgot.reset();
      }
    });
  }

  var reset = US.$('[data-reset]');
  if (reset) {
    // The token is moved out of the address bar so it is not kept in browser history.
    var token = US.params().get('token') || '';
    US.$('[data-token]').value = token;
    if (token) history.replaceState(null, '', location.pathname);
    if (!token) {
      US.showErrors(reset, { message: 'This reset link is incomplete. Request a new one from the sign-in page.' });
    }
    reset.addEventListener('submit', async function (e) {
      e.preventDefault();
      var btn = reset.querySelector('button[type="submit"]');
      if (US.$('#newPassword').value !== US.$('#confirm').value) {
        US.showErrors(reset, { message: 'The passwords do not match.', fields: { newPassword: 'The passwords do not match.' } });
        return;
      }
      var r = await US.submit(reset, btn, async function (data) {
        await US.csrf(true);
        return US.post('/auth/reset', { token: data.token, newPassword: data.newPassword });
      });
      if (r) location.replace(US.url('/login.html?reset=1'));
    });
  }
})();
