'use client';

import { useState } from 'react';

interface Props {
  onAuthenticated: (idToken: string, email: string) => void;
}

export function AdminAuthPanel({ onAuthenticated }: Props) {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [manualToken, setManualToken] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  async function handleEmailSignIn(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    const apiKey = process.env.NEXT_PUBLIC_FIREBASE_API_KEY ?? '';
    if (!apiKey) {
      setError('NEXT_PUBLIC_FIREBASE_API_KEY is not configured yet. Paste a Firebase ID token below or configure .env.');
      return;
    }
    setLoading(true);
    try {
      const res = await fetch(
        `https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${encodeURIComponent(apiKey)}`,
        {
          method: 'POST',
          headers: { 'content-type': 'application/json' },
          body: JSON.stringify({ email: email.trim(), password, returnSecureToken: true }),
        },
      );
      const data = (await res.json()) as { idToken?: string; email?: string; error?: { message?: string } };
      if (!res.ok || !data.idToken) {
        throw new Error(data.error?.message ?? 'Sign-in failed');
      }
      onAuthenticated(data.idToken, data.email ?? email.trim());
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Sign-in failed');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="mx-auto max-w-md rounded-3xl border border-pink-200 bg-white p-8 shadow-sm">
      <h1 className="text-xl font-bold text-[#1F0416]">InLove Admin Portal</h1>
      <p className="mt-1 text-sm text-[#4A1934]">
        Sign in with your allowlisted Firebase Admin account.
      </p>

      {error && (
        <div className="mt-4 rounded-xl bg-red-50 p-3 text-xs text-red-700">{error}</div>
      )}

      <form onSubmit={handleEmailSignIn} className="mt-5 space-y-3">
        <input
          type="email"
          required
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          placeholder="Admin Email"
          className="w-full rounded-xl border border-pink-200 px-3.5 py-2.5 text-sm outline-none focus:border-[#C2185B]"
        />
        <input
          type="password"
          required
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          placeholder="Password"
          className="w-full rounded-xl border border-pink-200 px-3.5 py-2.5 text-sm outline-none focus:border-[#C2185B]"
        />
        <button
          type="submit"
          disabled={loading}
          className="w-full rounded-xl bg-[#C2185B] py-2.5 text-sm font-semibold text-white hover:bg-[#9C1249] disabled:opacity-60"
        >
          {loading ? 'Verifying...' : 'Sign In'}
        </button>
      </form>

      <div className="mt-6 border-t border-pink-100 pt-4">
        <p className="text-xs font-medium text-[#4A1934]">Or authenticate with Firebase ID Token</p>
        <div className="mt-2 flex gap-2">
          <input
            type="password"
            value={manualToken}
            onChange={(e) => setManualToken(e.target.value)}
            placeholder="Bearer ID token"
            className="flex-1 rounded-xl border border-pink-200 px-3 py-2 text-xs outline-none focus:border-[#C2185B]"
          />
          <button
            type="button"
            onClick={() => manualToken.trim() && onAuthenticated(manualToken.trim(), 'Token Admin')}
            className="rounded-xl border border-pink-300 px-3 py-2 text-xs font-semibold text-[#C2185B] hover:bg-pink-50"
          >
            Enter
          </button>
        </div>
      </div>
    </div>
  );
}
