// Sends the 6-digit sign-up codes by email through Brevo's HTTP API (free tier: 300 emails a day).
// Set BREVO_API_KEY and MAIL_FROM (a sender address you have verified in Brevo) to switch email verification on.

export class MailError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

/** Email verification is on only when both settings exist, so a server without them keeps working as before. */
export const mailConfigured = (env = process.env) => Boolean(env.BREVO_API_KEY && env.MAIL_FROM);

let override = null;
/** Tests replace the real sender to read the code that would have been emailed. */
export function setMailSenderForTests(fn) { override = fn; }

const hits = new Map(); // ip -> timestamps (best effort per server instance)
/** At most `limit` code emails per hour from one caller, so the daily free quota can't be drained. */
export function allowSend(ip, now = Date.now(), limit = 15) {
  const recent = (hits.get(ip) ?? []).filter((t) => now - t < 3_600_000);
  if (recent.length >= limit) { hits.set(ip, recent); return false; }
  recent.push(now);
  hits.set(ip, recent);
  return true;
}
export function resetMailForTests() { hits.clear(); override = null; }

export async function sendVerificationEmail(to, code, { env = process.env, fetchImpl = fetch } = {}) {
  if (override) return override(to, code);
  let res;
  try {
    res = await fetchImpl('https://api.brevo.com/v3/smtp/email', {
      method: 'POST',
      headers: { 'api-key': env.BREVO_API_KEY, 'content-type': 'application/json', accept: 'application/json' },
      body: JSON.stringify({
        sender: { name: env.MAIL_FROM_NAME || 'PantryPulse', email: env.MAIL_FROM },
        to: [{ email: to }],
        subject: `${code} is your PantryPulse verification code`,
        htmlContent:
          `<div style="font-family:Arial,sans-serif;max-width:420px">` +
          `<h2 style="margin:0 0 8px">Verify your email</h2>` +
          `<p>Enter this code in the PantryPulse app to finish creating your account:</p>` +
          `<p style="font-size:32px;letter-spacing:6px;font-weight:bold;margin:16px 0">${code}</p>` +
          `<p style="color:#666">It expires in 10 minutes. If you didn't ask for it, you can ignore this email.</p></div>`,
      }),
      signal: AbortSignal.timeout(15_000),
    });
  } catch {
    throw new MailError(502, 'mail_failed', 'We could not send the email. Please try again.');
  }
  if (!res.ok) throw new MailError(502, 'mail_failed', 'We could not send the email. Please try again.');
}
