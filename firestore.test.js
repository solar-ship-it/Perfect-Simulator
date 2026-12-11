const { test, describe, before, after, beforeEach } = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');
const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  getDocs,
  query,
  orderBy,
  limit,
  serverTimestamp,
} = require('firebase/firestore');

const PROJECT_ID = 'gen-lang-client-0495136381';
const OWNER_UID = 'user_owner_abc123';
const OTHER_UID = 'user_other_xyz789';

let testEnv;

function pastTimestamp(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureTimestamp(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

function validUserProfile(uid = OWNER_UID) {
  return {
    userId: uid,
    displayName: 'Atikul Islam',
    email: 'atikuldesk@gmail.com',
    createdAt: pastTimestamp(),
    updatedAt: pastTimestamp(),
  };
}

function validProjectPayload(uid = OWNER_UID) {
  return {
    userId: uid,
    name: '3-Phase HT/LT Substation Panel',
    description: '11kV to 415V feeder schematic with PFI bank',
    folder: 'Power Systems',
    componentCount: 14,
    payloadJson: JSON.stringify({ id: 'proj_1', name: '3-Phase HT/LT Substation Panel' }),
    clientUpdatedAt: Date.now(),
    createdAt: pastTimestamp(),
    updatedAt: pastTimestamp(),
  };
}

function validPresetPayload(uid = OWNER_UID) {
  return {
    userId: uid,
    name: '630A MCCB Feeder Preset',
    baseTypeId: 'breaker_mccb',
    categoryName: 'PROTECTION_DISTRIBUTION',
    payloadJson: JSON.stringify({ id: 'preset_1', name: '630A MCCB Feeder Preset' }),
    createdAt: pastTimestamp(),
    updatedAt: pastTimestamp(),
  };
}

describe('Perfect Simulator Firestore Security Rules', () => {
  before(async () => {
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        rules: fs.readFileSync('firestore.rules', 'utf8'),
        host: '127.0.0.1',
        port: 8085,
      },
    });
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  test('denies all unauthenticated reads and writes including global catch-all', async () => {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      const adminDb = ctx.firestore();
      await setDoc(doc(adminDb, `users/${OWNER_UID}`), validUserProfile());
      await setDoc(doc(adminDb, `users/${OWNER_UID}/projects/proj_1`), validProjectPayload());
      await setDoc(doc(adminDb, `users/${OWNER_UID}/presets/preset_1`), validPresetPayload());
    });

    const unauthDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(getDoc(doc(unauthDb, `users/${OWNER_UID}`)));
    await assertFails(getDoc(doc(unauthDb, `users/${OWNER_UID}/projects/proj_1`)));
    await assertFails(getDocs(collection(unauthDb, `users/${OWNER_UID}/projects`)));
    await assertFails(getDoc(doc(unauthDb, `users/${OWNER_UID}/presets/preset_1`)));
    await assertFails(getDocs(collection(unauthDb, `users/${OWNER_UID}/presets`)));
    await assertFails(setDoc(doc(unauthDb, `users/${OWNER_UID}/projects/proj_new`), validProjectPayload()));
    await assertFails(getDoc(doc(unauthDb, 'public/config')));
    await assertFails(setDoc(doc(unauthDb, 'public/config'), { test: true }));
  });

  test('user profile allows owner get/create/partial-update but blocks list, delete, and cross-user access', async () => {
    const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: 'owner@example.com' }).firestore();
    const otherDb = testEnv.authenticatedContext(OTHER_UID, { email: 'other@example.com' }).firestore();

    await assertSucceeds(setDoc(doc(ownerDb, `users/${OWNER_UID}`), validUserProfile(OWNER_UID)));
    const snap = await assertSucceeds(getDoc(doc(ownerDb, `users/${OWNER_UID}`)));
    assert.strictEqual(snap.data().email, 'atikuldesk@gmail.com');

    await assertSucceeds(updateDoc(doc(ownerDb, `users/${OWNER_UID}`), {
      displayName: 'MD Atikul Islam',
      updatedAt: serverTimestamp(),
    }));

    // Listing users collection is forbidden
    await assertFails(getDocs(collection(ownerDb, 'users')));
    // Deleting own profile is forbidden
    await assertFails(deleteDoc(doc(ownerDb, `users/${OWNER_UID}`)));
    // Cross-user read/write blocked
    await assertFails(getDoc(doc(otherDb, `users/${OWNER_UID}`)));
    await assertFails(setDoc(doc(otherDb, `users/${OWNER_UID}`), validUserProfile(OWNER_UID)));
    await assertFails(updateDoc(doc(otherDb, `users/${OWNER_UID}`), { displayName: 'Hack', updatedAt: serverTimestamp() }));
    // Tampering userId or createdAt blocked
    await assertFails(updateDoc(doc(ownerDb, `users/${OWNER_UID}`), {
      userId: OTHER_UID,
      updatedAt: serverTimestamp(),
    }));
    await assertFails(updateDoc(doc(ownerDb, `users/${OWNER_UID}`), {
      createdAt: pastTimestamp(5000),
      updatedAt: serverTimestamp(),
    }));
    // Shadow field rejected on create
    await assertFails(setDoc(doc(otherDb, `users/${OTHER_UID}`), {
      ...validUserProfile(OTHER_UID),
      role: 'admin',
    }));
  });

  test('projects subcollection allows owner CRUD, ordered listing, and partial updates matching Kotlin layer', async () => {
    const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
    const projectRef = doc(ownerDb, `users/${OWNER_UID}/projects/proj_alpha-1`);

    await assertSucceeds(setDoc(projectRef, {
      ...validProjectPayload(OWNER_UID),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }));

    const got = await assertSucceeds(getDoc(projectRef));
    assert.strictEqual(got.exists(), true);
    assert.strictEqual(got.data().name, '3-Phase HT/LT Substation Panel');

    // Ordered list query matching Kotlin CloudCircuitRepository
    const q = query(
      collection(ownerDb, `users/${OWNER_UID}/projects`),
      orderBy('updatedAt', 'desc'),
      limit(100)
    );
    const listSnap = await assertSucceeds(getDocs(q));
    assert.strictEqual(listSnap.size, 1);

    // Partial update matching Kotlin updateMap
    await assertSucceeds(updateDoc(projectRef, {
      name: 'Updated HT/LT Panel',
      description: 'Updated breaker ratings',
      folder: 'HT & LT Panels',
      componentCount: 16,
      payloadJson: JSON.stringify({ id: 'proj_alpha-1', name: 'Updated HT/LT Panel' }),
      clientUpdatedAt: Date.now(),
      updatedAt: serverTimestamp(),
    }));

    await assertSucceeds(deleteDoc(projectRef));
  });

  test('projects subcollection rejects cross-user access, shadow fields, bad types/bounds, and immutable tampering', async () => {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `users/${OWNER_UID}/projects/proj_1`), validProjectPayload(OWNER_UID));
    });

    const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
    const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

    // Cross-user isolation
    await assertFails(getDoc(doc(otherDb, `users/${OWNER_UID}/projects/proj_1`)));
    await assertFails(getDocs(collection(otherDb, `users/${OWNER_UID}/projects`)));
    await assertFails(setDoc(doc(otherDb, `users/${OWNER_UID}/projects/proj_2`), validProjectPayload(OWNER_UID)));
    await assertFails(updateDoc(doc(otherDb, `users/${OWNER_UID}/projects/proj_1`), { name: 'Stolen', updatedAt: serverTimestamp() }));
    await assertFails(deleteDoc(doc(otherDb, `users/${OWNER_UID}/projects/proj_1`)));

    // Path-field userId mismatch
    await assertFails(setDoc(doc(ownerDb, `users/${OWNER_UID}/projects/proj_bad_uid`), validProjectPayload(OTHER_UID)));

    // Shadow / ghost field or forbidden @DocumentId 'id' field in payload
    await assertFails(setDoc(doc(ownerDb, `users/${OWNER_UID}/projects/proj_shadow`), {
      ...validProjectPayload(OWNER_UID),
      id: 'proj_shadow',
    }));
    await assertFails(updateDoc(doc(ownerDb, `users/${OWNER_UID}/projects/proj_1`), {
      shadowField: 'evil',
      updatedAt: serverTimestamp(),
    }));

    // Empty name, negative componentCount, oversized name, empty payloadJson
    await assertFails(setDoc(doc(ownerDb, `users/${OWNER_UID}/projects/proj_empty_name`), {
      ...validProjectPayload(OWNER_UID),
      name: '',
    }));
    await assertFails(setDoc(doc(ownerDb, `users/${OWNER_UID}/projects/proj_long_name`), {
      ...validProjectPayload(OWNER_UID),
      name: 'X'.repeat(161),
    }));
    await assertFails(setDoc(doc(ownerDb, `users/${OWNER_UID}/projects/proj_neg_count`), {
      ...validProjectPayload(OWNER_UID),
      componentCount: -1,
    }));
    await assertFails(setDoc(doc(ownerDb, `users/${OWNER_UID}/projects/proj_bad_json`), {
      ...validProjectPayload(OWNER_UID),
      payloadJson: 'x',
    }));

    // Invalid document ID characters
    await assertFails(setDoc(doc(ownerDb, `users/${OWNER_UID}/projects/bad id with spaces`), validProjectPayload(OWNER_UID)));

    // Future timestamps rejected
    await assertFails(setDoc(doc(ownerDb, `users/${OWNER_UID}/projects/proj_future`), {
      ...validProjectPayload(OWNER_UID),
      createdAt: futureTimestamp(),
      updatedAt: futureTimestamp(),
    }));

    // Immutable createdAt and userId tampering on update rejected
    await assertFails(updateDoc(doc(ownerDb, `users/${OWNER_UID}/projects/proj_1`), {
      createdAt: pastTimestamp(99999),
      updatedAt: serverTimestamp(),
    }));
    await assertFails(updateDoc(doc(ownerDb, `users/${OWNER_UID}/projects/proj_1`), {
      userId: OTHER_UID,
      updatedAt: serverTimestamp(),
    }));
  });

  test('presets subcollection enforces owner CRUD, schema bounds, and cross-user isolation', async () => {
    const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
    const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
    const presetRef = doc(ownerDb, `users/${OWNER_UID}/presets/preset_1`);

    await assertSucceeds(setDoc(presetRef, {
      ...validPresetPayload(OWNER_UID),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }));
    await assertSucceeds(getDocs(collection(ownerDb, `users/${OWNER_UID}/presets`)));
    await assertSucceeds(updateDoc(presetRef, {
      name: '800A MCCB Preset',
      updatedAt: serverTimestamp(),
    }));

    await assertFails(getDoc(doc(otherDb, `users/${OWNER_UID}/presets/preset_1`)));
    await assertFails(deleteDoc(doc(otherDb, `users/${OWNER_UID}/presets/preset_1`)));
    await assertFails(updateDoc(presetRef, {
      extraField: 123,
      updatedAt: serverTimestamp(),
    }));

    await assertSucceeds(deleteDoc(presetRef));
  });
});
