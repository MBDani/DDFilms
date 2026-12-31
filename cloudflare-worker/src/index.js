const JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
const TOKEN_SCOPES = [
  "https://www.googleapis.com/auth/firebase.messaging",
  "https://www.googleapis.com/auth/datastore",
].join(" ");

const DEFAULT_PROJECT_ID = "ddfilms";
const MAX_TARGET_USERS = 100;

let cachedAccessToken = null;
let cachedAccessTokenExpiry = 0;
let cachedJwks = null;
let cachedJwksExpiry = 0;

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders() });
    }

    if (request.method === "GET" && url.pathname === "/health") {
      return jsonResponse({ ok: true, service: "ddfilms-notifications" }, 200);
    }

    if (request.method !== "POST" || (url.pathname !== "/notify" && url.pathname !== "/")) {
      return jsonResponse({ error: "Not found" }, 404);
    }

    const projectId = env.FIREBASE_PROJECT_ID || DEFAULT_PROJECT_ID;

    let decodedToken;
    try {
      const authHeader = request.headers.get("Authorization") || "";
      if (!authHeader.startsWith("Bearer ")) {
        return jsonResponse({ error: "Missing Bearer token" }, 401);
      }
      const idToken = authHeader.slice(7).trim();
      decodedToken = await verifyFirebaseIdToken(idToken, projectId);
    } catch (err) {
      return jsonResponse({ error: "Invalid Firebase ID token", detail: err.message }, 401);
    }

    let payload;
    try {
      payload = await request.json();
    } catch {
      return jsonResponse({ error: "Invalid JSON body" }, 400);
    }

    const validation = validateNotificationPayload(payload, decodedToken.sub);
    if (validation.error) {
      return jsonResponse({ error: validation.error }, validation.status || 400);
    }

    const notification = validation.data;

    let serviceAccount;
    try {
      if (!env.FIREBASE_SERVICE_ACCOUNT) {
        throw new Error("FIREBASE_SERVICE_ACCOUNT secret is not configured");
      }
      serviceAccount = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT);
    } catch (err) {
      return jsonResponse({ error: "Server misconfiguration", detail: err.message }, 500);
    }

    try {
      const accessToken = await getGoogleAccessToken(serviceAccount);
      const recipients = await fetchRecipients(projectId, accessToken, notification);

      const fcmData = {
        type: notification.type,
        title: notification.title,
        body: notification.body,
        titleEs: notification.titleEs,
        titleEn: notification.titleEn,
        bodyEs: notification.bodyEs,
        bodyEn: notification.bodyEn,
        senderUid: notification.senderUid,
        listId: notification.listId,
        movieId: notification.movieId,
      };

      const seenTokens = new Set();
      const uniqueTargets = [];
      let skipped = 0;

      for (const recipient of recipients) {
        if (!recipient.token || seenTokens.has(recipient.token)) {
          skipped++;
          continue;
        }
        seenTokens.add(recipient.token);
        uniqueTargets.push(recipient);
      }

      const results = await Promise.allSettled(
        uniqueTargets.map((target) =>
          sendFcmMessage(projectId, accessToken, target.token, fcmData).then(
            () => ({ uid: target.uid, ok: true }),
            (err) => ({ uid: target.uid, ok: false, errorCode: err.code || "UNKNOWN", message: err.message })
          )
        )
      );

      let sent = 0;
      let failed = 0;
      const staleUids = [];

      for (const result of results) {
        if (result.status === "fulfilled" && result.value.ok) {
          sent++;
        } else {
          failed++;
          const info = result.status === "fulfilled" ? result.value : { uid: null, errorCode: "UNKNOWN" };
          if (info.uid && isInvalidTokenError(info.errorCode)) {
            staleUids.push(info.uid);
          }
        }
      }

      let cleanedTokens = 0;
      if (staleUids.length > 0) {
        const cleanResults = await Promise.allSettled(
          staleUids.map((uid) => clearUserFcmToken(projectId, accessToken, uid))
        );
        cleanedTokens = cleanResults.filter((r) => r.status === "fulfilled").length;
      }

      return jsonResponse({
        ok: true,
        sent,
        failed,
        cleanedTokens,
        skipped,
      });
    } catch (err) {
      console.error("Notification dispatch error:", err);
      return jsonResponse({ error: "Failed to dispatch notifications", detail: err.message }, 500);
    }
  },
};

