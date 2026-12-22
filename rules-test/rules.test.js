// Proves firestore.rules does what the app relies on, against the real Firestore emulator.
// Runs in GitHub Actions (rules-test job). No real Firebase project or data is touched.
import { test, before, after, beforeEach } from 'node:test';
import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import firebase from 'firebase/compat/app';
import 'firebase/compat/firestore';

const ts = () => firebase.firestore.FieldValue.serverTimestamp();
let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-familyhq',
    firestore: { rules: readFileSync('../firestore.rules', 'utf8'), host: '127.0.0.1', port: 8080 },
  });
});
after(async () => { await env.cleanup(); });

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc('families/f1').set({ name: 'Test', joinCode: 'ABC234', parentUids: ['mom'] });
    await db.doc('joinCodes/ABC234').set({ familyId: 'f1' });
    await db.doc('families/f1/members/kid1').set({ name: 'Kid', role: 'kid' });
    await db.doc('families/f1/completions/c1').set({ kidId: 'kid1', cents: 25, status: 'pending', title: 'Bed' });
    await db.doc('families/f2').set({ name: 'Other', joinCode: 'XYZ789', parentUids: ['stranger'] });
  });
});

const mom = () => env.authenticatedContext('mom').firestore();
const pay = (db, cid, cents = 25, kid = 'kid1') => {
  const b = db.batch();
  b.update(db.doc(`families/f1/completions/${cid}`), { status: 'approved' });
  b.set(db.doc(`families/f1/ledger/pay_${cid}`), { kidId: kid, cents, reason: 'Bed', completionId: cid, byUid: 'mom', at: ts() });
  return b.commit();
};

test('a parent approves a check-off together with its payment', async () => {
  await assertSucceeds(pay(mom(), 'c1'));
});

test('the same check-off can never be paid twice', async () => {
  await assertSucceeds(pay(mom(), 'c1'));
  const db = mom();
  await assertFails(db.doc('families/f1/ledger/pay_c1').set({ kidId: 'kid1', cents: 25, reason: 'Bed', completionId: 'c1', byUid: 'mom', at: ts() }));
});

test('a payment must match the check-off amount', async () => {
  await assertFails(pay(mom(), 'c1', 9999));
});

test('approving without a payment is refused', async () => {
  await assertFails(mom().doc('families/f1/completions/c1').update({ status: 'approved' }));
});

test('an approved check-off can never go back to waiting or rejected', async () => {
  await assertSucceeds(pay(mom(), 'c1'));
  await assertFails(mom().doc('families/f1/completions/c1').update({ status: 'pending' }));
  await assertFails(mom().doc('families/f1/completions/c1').update({ status: 'rejected' }));
});

test('rejected work can be sent again', async () => {
  await assertSucceeds(mom().doc('families/f1/completions/c1').update({ status: 'rejected' }));
  await assertSucceeds(mom().doc('families/f1/completions/c1').set({ kidId: 'kid1', cents: 25, status: 'pending', title: 'Bed' }));
});

test('an accidental tap can be taken back while it is still waiting', async () => {
  await assertSucceeds(mom().doc('families/f1/completions/c1').delete());
});

test('an approved, paid step cannot be taken back', async () => {
  await assertSucceeds(pay(mom(), 'c1'));
  await assertFails(mom().doc('families/f1/completions/c1').delete());
});

test('a paid step cannot be created already approved', async () => {
  await assertFails(mom().doc('families/f1/completions/c2').set({ kidId: 'kid1', cents: 25, status: 'approved' }));
});

test('a free Ready to Go item is done at once and can be un-checked', async () => {
  const ref = mom().doc('families/f1/completions/r1');
  await assertSucceeds(ref.set({ kidId: 'kid1', cents: 0, status: 'approved', title: 'Backpack' }));
  await assertSucceeds(ref.delete());
});

test('spending and bonuses are recorded with the right shape', async () => {
  const ledger = mom().collection('families/f1/ledger');
  await assertSucceeds(ledger.add({ kidId: 'kid1', cents: -500, reason: 'Five Below', byUid: 'mom', at: ts() }));
  await assertFails(ledger.add({ kidId: 'ghost', cents: -500, reason: 'x', byUid: 'mom', at: ts() }));
  await assertFails(ledger.add({ kidId: 'kid1', cents: 2.5, reason: 'x', byUid: 'mom', at: ts() }));
  await assertFails(ledger.add({ kidId: 'kid1', cents: 100, reason: 'x', byUid: 'someoneElse', at: ts() }));
  await assertFails(ledger.add({ kidId: 'kid1', cents: 100, reason: 'x', byUid: 'mom', at: ts(), extra: true }));
});

test('money entries can never be changed or deleted', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc('families/f1/ledger/e1').set({ kidId: 'kid1', cents: 100, reason: 'x', byUid: 'mom' });
  });
  await assertFails(mom().doc('families/f1/ledger/e1').update({ cents: 99999 }));
  await assertFails(mom().doc('families/f1/ledger/e1').delete());
});

test('another family cannot read or write this one', async () => {
  const s = env.authenticatedContext('stranger').firestore();
  await assertFails(s.doc('families/f1').get());
  await assertFails(s.doc('families/f1/members/kid1').get());
  await assertFails(s.collection('families/f1/ledger').add({ kidId: 'kid1', cents: 100, reason: 'x', byUid: 'stranger', at: ts() }));
});

test('signed-out phones see nothing', async () => {
  const anon = env.unauthenticatedContext().firestore();
  await assertFails(anon.doc('families/f1').get());
});

test('joining needs the current code, and a new code shuts out the old one', async () => {
  const dad = env.authenticatedContext('dad').firestore();
  const join = (code) => {
    const b = dad.batch();
    b.set(dad.doc('families/f1/joins/dad'), { code });
    b.update(dad.doc('families/f1'), { parentUids: firebase.firestore.FieldValue.arrayUnion('dad') });
    return b.commit();
  };
  await assertFails(join('WRONG1'));
  // Mom makes a new code; the old one stops working.
  const m = mom();
  const b = m.batch();
  b.delete(m.doc('joinCodes/ABC234'));
  b.set(m.doc('joinCodes/NEW456'), { familyId: 'f1' });
  b.update(m.doc('families/f1'), { joinCode: 'NEW456' });
  await assertSucceeds(b.commit());
  await assertFails(join('ABC234'));
  await assertSucceeds(join('NEW456'));
});

test('a parent can remove another parent', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc('families/f1').update({ parentUids: ['mom', 'dad'] });
    await ctx.firestore().doc('families/f1/joins/dad').set({ code: 'ABC234' });
  });
  const m = mom();
  const b = m.batch();
  b.update(m.doc('families/f1'), { parentUids: firebase.firestore.FieldValue.arrayRemove('dad'), joinCode: 'NEW456' });
  b.delete(m.doc('families/f1/joins/dad'));
  b.delete(m.doc('joinCodes/ABC234'));
  b.set(m.doc('joinCodes/NEW456'), { familyId: 'f1' });
  await assertSucceeds(b.commit());
  const dad = env.authenticatedContext('dad').firestore();
  await assertFails(dad.doc('families/f1').get());
});
