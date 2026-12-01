import crypto from 'node:crypto';
import { NextResponse, type NextRequest } from 'next/server';
import { readServerEnv } from './env';
import { firebaseAppCheck, firebaseAuth } from './firebaseAdmin';
import { getSupabaseAdmin } from './supabaseAdmin';

export interface VerifiedActor {
  uid: string;
  email: string;
  appCheckVerified: boolean;
  ipHash: string;
  isAdminClaim: boolean;
}

export class HttpApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
  ) {
    super(message);
  }
}

export function jsonError(err: unknown): NextResponse {
  if (err instanceof HttpApiError) {
    return NextResponse.json({ error: err.code, message: err.message }, { status: err.status });
  }
  const msg = err instanceof Error ? err.message : 'Internal server error';
  return NextResponse.json({ error: 'INTERNAL_ERROR', message: msg }, { status: 500 });
}

export function hashIp(req: NextRequest): string {
  const fwd = req.headers.get('x-forwarded-for') ?? '';
  const ip = fwd.split(',')[0]?.trim() || req.headers.get('x-real-ip') || 'unknown';
  return crypto.createHash('sha256').update(ip).digest('hex').slice(0, 24);
}

export async function enforceRateLimit(key: string, limit: number, windowSec: number): Promise<void> {
  const supabase = getSupabaseAdmin();
  const { data, error } = await supabase.rpc('check_rate_limit', {
    p_key: key,
    p_limit: limit,
    p_window_sec: windowSec,
  });
  if (error) throw new HttpApiError(500, 'RATE_LIMIT_ERROR', error.message);
  if (data === false) {
    throw new HttpApiError(429, 'RATE_LIMITED', 'Too many requests, please wait a moment.');
  }
}

async function verifyBearerAndAppCheck(req: NextRequest): Promise<VerifiedActor> {
  const authHeader = req.headers.get('authorization') ?? '';
  if (!authHeader.startsWith('Bearer ')) {
    throw new HttpApiError(401, 'UNAUTHORIZED', 'Missing Bearer Firebase ID token.');
  }
  const idToken = authHeader.slice(7).trim();
  if (!idToken) throw new HttpApiError(401, 'UNAUTHORIZED', 'Empty Bearer token.');

  let decoded;
  try {
    decoded = await firebaseAuth().verifyIdToken(idToken, true);
  } catch {
    throw new HttpApiError(401, 'INVALID_TOKEN', 'Invalid or revoked authentication token.');
  }

  const env = readServerEnv();
  const appCheckToken = req.headers.get('x-firebase-appcheck')?.trim() ?? '';
  let appCheckVerified = false;
  if (appCheckToken) {
    try {
      await firebaseAppCheck().verifyToken(appCheckToken);
      appCheckVerified = true;
    } catch {
      if (env.appCheckEnforce) {
        throw new HttpApiError(401, 'APP_CHECK_FAILED', 'Invalid Firebase App Check token.');
      }
    }
  } else if (env.appCheckEnforce) {
    throw new HttpApiError(401, 'APP_CHECK_REQUIRED', 'Missing X-Firebase-AppCheck header.');
  }

  return {
    uid: decoded.uid,
    email: String(decoded.email ?? '').toLowerCase(),
    appCheckVerified,
    ipHash: hashIp(req),
    isAdminClaim: decoded.admin === true,
  };
}

export async function requireUserAuth(
  req: NextRequest,
  rateBucket = 'api',
  limit = 60,
  windowSec = 60,
): Promise<VerifiedActor> {
  const actor = await verifyBearerAndAppCheck(req);
  await enforceRateLimit(`u:${rateBucket}:${actor.uid}`, limit, windowSec);
  await enforceRateLimit(`ip:${rateBucket}:${actor.ipHash}`, limit * 2, windowSec);

  const supabase = getSupabaseAdmin();
  const { data: userRow } = await supabase
    .from('users')
    .select('uid, is_banned, ban_reason')
    .eq('uid', actor.uid)
    .maybeSingle();

  if (userRow?.is_banned) {
    throw new HttpApiError(
      403,
      'USER_BANNED',
      userRow.ban_reason || 'Account is suspended by administrator.',
    );
  }
  return actor;
}

export async function tryOptionalUserAuth(req: NextRequest): Promise<VerifiedActor | null> {
  const authHeader = req.headers.get('authorization') ?? '';
  if (!authHeader.startsWith('Bearer ')) return null;
  try {
    return await requireUserAuth(req, 'bootstrap', 120, 60);
  } catch {
    return null;
  }
}

export function isAuthorizedAdminActor(
  actor: { email: string; isAdminClaim: boolean },
  allowlistEmails: string[],
  dbAdminRow: { is_active?: boolean } | null,
): boolean {
  if (dbAdminRow?.is_active === true) return true;
  if (actor.isAdminClaim) return true;
  if (actor.email && allowlistEmails.includes(actor.email.toLowerCase())) return true;
  return false;
}

export async function requireAdminAuth(req: NextRequest): Promise<VerifiedActor> {
  const actor = await verifyBearerAndAppCheck(req);
  const env = readServerEnv();
  const supabase = getSupabaseAdmin();
  const { data: adminRow } = await supabase
    .from('admin_users')
    .select('uid, is_active')
    .eq('uid', actor.uid)
    .maybeSingle();

  if (!isAuthorizedAdminActor(actor, env.adminAllowlistEmails, adminRow)) {
    throw new HttpApiError(403, 'ADMIN_FORBIDDEN', 'Administrator privilege required.');
  }
  return actor;
}

export async function logAdminAction(params: {
  admin: VerifiedActor;
  action: string;
  targetType: string;
  targetId: string;
  reason?: string;
  payload?: Record<string, unknown>;
}): Promise<void> {
  const supabase = getSupabaseAdmin();
  await supabase.from('admin_audit_logs').insert({
    admin_uid: params.admin.uid,
    admin_email: params.admin.email,
    action: params.action,
    target_type: params.targetType,
    target_id: params.targetId,
    reason: params.reason ?? '',
    payload_json: params.payload ?? {},
  });
}

export function requireCronAuth(req: NextRequest): void {
  const env = readServerEnv();
  if (!env.cronSecret || env.cronSecret.length < 16) {
    throw new HttpApiError(500, 'CRON_MISCONFIGURED', 'CRON_SECRET is not configured.');
  }
  const authHeader = req.headers.get('authorization') ?? '';
  const provided = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
  const a = Buffer.from(provided, 'utf8');
  const b = Buffer.from(env.cronSecret, 'utf8');
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
    throw new HttpApiError(401, 'CRON_UNAUTHORIZED', 'Invalid Cron bearer secret.');
  }
}
