/** Types of the Vite plugin for the preview, for `vite.config.ts`. */
import type { Plugin } from 'vite';

/** Reads the files to deliver, by their path at the server. */
export function readAssets(folder: string): Promise<Map<string, Buffer>>;

/** Creates the plugin that delivers fonts and decoders of pdf.js. */
export function pdfjsAssets(): Plugin;
