// The offline V1 launcher serves the same star map without the channel routes.
if (new URLSearchParams(location.search).get('campus') === '1') {
  const menu = document.querySelector('#gate-menu');
  document.querySelector('#gate-links').hidden = false;
  document.querySelector('#gate-open').addEventListener('click', () => {
    filter.value = '';
    showMatches();
    menu.showModal();
  });
  // The star map also handles Escape to leave a planet. Close only the top dialog.
  menu.addEventListener('keydown', event => {
    if (event.key === 'Escape') event.stopPropagation();
  });
  const filter = document.querySelector('#filter');
  const entries = [...document.querySelectorAll('#links li')];
  function showMatches() {
    const term = filter.value.trim().toLocaleLowerCase();
    for (const entry of entries) entry.hidden = !entry.textContent.toLocaleLowerCase().includes(term);
    document.querySelector('#empty').hidden = entries.some(entry => !entry.hidden);
  }
  filter.addEventListener('input', showMatches);
  document.querySelector('#clear').addEventListener('click', () => {
    filter.value = '';
    showMatches();
    filter.focus();
  });
}
