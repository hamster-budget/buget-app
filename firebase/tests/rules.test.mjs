import { after, before, beforeEach, test } from 'node:test';
import { readFileSync } from 'node:fs';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import { setLogLevel } from 'firebase/app';

// 거부를 확인하는 쓰기마다 SDK가 경고를 찍어 결과가 묻힌다.
setLogLevel('error');

let env;
let alice;
let bob;
let anon;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-salary-ledger',
    firestore: {
      rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8'),
    },
  });
  alice = env.authenticatedContext('alice').firestore();
  bob = env.authenticatedContext('bob').firestore();
  anon = env.unauthenticatedContext().firestore();
});
beforeEach(() => env.clearFirestore());
after(() => env.cleanup());

const settings = { salary: 2400000, payday: 25, savings: 600000 };
const validTx = {
  amount: 41000,
  merchantRaw: '(주)우아한형제들',
  merchantName: '배달의민족',
  merchantKey: '우아한형제들',
  occurredAt: new Date(2026, 11, 20, 12, 30),
  category: 'food',
  source: 'card',
  sourcePackage: 'com.samsung.android.messaging',
  paymentMethod: 'card',
  issuer: '신한카드',
  status: 'normal',
  reviewReason: null,
  fixedId: null,
  memo: null,
  rawText: '[Web발신] 신한카드 승인 41,000원',
  notifWhen: 1797737400000,
  updatedAt: new Date(2026, 11, 20, 12, 31),
  cancelPackage: null,
  cancelWhen: null,
  cancelledAt: null,
};
const validFixed = { name: '월세', amount: 500000, dayOfMonth: 25, merchantKey: null, active: true };
const fixedItem = { fixedId: 'f1', name: '월세', amount: 500000, dayOfMonth: 25 };
const extraIncome = { id: 'e1', name: '상여금', amount: 300000, toSavings: 100000 };
const validPeriod = {
  start: '2026-12-25',
  end: '2027-01-24',
  salary: 2400000,
  savings: 600000,
  fixedItems: [fixedItem],
  extraIncomes: [extraIncome],
};

const tx = (db, id = 't1') => db.doc(`users/alice/transactions/${id}`);
const without = (obj, key) => {
  const copy = { ...obj };
  delete copy[key];
  return copy;
};
// 좋은 값은 통과하고 나쁜 값은 모두 거부되는지 본다. 나쁜 값마다 문서를 따로 쓴다.
const rejectsEach = async (ref, base, badPatches) => {
  for (const patch of badPatches) {
    await assertFails(ref.set({ ...base, ...patch }));
  }
};

test('owner can write and read own settings', async () => {
  await assertSucceeds(alice.doc('users/alice').set({ ...settings, createdAt: new Date() }));
  await assertSucceeds(alice.doc('users/alice').get());
});

test('other user cannot read or write', async () => {
  await assertFails(bob.doc('users/alice').get());
  await assertFails(tx(bob).get());
  await assertFails(tx(bob).set(validTx));
});

test('signed-out user cannot read or write', async () => {
  await assertFails(anon.doc('users/alice').get());
  await assertFails(anon.doc('users/alice').set(settings));
});

test('unknown top-level collection is denied', async () => {
  await assertFails(alice.doc('other/x').set({ a: 1 }));
});

test('valid transaction is accepted', async () => {
  await assertSucceeds(tx(alice).set(validTx));
});

test('transaction with extra field is rejected', async () => {
  await assertFails(tx(alice).set({ ...validTx, admin: true }));
});

test('transaction amount must be a positive int', async () => {
  await rejectsEach(tx(alice), validTx, [
    { amount: 0 },
    { amount: -1 },
    { amount: '41000' },
    { amount: 1000000000 },
    { amount: 41000.5 },
  ]);
});

test('needs_review transaction may have zero amount', async () => {
  const review = { ...validTx, amount: 0, status: 'needs_review', reviewReason: 'foreign_currency' };
  await assertSucceeds(tx(alice).set(review));
  await assertFails(tx(alice).set({ ...review, amount: -1 }));
  // -0은 실수로 저장된다. 금액은 정수만 받는다.
  await assertFails(tx(alice).set({ ...review, amount: -0 }));
});

test('transaction enums are validated', async () => {
  await rejectsEach(tx(alice), validTx, [
    { category: 'hack' },
    { status: 'done' },
    { source: 'api' },
    { paymentMethod: 'crypto' },
    { reviewReason: 'because' },
  ]);
});

// Rust는 원문을 글자 수 2000으로 막고 규칙은 UTF-16 단위로 센다. 이모지는 한 글자가 두 단위다.
test('rawText longer than 2000 characters is rejected', async () => {
  await assertFails(tx(alice).set({ ...validTx, rawText: 'a'.repeat(4001) }));
  await assertFails(tx(alice).set({ ...validTx, rawText: '😀'.repeat(2001) }));
  await assertSucceeds(tx(alice).set({ ...validTx, rawText: '😀'.repeat(2000) }));
  await assertSucceeds(tx(alice).set({ ...validTx, rawText: '가'.repeat(2000) }));
});

test('settings bounds are validated', async () => {
  await rejectsEach(alice.doc('users/alice'), settings, [
    { payday: 0 },
    { payday: 32 },
    { salary: 0 },
    { savings: -1 },
    { savings: 2400001 },
  ]);
  await assertSucceeds(alice.doc('users/alice').set({ ...settings, savings: 2400000 }));
});

test('period with too many fixed items is rejected', async () => {
  const ref = alice.doc('users/alice/periods/2026-12-25');
  await assertFails(ref.set({ ...validPeriod, fixedItems: Array(51).fill(fixedItem) }));
  await assertSucceeds(ref.set({ ...validPeriod, fixedItems: Array(50).fill(fixedItem) }));
});

