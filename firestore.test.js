import { createRequire } from 'node:module';
import { readFileSync } from 'node:fs';
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';

const require = createRequire(import.meta.url);
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing/dist/index.cjs.js');
const {
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  query,
  where,
  serverTimestamp,
  Timestamp
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/firestore');

const PROJECT_ID = 'gen-lang-client-0868578748';
const DATABASE_ID = 'ai-studio-android-minishop-90327d62-cb70-413e-92fd-45c30a4682de';

let testEnv;

function dbFor(context) {
  return context.firestore({ databaseId: DATABASE_ID });
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: '127.0.0.1',
      port: 8085,
      rules: readFileSync('firestore.rules', 'utf8')
    }
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

test('unauthenticated users cannot read or write any protected collection', async () => {
  await testEnv.clearFirestore();
  const unauth = dbFor(testEnv.unauthenticatedContext());

  await assertFails(getDoc(doc(unauth, 'users', 'userA')));
  await assertFails(getDoc(doc(unauth, 'measurement_units', 'piece')));
  await assertFails(getDoc(doc(unauth, 'shop_types', 'grocery')));
  await assertFails(getDoc(doc(unauth, 'app_config', 'contact')));
  await assertFails(getDoc(doc(unauth, 'complaints', 'ticket1')));
  await assertFails(setDoc(doc(unauth, 'users', 'userA'), { email: 'a@b.com' }));
});

test('email spoofing with unverified admin email is rejected; verified admin is allowed', async () => {
  await testEnv.clearFirestore();
  const spoofedAdmin = dbFor(
    testEnv.authenticatedContext('attacker1', {
      email: 'lako65582@gmail.com',
      email_verified: false
    })
  );
  const realAdmin = dbFor(
    testEnv.authenticatedContext('admin1', {
      email: 'lako65582@gmail.com',
      email_verified: true
    })
  );

  await assertFails(
    setDoc(doc(spoofedAdmin, 'shop_types', 'grocery'), {
      name: 'Grocery',
      active: true,
      sortOrder: 1,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  await assertSucceeds(
    setDoc(doc(realAdmin, 'shop_types', 'grocery'), {
      name: 'Grocery',
      active: true,
      sortOrder: 1,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
});

test('user onboarding, profile isolation, and admin activation/deactivation', async () => {
  await testEnv.clearFirestore();
  const userA = dbFor(
    testEnv.authenticatedContext('userA', { email: 'ownerA@shop.com', email_verified: true })
  );
  const userB = dbFor(
    testEnv.authenticatedContext('userB', { email: 'ownerB@shop.com', email_verified: true })
  );
  const admin = dbFor(
    testEnv.authenticatedContext('admin1', { email: 'lako65582@gmail.com', email_verified: true })
  );

  // User A creates own account with valid schema
  await assertSucceeds(
    setDoc(doc(userA, 'users', 'userA'), {
      email: 'ownerA@shop.com',
      ownerName: 'Abebe',
      shopName: 'Abebe Mart',
      shopType: 'Grocery',
      city: 'Addis Ababa',
      phone: '+251911000001',
      status: 'ACTIVE',
      onboardingCompleted: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      lastActiveAt: serverTimestamp()
    })
  );

  // Ghost field or email mismatch or self-INACTIVE rejected
  await assertFails(
    setDoc(doc(userB, 'users', 'userB'), {
      email: 'ownerB@shop.com',
      ownerName: 'B',
      shopName: 'B Mart',
      shopType: 'Grocery',
      city: 'Adama',
      status: 'ACTIVE',
      onboardingCompleted: true,
      isAdmin: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      lastActiveAt: serverTimestamp()
    })
  );

  // User B cannot read User A or list all users
  await assertFails(getDoc(doc(userB, 'users', 'userA')));
  await assertFails(getDocs(collection(userB, 'users')));

  // User A can update allowed shop fields but cannot tamper status or email
  await assertSucceeds(
    updateDoc(doc(userA, 'users', 'userA'), {
      city: 'Bishoftu',
      updatedAt: serverTimestamp(),
      lastActiveAt: serverTimestamp()
    })
  );
  await assertFails(
    updateDoc(doc(userA, 'users', 'userA'), {
      status: 'INACTIVE',
      updatedAt: serverTimestamp(),
      lastActiveAt: serverTimestamp()
    })
  );

  // Admin can list users and deactivate User A
  await assertSucceeds(getDocs(collection(admin, 'users')));
  await assertSucceeds(
    updateDoc(doc(admin, 'users', 'userA'), {
      status: 'INACTIVE',
      updatedAt: serverTimestamp()
    })
  );
  // Deactivated User A cannot self-reactivate
  await assertFails(
    updateDoc(doc(userA, 'users', 'userA'), {
      status: 'ACTIVE',
      updatedAt: serverTimestamp(),
      lastActiveAt: serverTimestamp()
    })
  );
});

test('measurement units, shop categories, and contact config are readable by signed-in users and writable only by admin', async () => {
  await testEnv.clearFirestore();
  const userA = dbFor(
    testEnv.authenticatedContext('userA', { email: 'ownerA@shop.com', email_verified: true })
  );
  const admin = dbFor(
    testEnv.authenticatedContext('admin1', { email: 'lako65582@gmail.com', email_verified: true })
  );

  await assertSucceeds(
    setDoc(doc(admin, 'measurement_units', 'piece'), {
      unitId: 'piece',
      nameEn: 'Piece',
      nameAm: 'ፒስ',
      nameOm: 'Muraasa',
      symbol: 'pcs',
      active: true,
      sortOrder: 1,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  await assertSucceeds(getDoc(doc(userA, 'measurement_units', 'piece')));
  await assertFails(
    setDoc(doc(userA, 'measurement_units', 'kilogram'), {
      unitId: 'kilogram',
      nameEn: 'Kilogram',
      nameAm: 'ኪሎ ግራም',
      nameOm: 'Kiiloo giraamii',
      symbol: 'kg',
      active: true,
      sortOrder: 2,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  await assertSucceeds(
    setDoc(doc(admin, 'app_config', 'contact'), {
      officialEmail: 'support@minishop.et',
      supportPhone: '+251911223344',
      websiteUrl: 'https://minishop.example',
      telegramUrl: 'https://t.me/minishop_et',
      facebookUrl: '',
      tiktokUrl: '',
      xUrl: '',
      instagramUrl: '',
      youtubeUrl: '',
      updatedAt: serverTimestamp()
    })
  );
  await assertSucceeds(getDoc(doc(userA, 'app_config', 'contact')));
  await assertFails(
    updateDoc(doc(userA, 'app_config', 'contact'), {
      websiteUrl: 'https://evil.example',
      updatedAt: serverTimestamp()
    })
  );
});

test('complaint submission, owner isolation, thread replies, and admin resolution lifecycle', async () => {
  await testEnv.clearFirestore();
  const userA = dbFor(
    testEnv.authenticatedContext('userA', { email: 'ownerA@shop.com', email_verified: true })
  );
  const userB = dbFor(
    testEnv.authenticatedContext('userB', { email: 'ownerB@shop.com', email_verified: true })
  );
  const admin = dbFor(
    testEnv.authenticatedContext('admin1', { email: 'lako65582@gmail.com', email_verified: true })
  );

  const ticketRefA = doc(userA, 'complaints', 'SUP_1001');
  await assertSucceeds(
    setDoc(ticketRefA, {
      ticketCode: 'SUP-1001',
      userId: 'userA',
      userEmail: 'ownerA@shop.com',
      shopName: 'Abebe Mart',
      deviceId: 'DEV-A',
      category: 'CALCULATION_ERROR',
      subject: 'Package cost rounding check',
      description: 'Need verify 24 pcs per package formula.',
      attachmentBase64: '',
      attachmentName: '',
      status: 'SUBMITTED',
      priority: 'HIGH',
      adminResponse: '',
      hasUnreadAdminReply: false,
      resolvedAt: null,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  // User A can query own complaints; User B cannot list all or read User A's ticket
  await assertSucceeds(getDocs(query(collection(userA, 'complaints'), where('userId', '==', 'userA'))));
  await assertFails(getDocs(collection(userB, 'complaints')));
  await assertFails(getDoc(doc(userB, 'complaints', 'SUP_1001')));

  // User A cannot self-resolve or write adminResponse
  await assertFails(
    updateDoc(ticketRefA, {
      status: 'RESOLVED',
      adminResponse: 'Self approved',
      updatedAt: serverTimestamp()
    })
  );

  // Future timestamp spoofing rejected
  const futureDate = new Date(Date.now() + 86_400_000);
  await assertFails(
    updateDoc(ticketRefA, {
      description: 'Backdated/future tamper',
      updatedAt: Timestamp.fromDate(futureDate)
    })
  );

  // User A adds message to own complaint; User B cannot
  await assertSucceeds(
    setDoc(doc(userA, 'complaints', 'SUP_1001', 'messages', 'msg1'), {
      ticketId: 'SUP_1001',
      userId: 'userA',
      senderId: 'userA',
      senderName: 'Abebe',
      senderRole: 'USER',
      body: 'Here is extra context.',
      createdAt: serverTimestamp()
    })
  );
  await assertFails(
    setDoc(doc(userB, 'complaints', 'SUP_1001', 'messages', 'msg2'), {
      ticketId: 'SUP_1001',
      userId: 'userA',
      senderId: 'userB',
      senderName: 'Attacker',
      senderRole: 'USER',
      body: 'Hijack',
      createdAt: serverTimestamp()
    })
  );

  // Admin replies, changes status to AWAITING_USER_RESPONSE, then User A marks reply read
  await assertSucceeds(
    updateDoc(doc(admin, 'complaints', 'SUP_1001'), {
      status: 'AWAITING_USER_RESPONSE',
      priority: 'URGENT',
      adminResponse: 'Updated package unit formula verified.',
      hasUnreadAdminReply: true,
      updatedAt: serverTimestamp()
    })
  );
  await assertSucceeds(
    updateDoc(ticketRefA, {
      hasUnreadAdminReply: false,
      updatedAt: serverTimestamp()
    })
  );

  // Admin closes ticket and records immutable audit log
  await assertSucceeds(
    updateDoc(doc(admin, 'complaints', 'SUP_1001'), {
      status: 'CLOSED',
      resolvedAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  // User A cannot reopen or modify CLOSED ticket
  await assertFails(
    updateDoc(ticketRefA, {
      status: 'UNDER_REVIEW',
      updatedAt: serverTimestamp()
    })
  );

  const logRef = doc(admin, 'admin_audit_logs', 'log1');
  await assertSucceeds(
    setDoc(logRef, {
      adminEmail: 'lako65582@gmail.com',
      action: 'TICKET_CLOSED',
      targetId: 'SUP_1001',
      summary: 'Closed ticket SUP-1001',
      createdAt: serverTimestamp()
    })
  );
  await assertFails(updateDoc(logRef, { summary: 'Altered' }));
  await assertFails(deleteDoc(logRef));
});
