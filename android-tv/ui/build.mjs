// A single offline document with no network dependencies or Electron imports.
import { build } from "vite";
import { mkdir, writeFile } from "node:fs/promises";
import { join } from "node:path";

const outDir = process.argv[2];
const { output } = await build({
  configFile: false,
  publicDir: false,
  esbuild: { jsx: "automatic" },
  define: { "process.env.NODE_ENV": '"production"' },
  build: {
    target: "chrome80",
    cssTarget: "chrome80",
    write: false,
    assetsInlineLimit: 1024 * 1024,
    cssCodeSplit: false,
    rollupOptions: {
      input: "android-tv/ui/panel.tsx",
      output: { format: "iife", inlineDynamicImports: true },
    },
  },
});
const script = output.find((entry) => entry.type === "chunk")?.code;
const style = output.find((entry) => entry.fileName.endsWith(".css"))?.source;
if (!script || !style || output.length !== 2) throw new Error("Unexpected Android panel assets");
const html = `<!doctype html>
<html lang="ru" data-ymtv>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'unsafe-inline'; script-src 'unsafe-inline'; base-uri 'none'; form-action 'none'">
<style>${style}</style>
</head>
<body><main id="panel" data-ymtv-sheet></main>
<script>${script.replace(/<\/script/gi, "<\\/script")}</script></body>
</html>`;
await mkdir(outDir, { recursive: true });
await writeFile(join(outDir, "tv-menu.html"), html);
