import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import test from 'node:test';
const root=new URL('../../',import.meta.url);
const read=p=>readFileSync(new URL(p,root),'utf8');
const target='https://beian.mps.gov.cn/#/query/webSearch?code=33010602015070';
for(const page of ['index','home','register','claim','manual','admin','reviews']) {
 test(`${page}: both filings, same-origin icon and safe link`,()=>{
  const html=read(`portal/${page}.html`);
  assert.equal(html.split('浙公网安备33010602015070号').length-1,1);
  assert.match(html,/浙ICP备2026087238号-1/);
  const link=html.match(/<a\b[^>]*href="https:\/\/beian\.mps\.gov\.cn\/[^>]*>[\s\S]*?<\/a>/)?.[0];
  assert.ok(link?.includes(`href="${target}"`));
  assert.match(link,/target="_blank"/);assert.match(link,/rel="noopener noreferrer"/);
  assert.match(link,/src="\/assets\/public-security-beian.png"/);
  assert.match(link,/alt="" aria-hidden="true"/);
  assert.match(html,/href="\/filing.css\?v=20261103"/);
 });
}
test('React shared footer covers both login and main screens',()=>{
 const app=read('frontend/src/App.jsx'),component=read('frontend/src/FilingLinks.jsx');
 assert.equal((app.match(/<FilingLinks \/>/g)||[]).length,2);
 assert.ok(component.includes(target));assert.match(component,/浙公网安备33010602015070号/);
 assert.match(component,/浙ICP备2026087238号-1/);
 assert.match(component,/import icon from "\.\.\/\.\.\/portal\/assets\/public-security-beian.png"/);
 assert.match(component,/alt="" aria-hidden="true"/);
});
test('official icon bytes and wrapping stylesheet',()=>{
 const b=readFileSync(new URL('portal/assets/public-security-beian.png',root));
 assert.equal(b.subarray(0,8).toString('hex'),'89504e470d0a1a0a');
 assert.equal(createHash('sha256').update(b).digest('hex'),'d76f91abf96e543c4dd4fa49960dbfc433c721ee0c23a732a7383991f9900426');
 const css=read('portal/filing.css');assert.match(css,/flex-wrap:wrap/);assert.match(css,/align-items:center/);
});