test('merchant rule category is validated', async () => {
  const ref = alice.doc('users/alice/merchantRules/스타벅스');
  await assertSucceeds(ref.set({ category: 'food' }));
  await assertFails(ref.set({ category: 'x' }));
});

// 여기부터는 계획의 13개에 없는 경우다.

test('transaction missing a field is rejected', async () => {
  for (const key of Object.keys(validTx)) {
    await assertFails(tx(alice).set(without(validTx, key)));
  }
});

test('transaction field types and lengths are validated', async () => {
  await rejectsEach(tx(alice), validTx, [
    { merchantRaw: 'a'.repeat(101) },
    { merchantName: 'a'.repeat(101) },
    { merchantKey: 'a'.repeat(101) },
    { memo: 'a'.repeat(201) },
    { issuer: 'a'.repeat(21) },
    { sourcePackage: 'a'.repeat(101) },
    { merchantName: 5 },
    { occurredAt: '2026-12-20' },
    { updatedAt: null },
    { notifWhen: '1797737400000' },
    { fixedId: 7 },
  ]);
  await assertSucceeds(
    tx(alice).set({ ...validTx, merchantName: 'a'.repeat(100), memo: 'a'.repeat(200), issuer: 'a'.repeat(20) }),
  );
});

test('cancelled transaction keeps its cancel record', async () => {
  const cancelled = {
    ...validTx,
    status: 'cancelled',
    cancelPackage: 'com.samsung.android.messaging',
    cancelWhen: 1797741000000,
    cancelledAt: new Date(2026, 11, 20, 13, 30),
  };
  await assertSucceeds(tx(alice).set(cancelled));
  await rejectsEach(tx(alice), cancelled, [
    { cancelledAt: '2026-12-20' },
    { cancelWhen: '1797741000000' },
    { cancelPackage: 'a'.repeat(101) },
    { amount: 0 },
  ]);
});

test('update is validated like create', async () => {
  await assertSucceeds(tx(alice).set(validTx));
  await assertSucceeds(tx(alice).update({ category: 'cafe_snack', memo: '점심' }));
  await assertFails(tx(alice).update({ category: 'hack' }));
  await assertFails(tx(alice).update({ admin: true }));
});

test('settings are validated on merge and without createdAt', async () => {
  const ref = alice.doc('users/alice');
  await assertSucceeds(ref.set(settings));
  await assertSucceeds(ref.set({ salary: 2500000 }, { merge: true }));
  await assertFails(ref.set({ salary: 0 }, { merge: true }));
  await assertFails(ref.set({ admin: true }, { merge: true }));
  await rejectsEach(ref, settings, [
    { createdAt: 'today' },
    { salary: 1000000000 },
    { savings: 1000000000 },
    { payday: 25.5 },
    { salary: '2400000' },
  ]);
  await assertFails(ref.set(without(settings, 'payday')));
});

test('fixed expense fields are validated', async () => {
  const ref = alice.doc('users/alice/fixedExpenses/f1');
  await assertSucceeds(ref.set(validFixed));
  await assertSucceeds(ref.set({ ...validFixed, name: '가'.repeat(40), merchantKey: '넷플릭스' }));
  await rejectsEach(ref, validFixed, [
    { name: 'a'.repeat(41) },
    { name: 5 },
    { amount: 0 },
    { amount: 1000000000 },
    { dayOfMonth: 0 },
    { dayOfMonth: 32 },
    { merchantKey: 'a'.repeat(101) },
    { active: 'yes' },
    { admin: true },
  ]);
  await assertFails(ref.set(without(validFixed, 'merchantKey')));
});

test('period fields are validated', async () => {
  const ref = alice.doc('users/alice/periods/2026-12-25');
  await assertSucceeds(ref.set(validPeriod));
  await assertSucceeds(ref.set({ ...validPeriod, fixedItems: [], extraIncomes: Array(20).fill(extraIncome) }));
  await rejectsEach(ref, validPeriod, [
    { start: '2026-12-26' },
    { end: '2027/01/24' },
    { end: '2026-12-24' },
    { end: '2027-01-32' },
    { end: '2027-13-01' },
    { end: '2027-01-00' },
    { salary: 0 },
    { savings: -1 },
    { fixedItems: 'none' },
    { extraIncomes: Array(21).fill(extraIncome) },
    { admin: true },
  ]);
  await assertFails(ref.set(without(validPeriod, 'extraIncomes')));
  await assertFails(alice.doc('users/alice/periods/latest').set({ ...validPeriod, start: 'latest' }));
  await assertFails(alice.doc('users/alice/periods/2026-13-45').set({ ...validPeriod, start: '2026-13-45', end: '2026-13-46' }));
});

test('merchant rule has only a category', async () => {
  const ref = alice.doc('users/alice/merchantRules/스타벅스');
  await assertFails(ref.set({ category: 'food', admin: true }));
  await assertFails(ref.set({}));
});

test('owner can list and delete, other user cannot', async () => {
  await assertSucceeds(tx(alice).set(validTx));
  await assertSucceeds(alice.collection('users/alice/transactions').get());
  await assertFails(bob.collection('users/alice/transactions').get());
  await assertFails(anon.collection('users/alice/transactions').get());
  await assertFails(bob.collectionGroup('transactions').get());
  await assertFails(tx(bob).delete());
  await assertFails(tx(anon).delete());
  await assertSucceeds(tx(alice).delete());
});

test('unknown paths under own user are denied', async () => {
  await assertFails(alice.doc('users/alice/other/x').set({ a: 1 }));
  await assertFails(alice.doc('users/alice/other/x').get());
  await assertFails(alice.doc('users/alice/transactions/t1/sub/x').set({ a: 1 }));
});
