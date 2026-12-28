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
const DATABASE_ID = 'ai-studio-android-minishop-ef908aa5-edc4-4adf-ac2d-13b7fdbbb514';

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

test('agents collection, optional immutable referrals, suspended/inactive backend lockout, and admin protection', async () => {
  await testEnv.clearFirestore();
  const userA = dbFor(
    testEnv.authenticatedContext('userA', { email: 'ownerA@shop.com', email_verified: true })
  );
  const admin = dbFor(
    testEnv.authenticatedContext('admin1', { email: 'lako65582@gmail.com', email_verified: true })
  );

  // Admin creates an active distribution agent; ordinary user cannot create/edit agents
  const agentRef = doc(admin, 'agents', 'agent_ag_01');
  await assertSucceeds(
    setDoc(agentRef, {
      agentCode: 'AG-01',
      name: 'Dawit Agent',
      phone: '+251911777888',
      notes: 'Oromia West',
      active: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await assertFails(
    setDoc(doc(userA, 'agents', 'agent_fake'), {
      agentCode: 'FAKE',
      name: 'Evil',
      active: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await assertSucceeds(getDocs(collection(userA, 'agents')));

  // User A registers initially with onboardingCompleted = false, then completes onboarding with agent referral
  const userRef = doc(userA, 'users', 'userA');
  await assertSucceeds(
    setDoc(userRef, {
      email: 'ownerA@shop.com',
      ownerName: '',
      shopName: '',
      shopType: '',
      city: '',
      phone: '',
      status: 'ACTIVE',
      onboardingCompleted: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      lastActiveAt: serverTimestamp()
    })
  );

  await assertSucceeds(
    updateDoc(userRef, {
      ownerName: 'Abebe',
      shopName: 'Abebe Mart',
      shopType: 'Grocery',
      city: 'Adama',
      phone: '+251911000001',
      onboardingCompleted: true,
      referredByAgentId: 'agent_ag_01',
      referredByAgentCode: 'AG-01',
      referredByAgentName: 'Dawit Agent',
      updatedAt: serverTimestamp(),
      lastActiveAt: serverTimestamp()
    })
  );

  // After onboardingCompleted is true, ordinary user CANNOT change referral attribution
  await assertFails(
    updateDoc(userRef, {
      referredByAgentCode: 'AG-99',
      updatedAt: serverTimestamp(),
      lastActiveAt: serverTimestamp()
    })
  );

  // User A can create shop profile while ACTIVE
  await assertSucceeds(
    setDoc(doc(userA, 'shop_profiles', 'userA'), {
      userId: 'userA',
      shopName: 'Abebe Mart',
      ownerName: 'Abebe',
      shopType: 'Grocery',
      city: 'Adama',
      phone: '+251911000001',
      currency: 'ETB',
      taxRateBps: 0,
      costingMethod: 'FIFO',
      allowNegativeStock: false,
      referredByAgentId: 'agent_ag_01',
      referredByAgentCode: 'AG-01',
      referredByAgentName: 'Dawit Agent',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  // Admin SUSPENDS User A with reason
  await assertSucceeds(
    updateDoc(doc(admin, 'users', 'userA'), {
      status: 'SUSPENDED',
      statusReason: 'Overdue license review',
      statusChangedBy: 'lako65582@gmail.com',
      statusChangedAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  // Backend blocks suspended user from reading/updating shop_profiles, complaints, units, or users
  await assertFails(getDoc(doc(userA, 'shop_profiles', 'userA')));
  await assertFails(
    updateDoc(doc(userA, 'users', 'userA'), {
      city: 'Hawassa',
      updatedAt: serverTimestamp(),
      lastActiveAt: serverTimestamp()
    })
  );
  await assertFails(
    setDoc(doc(userA, 'complaints', 'SUP_BLOCKED'), {
      ticketCode: 'SUP-BLOCKED',
      userId: 'userA',
      userEmail: 'ownerA@shop.com',
      shopName: 'Abebe Mart',
      deviceId: 'DEV-A',
      category: 'ASSISTANCE',
      subject: 'Locked out',
      description: 'Should fail on backend',
      status: 'SUBMITTED',
      priority: 'HIGH',
      adminResponse: '',
      hasUnreadAdminReply: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await assertFails(getDocs(collection(userA, 'agents')));

  // Reactivating restores access
  await assertSucceeds(
    updateDoc(doc(admin, 'users', 'userA'), {
      status: 'ACTIVE',
      statusReason: 'Cleared',
      statusChangedBy: 'lako65582@gmail.com',
      statusChangedAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await assertSucceeds(getDoc(doc(userA, 'shop_profiles', 'userA')));

  // Admin account protection: cannot suspend or deactivate bootstrap admin account
  await assertSucceeds(
    setDoc(doc(admin, 'users', 'admin1'), {
      email: 'lako65582@gmail.com',
      ownerName: 'Admin',
      shopName: 'HQ',
      shopType: 'Wholesale',
      city: 'Addis',
      phone: '',
      status: 'ACTIVE',
      onboardingCompleted: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      lastActiveAt: serverTimestamp()
    })
  );
  await assertFails(
    updateDoc(doc(admin, 'users', 'admin1'), {
      status: 'SUSPENDED',
      updatedAt: serverTimestamp()
    })
  );
  await assertFails(
    updateDoc(doc(admin, 'users', 'admin1'), {
      status: 'INACTIVE',
      updatedAt: serverTimestamp()
    })
  );
});

test('payment submissions, gifts, legacy user docs, admin testing, and suspended denial', async () => {
  await testEnv.clearFirestore();
  const userA = dbFor(
    testEnv.authenticatedContext('userA', { email: 'ownerA@shop.com', email_verified: true })
  );
  const userB = dbFor(
    testEnv.authenticatedContext('userB', { email: 'ownerB@shop.com', email_verified: true })
  );
  const legacyUser = dbFor(
    testEnv.authenticatedContext('legacy1', { email: 'legacy@shop.com', email_verified: true })
  );
  const admin = dbFor(
    testEnv.authenticatedContext('admin1', { email: 'lako65582@gmail.com', email_verified: true })
  );

  // Seed active userA, suspended userB, and legacy user missing status field
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = dbFor(ctx);
    await setDoc(doc(db, 'users', 'userA'), { email: 'ownerA@shop.com', status: 'ACTIVE' });
    await setDoc(doc(db, 'users', 'userB'), { email: 'ownerB@shop.com', status: 'SUSPENDED' });
    await setDoc(doc(db, 'users', 'legacy1'), { email: 'legacy@shop.com' });
  });

  const makePayload = (uid, email, overrides = {}) => ({
    userId: uid,
    userEmail: email,
    businessId: uid,
    shopName: 'Abebe Mart',
    planId: 'monthly',
    planName: 'Monthly Plan',
    durationDays: 30,
    isLifetime: false,
    methodId: 'cbe',
    methodName: 'Commercial Bank of Ethiopia (CBE)',
    amountEtb: 120,
    currency: 'ETB',
    transactionReference: 'FT2612345678',
    payerPhone: '0911223344',
    payerAccountName: 'Abebe Kebede',
    notes: '',
    status: 'PENDING',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides
  });

  // Active user can submit monthly and lifetime payment references
  await assertSucceeds(setDoc(doc(userA, 'payment_submissions', 'sub_0001'), makePayload('userA', 'ownerA@shop.com')));
  await assertSucceeds(
    setDoc(
      doc(userA, 'payment_submissions', 'sub_0002'),
      makePayload('userA', 'ownerA@shop.com', { planId: 'lifetime', planName: 'Lifetime', durationDays: 0, isLifetime: true, amountEtb: 1500 })
    )
  );
  // Submitting with payerPhone + payerAccountName and blank reference succeeds
  await assertSucceeds(
    setDoc(
      doc(userA, 'payment_submissions', 'sub_0002b'),
      makePayload('userA', 'ownerA@shop.com', { transactionReference: '' })
    )
  );
  // Submitting without reference AND without payer account owner/phone is denied
  await assertFails(
    setDoc(
      doc(userA, 'payment_submissions', 'sub_0002c'),
      makePayload('userA', 'ownerA@shop.com', { transactionReference: '', payerPhone: '', payerAccountName: '' })
    )
  );

  // Legacy user doc without status field is allowed
  await assertSucceeds(setDoc(doc(legacyUser, 'payment_submissions', 'sub_0003'), makePayload('legacy1', 'legacy@shop.com')));

  // Admin can also submit payment reference for testing
  await assertSucceeds(setDoc(doc(admin, 'payment_submissions', 'sub_0004'), makePayload('admin1', 'lako65582@gmail.com')));

  // Suspended user is denied
  await assertFails(setDoc(doc(userB, 'payment_submissions', 'sub_0005'), makePayload('userB', 'ownerB@shop.com')));

  // Self-approval and spoofed userId are denied
  await assertFails(setDoc(doc(userA, 'payment_submissions', 'sub_0006'), makePayload('userA', 'ownerA@shop.com', { status: 'APPROVED' })));
  await assertFails(setDoc(doc(userA, 'payment_submissions', 'sub_0007'), makePayload('userB', 'ownerA@shop.com')));

  // Cross-user read is denied; owner query is allowed
  await assertFails(getDoc(doc(legacyUser, 'payment_submissions', 'sub_0001')));
  await assertSucceeds(getDocs(query(collection(userA, 'payment_submissions'), where('userId', '==', 'userA'))));

  // Client cannot write subscriptions directly
  await assertFails(setDoc(doc(userA, 'subscriptions', 'userA'), { status: 'ACTIVE', isLifetime: true }));

  // subscription_history: admin-only and immutable
  await assertSucceeds(
    setDoc(doc(admin, 'subscription_history', 'hist_0001'), {
      userId: 'userA',
      userEmail: 'ownerA@shop.com',
      shopName: 'Abebe Mart',
      eventType: 'PAYMENT_APPROVED',
      planId: 'monthly',
      planName: 'Monthly Plan',
      isLifetime: false,
      durationDays: 30,
      submissionId: 'sub_0001',
      sourceGiftId: '',
      previousStatus: 'NONE',
      newStatus: 'ACTIVE',
      startedAt: serverTimestamp(),
      expiresAt: serverTimestamp(),
      reason: 'Verified',
      adminEmail: 'lako65582@gmail.com',
      createdAt: serverTimestamp()
    })
  );
  await assertFails(getDoc(doc(userA, 'subscription_history', 'hist_0001')));
  await assertFails(updateDoc(doc(admin, 'subscription_history', 'hist_0001'), { reason: 'Tampered' }));
  await assertFails(deleteDoc(doc(admin, 'subscription_history', 'hist_0001')));

  // user_notifications: admin creates, owner reads and can only mark read=true
  await assertSucceeds(
    setDoc(doc(admin, 'user_notifications', 'notif_0001'), {
      userId: 'userA',
      type: 'SUBSCRIPTION_APPROVED',
      title: 'Payment Approved',
      message: 'Your Monthly Plan is active.',
      relatedId: 'sub_0001',
      read: false,
      createdAt: serverTimestamp()
    })
  );
  await assertFails(
    setDoc(doc(userA, 'user_notifications', 'notif_fake'), {
      userId: 'userA',
      type: 'SUBSCRIPTION_APPROVED',
      title: 'Fake',
      message: 'Spoof',
      relatedId: '',
      read: false,
      createdAt: serverTimestamp()
    })
  );
  await assertSucceeds(getDocs(query(collection(userA, 'user_notifications'), where('userId', '==', 'userA'))));
  await assertFails(getDoc(doc(legacyUser, 'user_notifications', 'notif_0001')));
  await assertSucceeds(updateDoc(doc(userA, 'user_notifications', 'notif_0001'), { read: true, readAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(userA, 'user_notifications', 'notif_0001'), { message: 'Edited' }));

  // Gift submission allowed for active user, denied for suspended user
  await assertSucceeds(
    setDoc(doc(userA, 'gifts', 'gift_0001'), {
      userId: 'userA',
      userEmail: 'ownerA@shop.com',
      senderName: 'Abebe',
      methodId: 'telebirr',
      methodName: 'Telebirr',
      amountEtb: 100,
      currency: 'ETB',
      transactionReference: 'TB987654',
      message: 'Great app!',
      status: 'PENDING',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await assertFails(
    setDoc(doc(userB, 'gifts', 'gift_0002'), {
      userId: 'userB',
      userEmail: 'ownerB@shop.com',
      senderName: 'Blocked',
      methodId: 'telebirr',
      methodName: 'Telebirr',
      amountEtb: 100,
      currency: 'ETB',
      transactionReference: 'TB000000',
      message: '',
      status: 'PENDING',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
});
