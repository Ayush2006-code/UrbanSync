/* Applies the saved theme before first paint (avoids a light/dark flash). No inline scripts are allowed by the CSP. */
(function () {
  try {
    var theme = localStorage.getItem('us.theme');
    if (theme === 'light' || theme === 'dark') {
      document.documentElement.setAttribute('data-theme', theme);
    }
    if (localStorage.getItem('us.nav') === 'collapsed' && window.matchMedia('(min-width: 901px)').matches) {
      document.documentElement.classList.add('pre-collapsed');
    }
  } catch (e) { /* storage unavailable: use system theme */ }
})();
