import { defineConfig } from 'vite';
import { svelte } from '@sveltejs/vite-plugin-svelte';

// Gera os assets em src/main/resources/static/dist com hash no nome e um manifest.json.
// O bean ViteManifest (Java) lê o manifest: ${@vite.js('app')}, ${@vite.css('app')}.
export default defineConfig(({ mode }) => ({
  plugins: [svelte()],
  base: '/dist/',
  css: {
    preprocessorOptions: {
      scss: {
        quietDeps: true,
        silenceDeprecations: ['import', 'global-builtin', 'color-functions', 'mixed-decls', 'if-function'],
      },
    },
  },
  build: {
    outDir: '../src/main/resources/static/dist',
    emptyOutDir: true,
    manifest: true,
    sourcemap: mode === 'development',
    minify: mode !== 'development',
    rolldownOptions: {
      input: {
        app: 'src/app/main.js',
      },
      output: {
        advancedChunks: {
          groups: [{ name: 'vendor', test: /node_modules[\\/](bootstrap|@popperjs|@fortawesome)/ }],
        },
      },
    },
  },
}));
