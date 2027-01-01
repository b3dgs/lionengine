// Browser smoke test of the built site (ADR-0350 decision 8): serves .vitepress/dist under its base, visits every page
// of both languages in the light and the dark theme with Chromium, and fails on a console error, a page error or a
// failed request. On one page with a screenshot it checks that a click opens the viewer with an enlarged image. It
// starts every game linked by the page of the games when the site holds them (dist/play, ADR-0554).
// Run after `npm run build`: `npm run test:smoke`. Set PW_CHROMIUM_PATH to use an installed Chromium instead of the
// one that `npx playwright install chromium` downloads (CI uses the default).
import { createServer } from 'node:http'
import { existsSync, readdirSync, readFileSync, statSync } from 'node:fs'
import { extname, join, normalize, relative, sep } from 'node:path'
import { fileURLToPath } from 'node:url'
import { chromium } from 'playwright'

const DIST = fileURLToPath(new URL('../.vitepress/dist', import.meta.url))
const BASE = process.env.SITE_BASE ?? '/lionengine/'
/** The games of web/showcase, copied into the site by website.yml; a local build of the site has none. */
const GAMES = join(DIST, 'play')
/** The page that links the games, and the number of games. */
const GAMES_PAGE = '05-play/'
const GAMES_COUNT = 10
/** Title of the launcher of the games, which the address without a game opens, written as the name of a game. */
const LAUNCHER = 'lionengine-showcase'
/** Longest load of a game, in milliseconds. */
const GAME_TIMEOUT = 60_000
/** The page whose screenshot is clicked to open the viewer. */
const VIEWER_PAGE = '04-platform-game/01-the-plan'
/** Smallest width of the enlarged screenshot, in CSS pixels. */
const VIEWER_WIDTH = 640
const THEMES = ['light', 'dark']
const TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.woff2': 'font/woff2',
  '.txt': 'text/plain; charset=utf-8',
  '.wasm': 'application/wasm'
}

/** Returns the pages of the built site, as paths under the base without extension ("" is the home page). */
function pages(directory = DIST) {
  const found = []
  for (const entry of readdirSync(directory, { withFileTypes: true })) {
    const path = join(directory, entry.name)
    if (entry.isDirectory()) {
      if (entry.name !== 'assets' && path !== GAMES) {
        found.push(...pages(path))
      }
    } else if (entry.name.endsWith('.html') && entry.name !== '404.html') {
      const page = relative(DIST, path).split(sep).join('/').replace(/\.html$/, '')
      found.push(page === 'index' ? '' : page.replace(/\/index$/, '/'))
    }
  }
  return found.sort()
}

/** Resolves a request path under the base to a file of the build, as a static host does. */
function resolve(pathname) {
  if (!pathname.startsWith(BASE)) {
    return null
  }
  const relativePath = normalize(decodeURIComponent(pathname.slice(BASE.length)))
  if (relativePath.startsWith('..')) {
    return null
  }
  const base = join(DIST, relativePath)
  for (const candidate of [base, `${base}.html`, join(base, 'index.html')]) {
    if (existsSync(candidate) && statSync(candidate).isFile()) {
      return candidate
    }
  }
  return null
}

const server = createServer((request, response) => {
  const file = resolve(new URL(request.url ?? '/', 'http://localhost').pathname)
  if (file === null) {
    response.writeHead(404, { 'content-type': TYPES['.txt'] })
    response.end('Not found')
    return
  }
  response.writeHead(200, { 'content-type': TYPES[extname(file)] ?? 'application/octet-stream' })
  response.end(readFileSync(file))
})
await new Promise((done) => server.listen(0, '127.0.0.1', done))
const origin = `http://127.0.0.1:${server.address().port}`

const list = pages()
if (list.length === 0) {
  console.error(`No page in ${DIST}: run "npm run build" first.`)
  process.exit(1)
}

const problems = []
const browser = await chromium.launch({
  executablePath: process.env.PW_CHROMIUM_PATH || undefined,
  args: ['--enable-unsafe-swiftshader']
})
let visits = 0
let games = 0

