// Screenshot viewer (ADR-0338 decision 6). A screenshot is an image of a page whose path holds "/shots/": the page
// shows it small; a click shows it enlarged by an integer factor, with square pixels, at least 640 pixels wide when
// the window allows it. A click, Escape or the close button hides it.

/** Width the enlarged screenshot reaches when the window allows it, in CSS pixels. */
const TARGET_WIDTH = 640
/** Part of the window the enlarged screenshot may fill. */
const FILL = 0.92

/** Returns the integer factor of a screenshot of the given size in a window of the given size. */
export function factor(width: number, height: number, windowWidth: number, windowHeight: number): number {
  const fit = Math.floor(Math.min((windowWidth * FILL) / width, (windowHeight * FILL) / height))
  const wanted = Math.ceil(TARGET_WIDTH / width)
  return Math.max(1, Math.min(fit, wanted))
}

/** Installs the viewer once on the document. */
export function installViewer(document: Document): void {
  if (document.querySelector('dialog.shot-viewer')) {
    return
  }
  const dialog = document.createElement('dialog')
  dialog.className = 'shot-viewer'
  const image = document.createElement('img')
  const caption = document.createElement('p')
  const close = document.createElement('button')
  close.type = 'button'
  close.className = 'shot-viewer-close'
  close.setAttribute('aria-label', 'Close')
  close.textContent = '×'
  dialog.append(close, image, caption)
  document.body.append(dialog)
  dialog.addEventListener('click', () => dialog.close())

  document.addEventListener('click', (event) => {
    const target = event.target
    if (!(target instanceof HTMLImageElement) || !target.closest('.vp-doc') || !target.src.includes('/shots/')) {
      return
    }
    event.preventDefault()
    const scale = factor(target.naturalWidth, target.naturalHeight, window.innerWidth, window.innerHeight)
    image.src = target.src
    image.alt = target.alt
    image.width = target.naturalWidth * scale
    image.height = target.naturalHeight * scale
    caption.textContent = target.alt
    dialog.showModal()
  })
}
