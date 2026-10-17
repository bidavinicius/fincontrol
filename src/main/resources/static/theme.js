'use strict';
// Applied before the stylesheet paints to avoid a flash: 'light', 'dark' or absent (follow the system).
try {
  const theme = localStorage.getItem('fincontrol-theme');
  if (theme === 'light' || theme === 'dark') document.documentElement.dataset.theme = theme;
} catch (_) { /* Storage may be unavailable; the system theme is used. */ }
