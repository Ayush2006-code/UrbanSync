/* Sign-in page (hero drawn by auth-hero.js): password visibility, "remember email", login request. */
(function () {
  'use strict';
  var US = window.US;

  var form = US.$('[data-login]');
  var email = US.$('#email');
  var password = US.$('#password');
  var remember = US.$('[data-remember]');
  var toggle = US.$('[data-toggle-password]');
  var notice = US.$('[data-notice]');
  var params = US.params();

  function setToggle(show) {
    password.type = show ? 'text' : 'password';
    toggle.setAttribute('aria-pressed', show ? 'true' : 'false');
    toggle.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
    toggle.innerHTML = US.icon(show ? 'eyeOff' : 'eye');
  }
  setToggle(false);
  toggle.addEventListener('click', function () { setToggle(password.type === 'password'); password.focus(); });

  try {
    var saved = localStorage.getItem('us.email');
    if (saved) { email.value = saved; remember.checked = true; }
  } catch (e) { /* ignore */ }

  if (params.get('signedOut')) { notice.textContent = 'You have signed out.'; notice.hidden = false; }
  if (params.get('reset')) { notice.textContent = 'Your password was changed. Sign in with the new password.'; notice.hidden = false; }
  if (params.get('next')) { notice.textContent = 'Please sign in to continue.'; notice.hidden = false; }

  /** Only allow redirects to pages inside this application. */
  function safeNext(user) {
    var next = params.get('next');
    if (next && /^\/app\/[A-Za-z0-9/_-]+\.html(\?[A-Za-z0-9=&_-]*)?$/.test(next)) return US.url(next);
    return US.url('/' + user.homePage.replace(/^\//, ''));
  }

  // Already signed in? Go straight to the home page.
  US.get('/auth/me').then(function (r) { location.replace(safeNext(r.user)); }).catch(function () { email.focus(); });

  form.addEventListener('submit', async function (e) {
    e.preventDefault();
    var button = form.querySelector('button[type="submit"]');
    US.clearErrors(form);
    if (!email.value.trim()) { US.showErrors(form, { message: 'Enter your email and password.', fields: { email: 'Email is required.' } }); return; }
    if (!password.value) { US.showErrors(form, { message: 'Enter your email and password.', fields: { password: 'Password is required.' } }); return; }
    button.disabled = true;
    button.setAttribute('aria-busy', 'true');
    button.textContent = 'Signing in';
    try {
      await US.csrf(true);
      var r = await US.post('/auth/login', { email: email.value.trim(), password: password.value });
      try {
        if (remember.checked) localStorage.setItem('us.email', email.value.trim());
        else localStorage.removeItem('us.email');
      } catch (err) { /* ignore */ }
      password.value = '';
      location.replace(safeNext(r.user));
    } catch (err) {
      US.showErrors(form, err);
      password.select();
      button.disabled = false;
      button.setAttribute('aria-busy', 'false');
      button.textContent = 'Sign in';
    }
  });
})();
