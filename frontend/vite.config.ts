import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

// SPA servida pelo próprio servidor (ADR-02). Em desenvolvimento, /api vai para 127.0.0.1:8080.
export default defineConfig({
  plugins: [react()],
  server: {
    host: "127.0.0.1",
    port: 5173,
    strictPort: true,
    proxy: {
      "/api": "http://127.0.0.1:8080",
    },
  },
  build: {
    outDir: "dist",
    emptyOutDir: true,
  },
});