/** Adds what goes wrong on a page to the problems, with the name "where" returns. */
function watch(page, where) {
  page.on('console', (message) => {
    if (message.type() === 'error') {
      problems.push(`${where()}: console error: ${message.text()}`)
    }
  })
  page.on('pageerror', (error) => problems.push(`${where()}: page error: ${error.message}`))
  page.on('requestfailed', (request) => problems.push(`${where()}: request failed: ${request.url()}`))
  page.on('response', (response) => {
    if (response.status() >= 400) {
      problems.push(`${where()}: HTTP ${response.status()}: ${response.url()}`)
    }
  })
}

/** Follows each link of the page of the games: the game loads, and its loop draws. */
async function playGames() {
  const page = await browser.newPage({ viewport: { width: 640, height: 360 } })
  await page.goto(`${origin}${BASE}${GAMES_PAGE}`, { waitUntil: 'networkidle' })
  const links = await page.$$eval('.games a', (cards) => cards.map((card) => card.href))
  const launcher = await page.$eval('a.launcher', (link) => link.href)
  await page.close()
  if (links.length !== GAMES_COUNT) {
    problems.push(`${GAMES_PAGE}: ${links.length} games linked, ${GAMES_COUNT} expected`)
  }
  for (const link of [launcher, ...links]) {
    const name = new URL(link).searchParams.get('arg') ?? LAUNCHER
    const game = await browser.newPage({ viewport: { width: 640, height: 360 } })
    watch(game, () => name)
    await game.goto(link)
    try {
      // The launcher takes the progress bar away when the game starts, and gives its title to the tab.
      await game.waitForFunction(
        (title) => !document.getElementById('progress') && document.title.toLowerCase().replaceAll(' ', '-') === title,
        name,
        { timeout: GAME_TIMEOUT }
      )
      await game.waitForTimeout(1000)
      games++
    } catch (error) {
      problems.push(`${name}: not started: ${error.message}`)
    }
    await game.close()
  }
}
try {
  for (const theme of THEMES) {
    const context = await browser.newContext({ viewport: { width: 1280, height: 800 } })
    await context.addInitScript((value) => localStorage.setItem('vitepress-theme-appearance', value), theme)
    const page = await context.newPage()
    let where = ''
    watch(page, () => where)

    for (const path of list) {
      where = `${theme} ${path || '/'}`
      await page.goto(`${origin}${BASE}${path}`, { waitUntil: 'networkidle' })
      await page.waitForSelector('.VPContent')
      const dark = await page.evaluate(() => document.documentElement.classList.contains('dark'))
      if (dark !== (theme === 'dark')) {
        problems.push(`${where}: the ${theme} theme is not applied`)
      }
      visits++
    }

    for (const prefix of ['', 'fr/']) {
      where = `${theme} ${prefix}${VIEWER_PAGE} (viewer)`
      await page.goto(`${origin}${BASE}${prefix}${VIEWER_PAGE}`, { waitUntil: 'networkidle' })
      await page.click('.vp-doc img[src*="/shots/"]')
      await page.waitForSelector('dialog.shot-viewer[open] img')
      const width = await page.evaluate(
        () => document.querySelector('dialog.shot-viewer img')?.getBoundingClientRect().width ?? 0
      )
      if (width < VIEWER_WIDTH) {
        problems.push(`${where}: the enlarged screenshot is ${width} pixels wide, at least ${VIEWER_WIDTH} expected`)
      }
      await page.keyboard.press('Escape')
    }
    await context.close()
  }
  if (existsSync(GAMES)) {
    await playGames()
  }
} finally {
  await browser.close()
  server.close()
}

if (problems.length > 0) {
  console.error(`${problems.length} problem(s) found:`)
  for (const problem of problems) {
    console.error(`  - ${problem}`)
  }
  process.exit(1)
}
console.log(`OK: ${visits} visits of ${list.length} page(s) (both languages) in ${THEMES.join(' and ')} themes, the viewer opens, ${games} game(s) started.`)
