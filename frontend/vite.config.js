import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// In dev, calls to /api/* are forwarded to the Spring Boot backend,
// so there are no CORS problems while developing.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    allowedHosts: true, // lets tunnel URLs (ngrok / cloudflared) work
    proxy: {
      "/api": {
        target: "http://localhost:8080",
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, ""),
      },
    },
  },
});
