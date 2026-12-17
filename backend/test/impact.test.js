import test from 'node:test';
import assert from 'node:assert/strict';
import { estimateKg, summarize } from '../src/impact.js';

const DAY = 24 * 60 * 60 * 1000;

test('reads weights and volumes from free text', () => {
  assert.equal(estimateKg('2 kg'), 2);
  assert.equal(estimateKg('500 g'), 0.5);
  assert.equal(estimateKg('250ml'), 0.25);
  assert.equal(estimateKg('1,5 L'), 1.5);
  assert.equal(estimateKg('Rice 2.5 Kilograms'), 2.5);
});

test('falls back to an average item when there is no weight', () => {
  assert.equal(estimateKg('3 loaves'), 1.2);
  assert.equal(estimateKg('a dozen'), 4.8);
  assert.equal(estimateKg(''), 0.4);
  assert.equal(estimateKg(undefined), 0.4);
});

test('ignores typos such as "1000 kg"', () => {
  assert.equal(estimateKg('1000 kg'), 50);
});

test('counts rescued items, meals, donors and the before/after periods', () => {
  const now = 1_000 * DAY;
  const rows = [
    { status: 'picked_up', donor_id: 'a', claimed_by_user_id: 'x', created_at: now - 3 * DAY, picked_up_at: now - 2 * DAY, quantity_text: '2 kg' },
    { status: 'picked_up', donor_id: 'a', claimed_by_user_id: 'y', created_at: now - 40 * DAY, picked_up_at: now - 39 * DAY, quantity_text: '1 kg' },
    { status: 'picked_up', donor_id: 'b', claimed_by_user_id: 'x', created_at: now - 10 * DAY, picked_up_at: now - 9 * DAY, quantity_text: '500 g' },
    { status: 'expired', donor_id: 'c', claimed_by_user_id: null, created_at: now - 80 * DAY, picked_up_at: null, quantity_text: '1 kg' },
    { status: 'available', donor_id: 'b', claimed_by_user_id: null, created_at: now - DAY, picked_up_at: null, quantity_text: '1 kg' },
  ];
  const s = summarize(rows, { now, userId: 'x' });
  assert.equal(s.totals.items, 3);
  assert.equal(s.totals.kg, 3.5);
  assert.equal(s.totals.meals, Math.round(3.5 / 0.4));
  assert.equal(s.totals.posted, 5);
  assert.equal(s.totals.activeDonors, 2);     // a and b posted in the last 30 days
  assert.equal(s.totals.totalDonors, 3);
  assert.equal(s.totals.rescueRate, 75);      // 3 collected, 1 expired
  assert.equal(s.last30.items, 2);
  assert.equal(s.previous30.items, 1);
  assert.equal(s.mine.received.items, 2);
  assert.equal(s.mine.given.items, 0);
  assert.equal(s.weekly.length, 12);
  assert.equal(s.weekly.reduce((n, w) => n + w.items, 0), 3);
  assert.equal(s.weekly[11].items, 1);        // the pickup two days ago lands in the newest week
  assert.equal(s.totals.value, 350);          // 3.5 kg at the default 100 per kg
  assert.equal(s.totals.peopleFedDay, 3);     // 9 meals is 3 people for a whole day
  assert.equal(s.last30.value, 250);          // 2.5 kg in the last 30 days
  assert.equal(s.mine.received.value, 250);
});

test('an empty community gives zeros, not errors', () => {
  const s = summarize([], { now: 5 * DAY });
  assert.equal(s.totals.items, 0);
  assert.equal(s.totals.rescueRate, null);
  assert.equal(s.mine.given.kg, 0);
});

test('uses your own price per kg and currency', () => {
  const now = 100 * DAY;
  const rows = [{ status: 'picked_up', donor_id: 'a', claimed_by_user_id: 'b', created_at: now - DAY, picked_up_at: now - DAY, quantity_text: '2 kg' }];
  const s = summarize(rows, { now, valuePerKg: 60, currency: 'Rs' });
  assert.equal(s.totals.value, 120);
  assert.equal(s.assumptions.valuePerKg, 60);
  assert.equal(s.assumptions.currency, 'Rs');
  assert.equal(s.assumptions.mealsPerPersonDay, 3);
});
