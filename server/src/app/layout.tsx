import type { Metadata } from 'next';
import './globals.css';

export const metadata: Metadata = {
  title: 'InLove Cloud & Admin Console',
  description: 'InLove backend services, legal pages, and administrator portal.',
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body className="min-h-screen antialiased">{children}</body>
    </html>
  );
}
