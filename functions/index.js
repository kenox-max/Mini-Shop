const { onCall, HttpsError } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-minishop-ef908aa5-edc4-4adf-ac2d-13b7fdbbb514";
const BOOTSTRAP_ADMIN_EMAIL = "lako65582@gmail.com";

function db() {
  return getFirestore(DATABASE_ID);
}

async function assertAdmin(request) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const email = (request.auth.token.email || "").toLowerCase();
  if (email === BOOTSTRAP_ADMIN_EMAIL && request.auth.token.email_verified === true) {
    return email;
  }
  const adminSnap = await db().collection("admins").doc(request.auth.uid).get();
  if (!adminSnap.exists) {
    throw new HttpsError("permission-denied", "Administrator privileges required.");
  }
  return email || request.auth.uid;
}

/**
 * Atomically approves a PENDING manual payment submission and activates/extends the user's subscription.
 * Sets startedAt & expiresAt, preserves Lifetime plans from accidental downgrade,
 * writes subscription_history, user_notifications, and admin_audit_logs inside one transaction.
 */
exports.approvePaymentSubmission = onCall({ region: "europe-west2" }, async (request) => {
  const adminEmail = await assertAdmin(request);
  const submissionId = String(request.data?.submissionId || "").trim();
  const adminNote = String(request.data?.adminNote || "Approved by administrator").trim().slice(0, 400);

  if (!submissionId) {
    throw new HttpsError("invalid-argument", "submissionId is required.");
  }

  const firestore = db();
  const subRef = firestore.collection("payment_submissions").doc(submissionId);

  return firestore.runTransaction(async (tx) => {
    const subSnap = await tx.get(subRef);
    if (!subSnap.exists) {
      throw new HttpsError("not-found", "Payment submission not found.");
    }
    const sub = subSnap.data();
    if (sub.status !== "PENDING") {
      throw new HttpsError("failed-precondition", `Submission already processed (${sub.status}).`);
    }

    const userSubRef = firestore.collection("subscriptions").doc(sub.userId);
    const currentSnap = await tx.get(userSubRef);
    const current = currentSnap.exists ? currentSnap.data() : null;
    const nowMs = Date.now();
    const prevStatus = current?.status || "NONE";
    const existingIsLifetime = Boolean(current?.isLifetime && current?.status === "ACTIVE");
    const newIsLifetime = Boolean(sub.isLifetime) || existingIsLifetime;

    const existingExpMs = current?.expiresAt?.toMillis ? current.expiresAt.toMillis() : 0;
    const existingStartedAt = current?.startedAt || null;
    const keepStartedAt = current?.status === "ACTIVE" && (existingIsLifetime || existingExpMs > nowMs) && existingStartedAt;
    const newStartedAt = keepStartedAt ? existingStartedAt : Timestamp.fromMillis(nowMs);

    let newExpiresAt = null;
    if (!newIsLifetime) {
      const baseMs = existingExpMs > nowMs ? existingExpMs : nowMs;
      const durationDays = Math.max(1, Number(sub.durationDays || 30));
      newExpiresAt = Timestamp.fromMillis(baseMs + durationDays * 86_400_000);
    }

    const targetPlanName = existingIsLifetime && !sub.isLifetime
      ? (current.planName || sub.planName)
      : sub.planName;

    tx.set(
      userSubRef,
      {
        userId: sub.userId,
        planId: existingIsLifetime && !sub.isLifetime ? (current.planId || sub.planId) : sub.planId,
        planName: targetPlanName,
        isLifetime: newIsLifetime,
        status: "ACTIVE",
        startedAt: newStartedAt,
        expiresAt: newExpiresAt,
        lastApprovedSubmissionId: submissionId,
        approvedBy: adminEmail,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    tx.update(subRef, {
      status: "APPROVED",
      adminNote,
      reviewedBy: adminEmail,
      reviewedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const histRef = firestore.collection("subscription_history").doc(`hist_ok_${submissionId}`);
    tx.set(histRef, {
      userId: sub.userId,
      userEmail: sub.userEmail || "",
      shopName: sub.shopName || "",
      eventType: "PAYMENT_APPROVED",
      planId: sub.planId || "",
      planName: targetPlanName || "",
      isLifetime: newIsLifetime,
      durationDays: Number(sub.durationDays || 0),
      submissionId,
      sourceGiftId: "",
      previousStatus: prevStatus,
      newStatus: "ACTIVE",
      startedAt: newStartedAt,
      expiresAt: newExpiresAt,
      reason: adminNote,
      adminEmail,
      createdAt: FieldValue.serverTimestamp(),
    });

    const notifRef = firestore.collection("user_notifications").doc(`notif_ok_${submissionId}`);
    const expLabel = newIsLifetime
      ? "Lifetime access (never expires)."
      : `Valid until ${new Date(newExpiresAt.toMillis()).toISOString().slice(0, 10)}.`;
    tx.set(notifRef, {
      userId: sub.userId,
      type: "SUBSCRIPTION_APPROVED",
      title: "Payment Approved",
      message: `Your ${targetPlanName} payment was verified. ${expLabel}`,
      relatedId: submissionId,
      read: false,
      createdAt: FieldValue.serverTimestamp(),
    });

    const auditRef = firestore.collection("admin_audit_logs").doc(`sub_ok_${submissionId}`);
    tx.set(auditRef, {
      adminEmail,
      action: "SUBSCRIPTION_APPROVED",
      targetId: sub.userId,
      summary: `Approved ${targetPlanName} (${sub.amountEtb} ${sub.currency}) sender=${sub.payerAccountName || "-"} / ${sub.payerPhone || sub.transactionReference || "-"}`,
      createdAt: FieldValue.serverTimestamp(),
    });

    return { ok: true, status: "APPROVED", userId: sub.userId, isLifetime: newIsLifetime };
  });
});

/**
 * Atomically rejects a PENDING manual payment submission with a mandatory reason.
 * Leaves subscription untouched and notifies the user with the rejection reason.
 */
exports.rejectPaymentSubmission = onCall({ region: "europe-west2" }, async (request) => {
  const adminEmail = await assertAdmin(request);
  const submissionId = String(request.data?.submissionId || "").trim();
  const reason = String(request.data?.reason || "").trim().slice(0, 400);

  if (!submissionId || !reason) {
    throw new HttpsError("invalid-argument", "submissionId and reason are required.");
  }

  const firestore = db();
  const subRef = firestore.collection("payment_submissions").doc(submissionId);

  return firestore.runTransaction(async (tx) => {
    const subSnap = await tx.get(subRef);
    if (!subSnap.exists) {
      throw new HttpsError("not-found", "Payment submission not found.");
    }
    const sub = subSnap.data();
    if (sub.status !== "PENDING") {
      throw new HttpsError("failed-precondition", `Submission already processed (${sub.status}).`);
    }

    const userSubSnap = await tx.get(firestore.collection("subscriptions").doc(sub.userId));
    const prevStatus = userSubSnap.exists ? (userSubSnap.data().status || "NONE") : "NONE";

    tx.update(subRef, {
      status: "REJECTED",
      adminNote: reason,
      reviewedBy: adminEmail,
      reviewedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const histRef = firestore.collection("subscription_history").doc(`hist_rej_${submissionId}`);
    tx.set(histRef, {
      userId: sub.userId,
      userEmail: sub.userEmail || "",
      shopName: sub.shopName || "",
      eventType: "PAYMENT_REJECTED",
      planId: sub.planId || "",
      planName: sub.planName || "",
      isLifetime: Boolean(sub.isLifetime),
      durationDays: Number(sub.durationDays || 0),
      submissionId,
      sourceGiftId: "",
      previousStatus: prevStatus,
      newStatus: prevStatus,
      startedAt: null,
      expiresAt: null,
      reason,
      adminEmail,
      createdAt: FieldValue.serverTimestamp(),
    });

    const notifRef = firestore.collection("user_notifications").doc(`notif_rej_${submissionId}`);
    tx.set(notifRef, {
      userId: sub.userId,
      type: "SUBSCRIPTION_REJECTED",
      title: "Payment Rejected",
      message: `Your ${sub.planName || "subscription"} submission was rejected: ${reason}`,
      relatedId: submissionId,
      read: false,
      createdAt: FieldValue.serverTimestamp(),
    });

    const auditRef = firestore.collection("admin_audit_logs").doc(`sub_rej_${submissionId}`);
    tx.set(auditRef, {
      adminEmail,
      action: "SUBSCRIPTION_REJECTED",
      targetId: sub.userId,
      summary: `Rejected ${sub.planName} sender=${sub.payerAccountName || "-"} / ${sub.payerPhone || sub.transactionReference || "-"}: ${reason}`,
      createdAt: FieldValue.serverTimestamp(),
    });

    return { ok: true, status: "REJECTED" };
  });
});

/**
 * Suspends a user's subscription with a mandatory reason and notifies the user.
 */
exports.suspendSubscription = onCall({ region: "europe-west2" }, async (request) => {
  const adminEmail = await assertAdmin(request);
  const userId = String(request.data?.userId || "").trim();
  const reason = String(request.data?.reason || "").trim().slice(0, 400);

  if (!userId || !reason) {
    throw new HttpsError("invalid-argument", "userId and reason are required.");
  }

  const firestore = db();
  const userSubRef = firestore.collection("subscriptions").doc(userId);
  const eventId = `${userId}_${Date.now()}`;

  return firestore.runTransaction(async (tx) => {
    const snap = await tx.get(userSubRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Subscription record not found.");
    }
    const cur = snap.data();
    const prevStatus = cur.status || "NONE";

    tx.update(userSubRef, {
      status: "SUSPENDED",
      suspendReason: reason,
      suspendedBy: adminEmail,
      suspendedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(firestore.collection("subscription_history").doc(`hist_susp_${eventId}`), {
      userId,
      userEmail: cur.userEmail || "",
      shopName: cur.shopName || "",
      eventType: "SUBSCRIPTION_SUSPENDED",
      planId: cur.planId || "",
      planName: cur.planName || "",
      isLifetime: Boolean(cur.isLifetime),
      durationDays: 0,
      submissionId: "",
      sourceGiftId: "",
      previousStatus: prevStatus,
      newStatus: "SUSPENDED",
      startedAt: cur.startedAt || null,
      expiresAt: cur.expiresAt || null,
      reason,
      adminEmail,
      createdAt: FieldValue.serverTimestamp(),
    });

    tx.set(firestore.collection("user_notifications").doc(`notif_susp_${eventId}`), {
      userId,
      type: "SUBSCRIPTION_SUSPENDED",
      title: "Subscription Suspended",
      message: `Your ${cur.planName || "subscription"} has been suspended: ${reason}`,
      relatedId: userId,
      read: false,
      createdAt: FieldValue.serverTimestamp(),
    });

    tx.set(firestore.collection("admin_audit_logs").doc(`sub_susp_${eventId}`), {
      adminEmail,
      action: "SUBSCRIPTION_SUSPENDED",
      targetId: userId,
      summary: `Suspended ${cur.planName || "subscription"} for ${userId}: ${reason}`,
      createdAt: FieldValue.serverTimestamp(),
    });

    return { ok: true, status: "SUSPENDED" };
  });
});

/**
 * Manually grants, reactivates, or extends a subscription (including explicit gift entitlements).
 */
exports.grantOrExtendSubscription = onCall({ region: "europe-west2" }, async (request) => {
  const adminEmail = await assertAdmin(request);
  const userId = String(request.data?.userId || "").trim();
  const planId = String(request.data?.planId || "manual").trim().slice(0, 128);
  const planName = String(request.data?.planName || "Manual Grant").trim().slice(0, 80);
  const isLifetime = Boolean(request.data?.isLifetime);
  const durationDays = isLifetime ? 0 : Math.max(1, Math.min(36500, parseInt(request.data?.durationDays || "30", 10)));
  const reason = String(request.data?.reason || "Granted by administrator").trim().slice(0, 400);
  const sourceGiftId = String(request.data?.sourceGiftId || "").trim().slice(0, 128);
  const userEmail = String(request.data?.userEmail || "").trim().slice(0, 200);
  const shopName = String(request.data?.shopName || "").trim().slice(0, 120);

  if (!userId) {
    throw new HttpsError("invalid-argument", "userId is required.");
  }

  const firestore = db();
  const userSubRef = firestore.collection("subscriptions").doc(userId);
  const eventId = `${userId}_${Date.now()}`;

  return firestore.runTransaction(async (tx) => {
    const curSnap = await tx.get(userSubRef);
    const cur = curSnap.exists ? curSnap.data() : null;
    const prevStatus = cur?.status || "NONE";
    const nowMs = Date.now();
    const existingExpMs = cur?.expiresAt?.toMillis ? cur.expiresAt.toMillis() : 0;
    const keepStartedAt = prevStatus === "ACTIVE" && cur?.startedAt && (cur?.isLifetime || existingExpMs > nowMs);
    const newStartedAt = keepStartedAt ? cur.startedAt : Timestamp.fromMillis(nowMs);
    const newIsLifetime = isLifetime || Boolean(cur?.isLifetime && prevStatus === "ACTIVE");

    let newExpiresAt = null;
    if (!newIsLifetime) {
      const baseMs = existingExpMs > nowMs ? existingExpMs : nowMs;
      newExpiresAt = Timestamp.fromMillis(baseMs + durationDays * 86_400_000);
    }

    const eventType = sourceGiftId
      ? "GIFT_ENTITLEMENT"
      : prevStatus === "SUSPENDED"
        ? "SUBSCRIPTION_REACTIVATED"
        : curSnap.exists && prevStatus === "ACTIVE"
          ? "SUBSCRIPTION_EXTENDED"
          : "MANUAL_GRANT";

    tx.set(
      userSubRef,
      {
        userId,
        userEmail: userEmail || cur?.userEmail || "",
        shopName: shopName || cur?.shopName || "",
        planId,
        planName,
        isLifetime: newIsLifetime,
        status: "ACTIVE",
        startedAt: newStartedAt,
        expiresAt: newExpiresAt,
        suspendReason: "",
        approvedBy: adminEmail,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    tx.set(firestore.collection("subscription_history").doc(`hist_grant_${eventId}`), {
      userId,
      userEmail: userEmail || cur?.userEmail || "",
      shopName: shopName || cur?.shopName || "",
      eventType,
      planId,
      planName,
      isLifetime: newIsLifetime,
      durationDays,
      submissionId: "",
      sourceGiftId,
      previousStatus: prevStatus,
      newStatus: "ACTIVE",
      startedAt: newStartedAt,
      expiresAt: newExpiresAt,
      reason,
      adminEmail,
      createdAt: FieldValue.serverTimestamp(),
    });

    const expLabel = newIsLifetime
      ? "Lifetime access (never expires)."
      : `Valid until ${new Date(newExpiresAt.toMillis()).toISOString().slice(0, 10)}.`;
    tx.set(firestore.collection("user_notifications").doc(`notif_grant_${eventId}`), {
      userId,
      type: eventType,
      title: prevStatus === "SUSPENDED" ? "Subscription Reactivated" : "Subscription Updated",
      message: `${planName} is now active. ${expLabel}${reason ? ` Note: ${reason}` : ""}`,
      relatedId: sourceGiftId || userId,
      read: false,
      createdAt: FieldValue.serverTimestamp(),
    });

    tx.set(firestore.collection("admin_audit_logs").doc(`sub_grant_${eventId}`), {
      adminEmail,
      action: eventType,
      targetId: userId,
      summary: `${eventType}: ${planName} (${newIsLifetime ? "Lifetime" : `${durationDays}d`}) - ${reason}`,
      createdAt: FieldValue.serverTimestamp(),
    });

    return { ok: true, status: "ACTIVE", isLifetime: newIsLifetime };
  });
});

/**
 * Phase 5: Server-side admin alert & email notification template.
 * SMTP credentials and notification webhooks MUST be set via Firebase Functions secrets
 * (process.env.ALERT_EMAIL_WEBHOOK_URL / process.env.SMTP_HOST) — never hardcoded in client apps.
 */
exports.notifyAdminSecurityEvent = onCall({ region: "europe-west2" }, async (request) => {
  const adminEmail = await assertAdmin(request);
  const summary = String(request.data?.summary || "").trim().slice(0, 400);
  const severity = ["INFO", "WARN", "CRITICAL"].includes(request.data?.severity)
    ? request.data.severity
    : "INFO";

  if (!summary) {
    throw new HttpsError("invalid-argument", "summary is required.");
  }

  const webhookUrl = process.env.ALERT_EMAIL_WEBHOOK_URL || "";
  if (!webhookUrl) {
    console.info(`[SECURITY_ALERT:${severity}] by=${adminEmail} msg=${summary} (webhook not configured)`);
    return { delivered: false, reason: "ALERT_EMAIL_WEBHOOK_URL not configured in server secrets" };
  }

  await fetch(webhookUrl, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ severity, adminEmail, summary, timestamp: new Date().toISOString() }),
  });

  return { delivered: true };
});

/**
 * Permanently deletes a non-admin user account, their Firebase Auth user,
 * their shop_profiles subtree, and all related user/billing/support records.
 * Re-signing in with the same email will start as a brand-new account.
 */
exports.adminDeleteUserAndData = onCall({ region: "europe-west2" }, async (request) => {
  const adminEmail = await assertAdmin(request);
  const targetUid = String(request.data?.userId || "").trim();
  const reason = String(request.data?.reason || "Deleted by administrator").trim().slice(0, 300);

  if (!targetUid) {
    throw new HttpsError("invalid-argument", "userId is required.");
  }

  const firestore = db();
  const targetAdminSnap = await firestore.collection("admins").doc(targetUid).get();
  if (targetAdminSnap.exists) {
    throw new HttpsError("permission-denied", "Administrator accounts cannot be deleted.");
  }

  const userSnap = await firestore.collection("users").doc(targetUid).get();
  const targetEmail = String(userSnap.data()?.email || "").toLowerCase();
  if (targetEmail === BOOTSTRAP_ADMIN_EMAIL) {
    throw new HttpsError("permission-denied", "Bootstrap administrator cannot be deleted.");
  }

  async function deleteQueryDocs(q) {
    const snap = await q.get();
    if (snap.empty) return 0;
    let deleted = 0;
    for (let i = 0; i < snap.docs.length; i += 400) {
      const batch = firestore.batch();
      snap.docs.slice(i, i + 400).forEach((d) => batch.delete(d.ref));
      await batch.commit();
      deleted += Math.min(400, snap.docs.length - i);
    }
    return deleted;
  }

  // Recursively delete shop profile and all subcollections
  await firestore.recursiveDelete(firestore.collection("shop_profiles").doc(targetUid));
  await firestore.recursiveDelete(firestore.collection("subscriptions").doc(targetUid));
  await firestore.collection("users").doc(targetUid).delete().catch(() => {});
  await firestore.collection("memberships").doc(targetUid).delete().catch(() => {});

  // Clean up complaints + nested messages
  const complaintsSnap = await firestore.collection("complaints").where("userId", "==", targetUid).get();
  for (const d of complaintsSnap.docs) {
    await firestore.recursiveDelete(d.ref);
  }

  await deleteQueryDocs(firestore.collection("businesses").where("ownerUid", "==", targetUid));
  await deleteQueryDocs(firestore.collection("memberships").where("businessId", "==", targetUid));
  await deleteQueryDocs(firestore.collection("employee_invites").where("businessId", "==", targetUid));
  if (targetEmail) {
    await deleteQueryDocs(firestore.collection("employee_invites").where("email", "==", targetEmail));
  }
  await deleteQueryDocs(firestore.collection("payment_submissions").where("userId", "==", targetUid));
  await deleteQueryDocs(firestore.collection("subscription_alerts").where("userId", "==", targetUid));
  await deleteQueryDocs(firestore.collection("subscription_history").where("userId", "==", targetUid));
  await deleteQueryDocs(firestore.collection("user_notifications").where("userId", "==", targetUid));
  await deleteQueryDocs(firestore.collection("gifts").where("userId", "==", targetUid));

  let authDeleted = false;
  try {
    await admin.auth().deleteUser(targetUid);
    authDeleted = true;
  } catch (err) {
    if (err.code !== "auth/user-not-found") {
      console.warn(`Failed to delete auth user ${targetUid}:`, err.message);
    }
  }

  await firestore.collection("admin_audit_logs").add({
    adminEmail,
    action: "USER_DELETED",
    targetId: targetUid,
    summary: `Admin ${adminEmail} permanently deleted account ${targetUid} (${targetEmail || "no email"}) and all associated data. Auth deleted=${authDeleted}. Reason: ${reason}`,
    createdAt: FieldValue.serverTimestamp(),
  });

  return { ok: true, userId: targetUid, authDeleted };
});

