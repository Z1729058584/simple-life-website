/* Native details supplies keyboard/touch opening even if this enhancement fails. */
(function () {
  'use strict';
  var menus = Array.from(document.querySelectorAll('header nav .nav-more'));
  document.addEventListener('click', function (event) {
    menus.forEach(function (menu) {
      if (!menu.contains(event.target) || event.target.closest('a')) menu.open = false;
    });
  });
  document.addEventListener('keydown', function (event) {
    if (event.key !== 'Escape') return;
    menus.forEach(function (menu) {
      if (!menu.open) return;
      menu.open = false;
      menu.querySelector('summary').focus();
      event.preventDefault();
    });
  });
})();
