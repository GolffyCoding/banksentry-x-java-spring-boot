import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "BANKSENTRY X — แพลตฟอร์มความมั่นคงปลอดภัยและข่าวกรองธุรกรรม",
  description: "Enterprise AI Security & Transaction Intelligence Platform",
  manifest: "/manifest.webmanifest",
  icons: {
    icon: "/banksentryx-icon.png",
    apple: "/icons/icon-192.png",
  },
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="th" data-theme="light">
      <head>
        <link rel="preconnect" href="https://fonts.googleapis.com" />
        <link rel="preconnect" href="https://fonts.gstatic.com" crossOrigin="anonymous" />
        <link
          href="https://fonts.googleapis.com/css2?family=Noto+Sans+Thai:wght@400;500;600;700&family=Inter:wght@400;500;600;700&display=swap"
          rel="stylesheet"
        />
      </head>
      <body>{children}</body>
    </html>
  );
}
