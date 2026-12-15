import { defineConfig } from "vite";
import react from "@vitejs/plugin-react-swc";

// In development (npm run dev) the React app runs on :5173 and forwards API calls
// to the Spring Boot backend on :8080. In Docker, nginx does this forwarding instead.
const backend = process.env.BACKEND_URL ?? "http://localhost:8080";

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      "/api": { target: backend, changeOrigin: false },
      "/previews": { target: backend, changeOrigin: false },
    },
  },
  preview: {
    port: 4173,
    proxy: {
      "/api": { target: backend, changeOrigin: false },
      "/previews": { target: backend, changeOrigin: false },
    },
  },
});
