import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

export default defineConfig({
  plugins: [react(), tailwindcss()],
  // Prompts and schemas live in ../prompts (shared with the Kotlin apps).
  server: { fs: { allow: [".."] } },
});