function validateNotificationPayload(payload, authenticatedUid) {
  if (!payload || typeof payload !== "object") {
    return { error: "Payload must be a JSON object", status: 400 };
  }

  const title = toTrimmedString(payload.title, 200);
  const body = toTrimmedString(payload.body, 500);
  if (!title || !body) {
    return { error: "Fields 'title' and 'body' are required", status: 400 };
  }

  if (payload.senderUid && String(payload.senderUid) !== authenticatedUid) {
    return { error: "senderUid does not match authenticated user", status: 403 };
  }

  const isGlobal = Boolean(payload.isGlobal);
  const rawTargets = Array.isArray(payload.targetUserIds) ? payload.targetUserIds : [];
  const targetUserIds = [...new Set(rawTargets.map((u) => String(u).trim()).filter(Boolean))].filter(
    (uid) => uid !== authenticatedUid
  );

  if (!isGlobal && targetUserIds.length === 0) {
    return { error: "No target users provided", status: 400 };
  }

  if (!isGlobal && targetUserIds.length > MAX_TARGET_USERS) {
    return { error: `Too many targetUserIds (max ${MAX_TARGET_USERS})`, status: 400 };
  }

  return {
    data: {
      type: toTrimmedString(payload.type, 40) || (isGlobal ? "NEW_REVIEW" : "MOVIE_ADDED"),
      title,
      body,
      titleEs: toTrimmedString(payload.titleEs, 200) || title,
      titleEn: toTrimmedString(payload.titleEn, 200) || title,
      bodyEs: toTrimmedString(payload.bodyEs, 500) || body,
      bodyEn: toTrimmedString(payload.bodyEn, 500) || body,
      senderUid: authenticatedUid,
      isGlobal,
      targetUserIds,
      listId: toTrimmedString(payload.listId, 128),
      movieId: payload.movieId != null ? String(payload.movieId).slice(0, 64) : "",
    },
  };
}

async function fetchRecipients(projectId, accessToken, notification) {
  if (notification.isGlobal) {
    return fetchAllUserTokens(projectId, accessToken, notification.senderUid);
  }
  const results = await Promise.allSettled(
    notification.targetUserIds.map((uid) => fetchSingleUserToken(projectId, accessToken, uid))
  );
  return results
    .filter((r) => r.status === "fulfilled" && r.value && r.value.token)
    .map((r) => r.value);
}

async function fetchAllUserTokens(projectId, accessToken, excludeUid) {
  const recipients = [];
  let pageToken = null;

  do {
    const params = new URLSearchParams({
      pageSize: "300",
    });
    params.append("mask.fieldPaths", "fcmToken");
    if (pageToken) {
      params.set("pageToken", pageToken);
    }

    const res = await fetch(
      `https://firestore.googleapis.com/v1/projects/${projectId}/databases/(default)/documents/users?${params.toString()}`,
      {
        headers: { Authorization: `Bearer ${accessToken}` },
      }
    );

    if (!res.ok) {
      throw new Error(`Firestore list users failed (${res.status}): ${await res.text()}`);
    }

    const json = await res.json();
    const docs = json.documents || [];

    for (const doc of docs) {
      const uid = doc.name?.split("/").pop();
      if (!uid || uid === excludeUid) continue;
      const token = doc.fields?.fcmToken?.stringValue;
      if (token) {
        recipients.push({ uid, token });
      }
    }

    pageToken = json.nextPageToken || null;
  } while (pageToken);

  return recipients;
}

async function fetchSingleUserToken(projectId, accessToken, uid) {
  const res = await fetch(
    `https://firestore.googleapis.com/v1/projects/${projectId}/databases/(default)/documents/users/${encodeURIComponent(uid)}?mask.fieldPaths=fcmToken`,
    {
      headers: { Authorization: `Bearer ${accessToken}` },
    }
  );

  if (res.status === 404) {
    return null;
  }
  if (!res.ok) {
    throw new Error(`Firestore get user ${uid} failed (${res.status})`);
  }

  const doc = await res.json();
  const token = doc.fields?.fcmToken?.stringValue;
  return token ? { uid, token } : null;
}

async function sendFcmMessage(projectId, accessToken, token, data) {
  const res = await fetch(`https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      message: {
        token,
        data,
        android: {
          priority: "HIGH",
        },
      },
    }),
  });

  if (!res.ok) {
    const text = await res.text();
    let code = `HTTP_${res.status}`;
    try {
      const parsed = JSON.parse(text);
      const details = parsed?.error?.details || [];
      const fcmError = details.find((d) => d["@type"]?.includes("FcmError"));
      if (fcmError?.errorCode) {
        code = fcmError.errorCode;
      } else if (parsed?.error?.status) {
        code = parsed.error.status;
      }
    } catch {
      // ignore parse failure
    }
    const err = new Error(`FCM send failed (${code})`);
    err.code = code;
    throw err;
  }
}

async function clearUserFcmToken(projectId, accessToken, uid) {
  const res = await fetch(
    `https://firestore.googleapis.com/v1/projects/${projectId}/databases/(default)/documents/users/${encodeURIComponent(uid)}?updateMask.fieldPaths=fcmToken`,
    {
      method: "PATCH",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ fields: {} }),
    }
  );
  if (!res.ok) {
    throw new Error(`Failed to clear stale token for ${uid} (${res.status})`);
  }
}

