import * as esbuild from "esbuild";
import { denoPlugins } from "@luca/esbuild-deno-loader";

const shared = {
  plugins: [...denoPlugins({ configPath: `${Deno.cwd()}/deno.json` })],
  bundle: true,
  format: "esm" as const,
  platform: "browser" as const,
  target: "es2022",
  minify: false,
};

await Promise.all([
  esbuild.build({
    ...shared,
    entryPoints: ["./frontend/src/chart.ts"],
    outfile: "./src/main/resources/static/js/workbench.js",
  }),
  esbuild.build({
    ...shared,
    entryPoints: ["./frontend/src/compare-all.ts"],
    outfile: "./src/main/resources/static/js/compare-all.js",
  }),
]);

await esbuild.stop();
