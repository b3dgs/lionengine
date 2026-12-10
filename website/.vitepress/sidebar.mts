// Navigation built from the folders of the pages (ADR-0338): a chapter is a folder "NN-slug" with an index.md, a page
// is a file "NN-slug.md" in it, both ordered by their number and named by the "title" of their front-matter. Adding a
// page adds a file: nothing to list here.
import { readdirSync, readFileSync, existsSync } from 'node:fs'
import { join } from 'node:path'
import type { DefaultTheme } from 'vitepress'

const NUMBERED = /^\d{2}-[a-z0-9-]+$/

/** Reads the "title" of the front-matter of a page. */
function title(file: string): string {
  const text = readFileSync(file, 'utf-8')
  const block = /^---\r?\n([\s\S]*?)\r?\n---/.exec(text)
  const line = block ? /^title:\s*(.+)$/m.exec(block[1]) : null
  if (!line) {
    throw new Error(`No "title" in the front-matter of ${file}`)
  }
  return line[1].trim().replace(/^(['"])(.*)\1$/, '$2')
}

/**
 * Returns the sidebar of one language.
 *
 * @param src The source folder of the site.
 * @param prefix The folder of the language under the source folder, empty for English.
 */
export function sidebar(src: string, prefix: string): DefaultTheme.SidebarItem[] {
  const root = join(src, prefix)
  const base = prefix ? `/${prefix}/` : '/'
  return readdirSync(root, { withFileTypes: true })
    .filter((entry) => entry.isDirectory() && NUMBERED.test(entry.name))
    .map((entry) => entry.name)
    .sort()
    .filter((chapter) => existsSync(join(root, chapter, 'index.md')))
    .map((chapter) => ({
      text: title(join(root, chapter, 'index.md')),
      link: `${base}${chapter}/`,
      collapsed: false,
      items: readdirSync(join(root, chapter))
        .filter((file) => file.endsWith('.md') && NUMBERED.test(file.slice(0, -3)))
        .sort()
        .map((file) => ({
          text: title(join(root, chapter, file)),
          link: `${base}${chapter}/${file.slice(0, -3)}`
        }))
    }))
}
