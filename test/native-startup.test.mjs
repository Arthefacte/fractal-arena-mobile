import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { runInNewContext } from 'node:vm';
const sync = readFileSync(new URL('../scripts/sync-web.mjs', import.meta.url), 'utf8');
const start = sync.indexOf('  html = html.replace(regSW, "");');
const end = sync.indexOf('  // React : rien',start);
assert.ok(start >= 0 && end > start);
function adapt(html) {
  const box = {
    html,
    regSW: /[ \t]*<script src="sw-register\.js\?v=[^"]*"><\/script>\r?\n/,
    echouer: msg => { throw new Error(msg); }
  };
  runInNewContext(sync.slice(start,end),box);
  return box.html;
}
const head = '<script src="startup-progress.js?v=612" data-full-preload></script>\n';
const body = '<section id="fa-startup" aria-labelledby="fa-startup-title" data-total="139">\n';
const scripts = '<script src="preview-preload.js?v=612"></script>\n<script src="sw-register.js?v=612"></script>\n';
test('the app keeps the shared progress and counts native-env without any web worker', () => {
  const out = adapt(head + body + scripts);
  assert.match(out, /src="startup-progress\.js\?v=612"><\/script>/);
  assert.match(out, /data-total="140"/);
  assert.doesNotMatch(out, /data-full-preload|sw-register\.js|preview-preload\.js/);
});
test('break loudly rather than shipping a splash that cannot reach the expected resource count', () => {
  assert.throws(() => adapt(head + body.replace('data-total="139"','') + scripts), /compteur/);
  assert.throws(() => adapt(head.replace('startup-progress','startup-renamed') + body + scripts), /non reconnu/);
});
test('legacy web branches without the shared loader still sync', () => {
  assert.equal(adapt(scripts),'');
});
