import Link from 'next/link';

export default function HomePage() {
  return (
    <main className="mx-auto max-w-3xl px-6 py-16">
      <div className="rounded-3xl border border-pink-200 bg-white p-10 shadow-sm">
        <span className="inline-block rounded-full bg-pink-100 px-3 py-1 text-xs font-semibold text-pink-800">
          InLove Cloud Platform
        </span>
        <h1 className="mt-4 text-3xl font-bold text-[#1F0416]">
          InLove: Couple Days &amp; Anniversary Assistant
        </h1>
        <p className="mt-3 text-base text-[#4A1934]">
          Online couple sync, country-aware holiday reminders, curated gift concierge, and secure
          subscription verification powered by Vercel &amp; Supabase.
        </p>
        <div className="mt-8 flex flex-wrap gap-3">
          <Link
            href="/admin"
            className="rounded-xl bg-[#C2185B] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#9C1249]"
          >
            Admin Console
          </Link>
          <Link
            href="/privacy"
            className="rounded-xl border border-pink-200 px-5 py-2.5 text-sm font-semibold text-[#4A1934] hover:bg-pink-50"
          >
            Privacy Policy
          </Link>
          <Link
            href="/terms"
            className="rounded-xl border border-pink-200 px-5 py-2.5 text-sm font-semibold text-[#4A1934] hover:bg-pink-50"
          >
            Terms of Service
          </Link>
          <Link
            href="/delete-account"
            className="rounded-xl border border-pink-200 px-5 py-2.5 text-sm font-semibold text-[#4A1934] hover:bg-pink-50"
          >
            Delete Account
          </Link>
        </div>
      </div>
    </main>
  );
}
