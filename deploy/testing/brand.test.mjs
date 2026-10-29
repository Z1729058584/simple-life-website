import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import test from 'node:test';

const portal = new URL('../../portal/', import.meta.url);
test('logo is the unchanged user-supplied photograph', () => {
  const bytes=readFileSync(new URL('assets/site-logo.jpg',portal));
  assert.equal(createHash('sha256').update(bytes).digest('hex'),
    '31542164a8fdd76437a0518728ac04fe55ae4b6d14336e92990926bdee32ab96');
});
for (const page of ['index','home','register','claim','manual','admin','reviews']) {
  test(`${page} uses the shared logo, icon and responsive stylesheet`, () => {
    const html=readFileSync(new URL(`${page}.html`,portal),'utf8');
    assert.match(html, /class="brand-logo"[^>]*src="\/assets\/site-logo.jpg\?v=20261029"/);
    assert.match(html, /rel="icon"[^>]*href="\/assets\/site-logo.jpg\?v=20261029"/);
    assert.match(html, /href="\/brand.css\?v=20261029"/);
  });
}
