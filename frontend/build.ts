import * as esbuild from "npm:esbuild@0.25.1";
import { denoPlugins } from "jsr:@luca/esbuild-deno-loader@0.11.1";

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
