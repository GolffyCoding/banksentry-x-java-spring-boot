/** @type {import('next').NextConfig} */
const nextConfig = {
  output: 'standalone',
  reactStrictMode: true,
  // The API base is read at runtime from the browser (NEXT_PUBLIC_API_BASE_URL).
};

module.exports = nextConfig;
