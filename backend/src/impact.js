// Community impact numbers: how much food has been rescued through giveaways, by whom, and how it is trending.
// Weights are ESTIMATES: donors type quantities as free text ("2 kg", "3 loaves"), so we read what we can and
// otherwise assume an average item. The app shows the assumptions next to the numbers.

export const MEAL_KG = 0.4;          // one meal is about 400 g of food (a common rule of thumb)
const DEFAULT_ITEM_KG = 0.4;         // used when a quantity has no weight, e.g. "3 packs"
const MAX_LISTING_KG = 50;           // ignore typos like "1000 kg"
const DEFAULT_VALUE_PER_KG = 100;    // rough average shop price of food, in the local currency; replace with your own survey figure
const MEALS_PER_PERSON_DAY = 3;
const DAY = 24 * 60 * 60 * 1000;
const WEEK = 7 * DAY;

const UNIT = /(\d+(?:\.\d+)?)\s*(kilograms?|kgs?|grams?|gm|g|millilit(?:re|er)s?|ml|lit(?:re|er)s?|ltr|l)\b/;

function unitFactor(u) {
  if (u.startsWith('kilo') || u.startsWith('kg')) return 1;
  if (u.startsWith('gram') || u === 'gm' || u === 'g' || u === 'ml' || u.startsWith('millilit')) return 0.001;
  return 1; // litres: 1 L of food or drink is about 1 kg
}

const round2 = (n) => Math.round(n * 100) / 100;

/** Estimated kilograms in one giveaway from its free-text quantity. */
export function estimateKg(quantityText) {
  const text = String(quantityText ?? '').toLowerCase().replace(',', '.');
  let kg;
  const w = UNIT.exec(text);
  if (w) {
    kg = Number(w[1]) * unitFactor(w[2]);
  } else {
    const n = /(\d+(?:\.\d+)?)/.exec(text);
    let count = n ? Number(n[1]) : 1;
    if (/dozen/.test(text)) count = (n ? count : 1) * 12;
    kg = count * DEFAULT_ITEM_KG;
  }
  return round2(Math.min(Math.max(kg, 0.05), MAX_LISTING_KG));
}

const empty = () => ({ items: 0, kg: 0, meals: 0 });
function add(bucket, kg) { bucket.items += 1; bucket.kg += kg; }
const finish = (valuePerKg) => (b) => ({ items: b.items, kg: round2(b.kg), meals: Math.round(b.kg / MEAL_KG), value: Math.round(b.kg * valuePerKg) });

/**
 * rows: listings with { status, donor_id, claimed_by_user_id, created_at, picked_up_at, quantity_text }.
 * Returns community totals, the last 30 days against the 30 before (for before/after evidence), 12 weekly buckets,
 * and the signed-in person's own giving and receiving.
 */
export function summarize(rows, { now = Date.now(), userId = null, weeks = 12, valuePerKg = DEFAULT_VALUE_PER_KG, currency = '₹' } = {}) {
  const finish_ = finish(valuePerKg);
  const total = empty(), last30 = empty(), prev30 = empty(), given = empty(), received = empty();
  const weekly = Array.from({ length: weeks }, (_, i) => ({ weekStart: now - (weeks - i) * WEEK, ...empty() }));
  const donorsEver = new Set(), donors30 = new Set();
  let posted = 0, expired = 0, firstRescue = null;

  for (const r of rows) {
    posted += 1;
    donorsEver.add(r.donor_id);
    if (now - r.created_at < 30 * DAY) donors30.add(r.donor_id);
    if (r.status === 'expired') expired += 1;
    if (r.status !== 'picked_up' || r.picked_up_at == null) continue;

    const kg = estimateKg(r.quantity_text);
    add(total, kg);
    if (firstRescue == null || r.picked_up_at < firstRescue) firstRescue = r.picked_up_at;
    const age = now - r.picked_up_at;
    if (age >= 0 && age < 30 * DAY) add(last30, kg);
    else if (age >= 30 * DAY && age < 60 * DAY) add(prev30, kg);
    const idx = weeks - 1 - Math.floor(age / WEEK);
    if (age >= 0 && idx >= 0 && idx < weeks) { weekly[idx].items += 1; weekly[idx].kg += kg; }
    if (userId && r.donor_id === userId) add(given, kg);
    if (userId && r.claimed_by_user_id === userId) add(received, kg);
  }

  const done = total.items + expired;
  return {
    totals: {
      ...finish_(total),
      peopleFedDay: Math.round(total.kg / MEAL_KG / MEALS_PER_PERSON_DAY),
      posted,
      activeDonors: donors30.size,
      totalDonors: donorsEver.size,
      rescueRate: done ? Math.round((total.items / done) * 100) : null, // % of finished giveaways that were collected
      firstRescueAt: firstRescue,
    },
    last30: finish_(last30),
    previous30: finish_(prev30),
    weekly: weekly.map((w) => ({ weekStart: w.weekStart, items: w.items, kg: round2(w.kg) })),
    mine: { given: finish_(given), received: finish_(received) },
    assumptions: { mealKg: MEAL_KG, defaultItemKg: DEFAULT_ITEM_KG, valuePerKg, currency, mealsPerPersonDay: MEALS_PER_PERSON_DAY },
    generatedAt: now,
  };
}
