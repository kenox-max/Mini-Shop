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
 * Prevents duplicate approval races inside a Firestore transaction.
 */
exports.approvePaymentSubmission = onCall({ region: "europe-west2" }, async (request) => {
  const adminEmail = await assertAdmin(request);
  const submissionId = String(request.data?.submissionId || "").trim();
  const adminNote = String(request.data?.adminNote || "").trim().slice(0, 400);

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
    const nowMs = Date.now();
    let newExpiresAt = null;

    if (!sub.isLifetime) {
      const existingExpMs = currentSnap.exists && currentSnap.data().expiresAt?.toMillis
        ? currentSnap.data().expiresAt.toMillis()
        : 0;
      const baseMs = existingExpMs > nowMs ? existingExpMs : nowMs;
      const durationDays = Number(sub.durationDays || 30);
      newExpiresAt = Timestamp.fromMillis(baseMs + durationDays * 86_400_000);
    }

    tx.set(
      userSubRef,
      {
        userId: sub.userId,
        planId: sub.planId,
        planName: sub.planName,
        isLifetime: Boolean(sub.isLifetime),
        status: "ACTIVE",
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

    const auditRef = firestore.collection("admin_audit_logs").doc(`sub_ok_${submissionId}`);
    tx.set(auditRef, {
      adminEmail,
      action: "SUBSCRIPTION_APPROVED",
      targetId: sub.userId,
      summary: `Approved ${sub.planName} (${sub.amountEtb} ${sub.currency}) ref=${sub.transactionReference}`,
      createdAt: FieldValue.serverTimestamp(),
    });

    return { ok: true, status: "APPROVED", userId: sub.userId, isLifetime: Boolean(sub.isLifetime) };
  });
});

/**
 * Atomically rejects a PENDING manual payment submission with a mandatory reason.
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

    tx.update(subRef, {
      status: "REJECTED",
      adminNote: reason,
      reviewedBy: adminEmail,
      reviewedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const auditRef = firestore.collection("admin_audit_logs").doc(`sub_rej_${submissionId}`);
    tx.set(auditRef, {
      adminEmail,
      action: "SUBSCRIPTION_REJECTED",
      targetId: sub.userId,
      summary: `Rejected ${sub.planName} ref=${sub.transactionReference}: ${reason}`,
      createdAt: FieldValue.serverTimestamp(),
    });

    return { ok: true, status: "REJECTED" };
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
