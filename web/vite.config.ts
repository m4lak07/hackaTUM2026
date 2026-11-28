import { resolve } from "node:path";
import { defineConfig } from "vite";

// Two pages: the public helper sign-up (index.html) and the lawyer's case page (lawyer.html).
export default defineConfig({
  build: {
    rollupOptions: {
      input: {
        main: resolve(import.meta.dirname, "index.html"),
        lawyer: resolve(import.meta.dirname, "lawyer.html"),
      },
    },
  },
});
