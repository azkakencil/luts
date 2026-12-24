const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'gen-lang-client-0999199154';
const DATABASE_ID = 'ai-studio-android-lutstudi-41f5b64c-47e0-4c6d-b15b-0cbdf823883f';

function validLutPayload(publisherUid, overrides = {}) {
  return {
    publisherUid,
    name: 'Senja Horizon',
    description: 'Kontras lembut dengan sorotan emas.',
    category: 'CINEMATIC',
    tags: ['sinematik', 'sore'],
    author: 'LutStudio Admin',
    license: 'CC0',
    gridSize: 17,
    fileSizeBytes: 138420,
    format: 'CUBE',
    inputProfile: 'STANDARD',
    recommendedIntensity: 82,
    version: 1,
    sha256: '0123456789abcdef0123456789abcdef',
    previewSample: 'LANDSCAPE',
    hidden: false,
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
    ...overrides
  };
}

test('LutStudio Firestore security rules', async (t) => {
  const rules = fs.readFileSync('firestore.rules', 'utf8');
  const testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
      rules
    }
  });
  t.after(() => testEnv.cleanup());

  const adminCtx = testEnv.authenticatedContext('admin-uid', {
    email: 'kholifsmartgadget@gmail.com',
    email_verified: true
  });
  const unverifiedAdminCtx = testEnv.authenticatedContext('spoof-uid', {
    email: 'kholifsmartgadget@gmail.com',
    email_verified: false
  });
  const userCtx = testEnv.authenticatedContext('user-uid', {
    email: 'creator@example.com',
    email_verified: true
  });

  await t.test('verified admin can create, read, update, delete valid LUT', async () => {
    const db = adminCtx.firestore();
    const ref = db.collection('luts').doc('senja_1');
    await assertSucceeds(ref.set(validLutPayload('admin-uid')));
    await assertSucceeds(ref.get());
    await assertSucceeds(ref.update({ hidden: true, updatedAt: new Date(Date.now() - 500) }));
    await assertSucceeds(ref.delete());
  });

  await t.test('unverified email spoof and regular user cannot write LUTs', async () => {
    await assertFails(
      unverifiedAdminCtx.firestore().collection('luts').doc('spoof_1')
        .set(validLutPayload('spoof-uid'))
    );
    await assertFails(
      userCtx.firestore().collection('luts').doc('user_1')
        .set(validLutPayload('user-uid'))
    );
  });

  await t.test('public users can list only non-hidden LUTs', async () => {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await ctx.firestore().collection('luts').doc('pub_1').set(validLutPayload('admin-uid', { hidden: false }));
      await ctx.firestore().collection('luts').doc('hid_1').set(validLutPayload('admin-uid', { hidden: true }));
    });
    await assertSucceeds(userCtx.firestore().collection('luts').where('hidden', '==', false).get());
    await assertFails(userCtx.firestore().collection('luts').doc('hid_1').get());
  });
});
