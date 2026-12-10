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
