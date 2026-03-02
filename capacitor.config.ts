import type { CapacitorConfig } from '@capacitor/cli';

// Normalize to a valid http(s) URL; default falls back to tunnel URL.
const normalizeUrl = (val?: string) => {
  const trimmed = (val || '').trim();
  if (!trimmed) return undefined;
  return /^https?:\/\//i.test(trimmed) ? trimmed : `https://${trimmed}`;
};

const envUrl = normalizeUrl(process.env.WEB_START_URL || process.env.START_URL);
// Default to production unless env overrides it.
const startUrl = envUrl || 'https://www.book.love';
const isHttp = startUrl.startsWith('http://');

const config: CapacitorConfig = {
  appId: 'com.book.booklove',
  appName: 'Book Love',
  webDir: 'www',
  plugins: {
    PushNotifications: {
      presentationOptions: ['badge', 'sound', 'alert'],
    },
  },
  server: {
    url: startUrl,
    cleartext: isHttp,
    // Keep Book Love (and its immediate subdomains) inside the WebView; open everything else externally.
    allowNavigation: ['book.love', '*.book.love'],
  },
  android: {
    appendUserAgent: ' BookLoveApp/1.0',
  },
};

export default config;
