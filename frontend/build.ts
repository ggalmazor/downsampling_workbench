import * as esbuild from "npm:esbuild@0.25.1";
import { denoPlugins } from "jsr:@luca/esbuild-deno-loader@0.11.1";

await esbuild.build({
  plugins: [...denoPlugins({ configPath: `${Deno.cwd()}/deno.json` })],
  entryPoints: ["./frontend/src/chart.ts"],
  bundle: true,
  outfile: "./src/main/resources/static/js/workbench.js",
  format: "esm",
  platform: "browser",
  target: "es2022",
  minify: false,
});

await esbuild.stop();
