// Configuration of the tutorial website (ADR-0338). The labels of each language are in locales/<lang>.json; the
// navigation is built from the folders of src/ (sidebar.mts).
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { defineConfig, type DefaultTheme, type LocaleSpecificConfig } from 'vitepress'
import { sidebar } from './sidebar.mts'

const SRC = fileURLToPath(new URL('../src', import.meta.url))
const REPOSITORY = 'https://github.com/b3dgs/lionengine'
/** The folder of each translation under src/, English being the root. */
const TRANSLATIONS = ['fr']

/** Labels of one language. */
type Labels = Record<string, any>

function labels(lang: string): Labels {
  return JSON.parse(readFileSync(new URL(`./locales/${lang}.json`, import.meta.url), 'utf-8'))
}

function locale(lang: string, prefix: string): LocaleSpecificConfig<DefaultTheme.Config> & { label: string } {
  const l = labels(lang)
  return {
    label: l.label,
    lang: l.lang,
    description: l.description,
    themeConfig: {
      nav: l.nav,
      sidebar: sidebar(SRC, prefix),
      editLink: { pattern: `${REPOSITORY}/edit/rewrite/v11/website/src/:path`, text: l.editLink },
      footer: { message: l.footer },
      outline: { level: [2, 3], label: l.outline },
      docFooter: l.docFooter,
      darkModeSwitchLabel: l.darkModeSwitchLabel,
      lightModeSwitchTitle: l.lightModeSwitchTitle,
      darkModeSwitchTitle: l.darkModeSwitchTitle,
      sidebarMenuLabel: l.sidebarMenuLabel,
      returnToTopLabel: l.returnToTopLabel,
      langMenuLabel: l.langMenuLabel,
      notFound: l.notFound
    }
  }
}

export default defineConfig({
  title: 'LionEngine',
  srcDir: 'src',
  // GitHub Pages project address; a custom domain sets SITE_BASE=/ (ADR-0338 decision 14).
  base: process.env.SITE_BASE ?? '/lionengine/',
  cleanUrls: true,
  lastUpdated: false,
  head: [['link', { rel: 'icon', type: 'image/svg+xml', href: `${process.env.SITE_BASE ?? '/lionengine/'}logo.svg` }]],
  markdown: {
    theme: { light: 'github-light', dark: 'github-dark' },
    lineNumbers: false
  },
  locales: {
    root: locale('en', ''),
    ...Object.fromEntries(TRANSLATIONS.map((lang) => [lang, { ...locale(lang, lang), link: `/${lang}/` }]))
  },
  themeConfig: {
    logo: '/logo.svg',
    socialLinks: [{ icon: 'github', link: REPOSITORY }],
    search: {
      provider: 'local',
      options: {
        locales: Object.fromEntries(TRANSLATIONS.map((lang) => [lang, labels(lang).search]))
      }
    }
  }
})