function isInvalidTokenError(code) {
  return code === "UNREGISTERED" || code === "INVALID_ARGUMENT" || code === "NOT_FOUND";
}

async function verifyFirebaseIdToken(token, projectId) {
  const parts = token.split(".");
  if (parts.length !== 3) {
    throw new Error("Malformed JWT");
  }

  const header = JSON.parse(base64UrlDecodeString(parts[0]));
  const payload = JSON.parse(base64UrlDecodeString(parts[1]));

  if (header.alg !== "RS256" || !header.kid) {
    throw new Error("Unsupported JWT algorithm or missing kid");
  }

  const now = Math.floor(Date.now() / 1000);
  if (typeof payload.exp !== "number" || payload.exp <= now) {
    throw new Error("Token expired");
  }
  if (typeof payload.iat !== "number" || payload.iat > now + 60) {
    throw new Error("Token issued in the future");
  }
  if (payload.aud !== projectId) {
    throw new Error("Invalid audience");
  }
  if (payload.iss !== `https://securetoken.google.com/${projectId}`) {
    throw new Error("Invalid issuer");
  }
  if (!payload.sub || typeof payload.sub !== "string") {
    throw new Error("Missing subject");
  }

  const jwks = await getFirebaseJwks();
  const jwk = jwks.find((k) => k.kid === header.kid);
  if (!jwk) {
    throw new Error("Signing key not found");
  }

  const key = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );

  const signingInput = new TextEncoder().encode(`${parts[0]}.${parts[1]}`);
  const signature = base64UrlDecodeBytes(parts[2]);

  const valid = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, signature, signingInput);
  if (!valid) {
    throw new Error("Signature verification failed");
  }

  return payload;
}

async function getFirebaseJwks() {
  const now = Date.now();
  if (cachedJwks && now < cachedJwksExpiry) {
    return cachedJwks;
  }

  const res = await fetch(JWKS_URL);
  if (!res.ok) {
    throw new Error(`Failed to fetch Firebase JWKS (${res.status})`);
  }

  const json = await res.json();
  cachedJwks = json.keys || [];
  cachedJwksExpiry = now + 60 * 60 * 1000; // 1 hora
  return cachedJwks;
}

async function getGoogleAccessToken(serviceAccount) {
  const now = Math.floor(Date.now() / 1000);
  if (cachedAccessToken && now < cachedAccessTokenExpiry - 60) {
    return cachedAccessToken;
  }

  const header = base64UrlEncodeString(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claimSet = base64UrlEncodeString(
    JSON.stringify({
      iss: serviceAccount.client_email,
      scope: TOKEN_SCOPES,
      aud: GOOGLE_TOKEN_URL,
      iat: now,
      exp: now + 3600,
    })
  );

  const signingInput = `${header}.${claimSet}`;
  const privateKey = await importPkcs8PrivateKey(serviceAccount.private_key);
  const signatureBuffer = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    privateKey,
    new TextEncoder().encode(signingInput)
  );
  const signature = base64UrlEncodeBytes(new Uint8Array(signatureBuffer));
  const assertion = `${signingInput}.${signature}`;

  const res = await fetch(GOOGLE_TOKEN_URL, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });

  if (!res.ok) {
    throw new Error(`Google OAuth token exchange failed (${res.status}): ${await res.text()}`);
  }

  const tokenData = await res.json();
  cachedAccessToken = tokenData.access_token;
  cachedAccessTokenExpiry = now + (tokenData.expires_in || 3600);
  return cachedAccessToken;
}

async function importPkcs8PrivateKey(pem) {
  const cleaned = pem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s+/g, "");
  const binary = atob(cleaned);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return crypto.subtle.importKey(
    "pkcs8",
    bytes.buffer,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );
}

function toTrimmedString(value, maxLength) {
  if (typeof value !== "string") return "";
  return value.trim().slice(0, maxLength);
}

function base64UrlDecodeString(input) {
  const bytes = base64UrlDecodeBytes(input);
  return new TextDecoder().decode(bytes);
}

function base64UrlDecodeBytes(input) {
  const base64 = input.replace(/-/g, "+").replace(/_/g, "/");
  const padded = base64 + "=".repeat((4 - (base64.length % 4)) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function base64UrlEncodeString(str) {
  return base64UrlEncodeBytes(new TextEncoder().encode(str));
}

function base64UrlEncodeBytes(bytes) {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function corsHeaders() {
  return {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
  };
}

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...corsHeaders(),
    },
  });
}
