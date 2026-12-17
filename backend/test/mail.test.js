import test from 'node:test';
import assert from 'node:assert/strict';
import { MailError, allowSend, mailConfigured, resetMailForTests, sendVerificationEmail } from '../src/mail.js';

test.beforeEach(() => resetMailForTests());

test('verification is switched on only when both settings exist', () => {
  assert.equal(mailConfigured({}), false);
  assert.equal(mailConfigured({ BREVO_API_KEY: 'k' }), false);
  assert.equal(mailConfigured({ BREVO_API_KEY: 'k', MAIL_FROM: 'me@gmail.com' }), true);
});

test('sends the code through Brevo with the key in a header', async () => {
  let seen;
  await sendVerificationEmail('user@gmail.com', '123456', {
    env: { BREVO_API_KEY: 'secret', MAIL_FROM: 'me@gmail.com' },
    fetchImpl: async (url, init) => { seen = { url, init, body: JSON.parse(init.body) }; return { ok: true, status: 201 }; },
  });
  assert.equal(seen.url, 'https://api.brevo.com/v3/smtp/email');
  assert.equal(seen.init.headers['api-key'], 'secret');
  assert.deepEqual(seen.body.to, [{ email: 'user@gmail.com' }]);
  assert.equal(seen.body.sender.email, 'me@gmail.com');
  assert.ok(seen.body.htmlContent.includes('123456'));
  assert.ok(!JSON.stringify(seen.body).includes('secret'));
});

test('reports a failed send without leaking provider details', async () => {
  await assert.rejects(
    sendVerificationEmail('a@gmail.com', '000000', { env: { BREVO_API_KEY: 'k', MAIL_FROM: 'm@x.com' }, fetchImpl: async () => ({ ok: false, status: 401 }) }),
    (e) => e instanceof MailError && e.status === 502 && !/401/.test(e.message),
  );
});

test('limits how many codes one caller can request per hour', () => {
  for (let i = 0; i < 15; i++) assert.equal(allowSend('1.1.1.1', 1000), true);
  assert.equal(allowSend('1.1.1.1', 1000), false);
  assert.equal(allowSend('1.1.1.1', 1000 + 3_600_001), true);
});
