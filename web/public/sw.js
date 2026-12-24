// Caches the app's own files so it opens without a connection. API data is never cached here.
const CACHE = 'my365-shell-v1';

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(CACHE).then(async (c) => {
    const page = await fetch('/', { cache: 'reload' });
    const assets = [...(await page.clone().text()).matchAll(/(?:src|href)="(\/assets\/[^"]+)"/g)].map((m) => m[1]);
    await c.put('/', page);
    await c.addAll(['/manifest.webmanifest', '/icon-192.png', ...assets]);
  }).then(() => self.skipWaiting()));
});

self.addEventListener('activate', (event) => {
  event.waitUntil(caches.keys().then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k)))).then(() => self.clients.claim()));
});

// Pushes carry no content, so the text is deliberately general.
self.addEventListener('push', (event) => {
  event.waitUntil(self.registration.showNotification('My365Days', { body: 'You have a reminder. Open to see it.', icon: '/icon-192.png', tag: 'my365-reminder' }));
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  event.waitUntil(self.clients.openWindow('/today'));
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  const url = new URL(request.url);
  if (request.method !== 'GET' || url.origin !== location.origin || url.pathname.startsWith('/api/')) return;
  // Network first, so a new release is picked up as soon as there is a connection.
  event.respondWith(
    fetch(request)
      .then((response) => {
        if (response.ok) {
          const copy = response.clone();
          caches.open(CACHE).then((c) => c.put(request.mode === 'navigate' ? '/' : request, copy));
        }
        return response;
      })
      .catch(() => caches.match(request.mode === 'navigate' ? '/' : request).then((hit) => hit ?? Response.error())),
  );
});
