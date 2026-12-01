#!/usr/bin/env node
// Generates an Ed25519 keypair for signing offline-verifiable InLove VIP JWTs.
// Private PEM goes ONLY into Vercel Environment Variables (ENTITLEMENT_SIGNING_PRIVATE_KEY_PEM).
// Public PEM (single-line base64/PEM) can safely be placed in Android/iOS app configs.
import crypto from 'node:crypto';

const { privateKey, publicKey } = crypto.generateKeyPairSync('ed25519', {
  publicKeyEncoding: { type: 'spki', format: 'pem' },
  privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
});

const escapedPriv = privateKey.replace(/\r?\n/g, '\\n');
const escapedPub = publicKey.replace(/\r?\n/g, '\\n');

console.log('=== InLove Ed25519 Entitlement Keys ===\n');
console.log('1) Put these in Vercel Environment Variables (SERVER ONLY):');
console.log(`ENTITLEMENT_SIGNING_KEY_ID=inlove-ed25519-v1`);
console.log(`ENTITLEMENT_SIGNING_PRIVATE_KEY_PEM="${escapedPriv}"`);
console.log(`ENTITLEMENT_VERIFY_PUBLIC_KEY_PEM="${escapedPub}"\n`);
console.log('2) Put ONLY the public key below into root .env / iOS Secrets.xcconfig:');
console.log(`ENTITLEMENT_VERIFY_PUBLIC_KEY=${Buffer.from(publicKey, 'utf8').toString('base64')}`);
