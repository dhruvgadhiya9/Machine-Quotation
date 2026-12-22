import '@testing-library/jest-dom/vitest'

// jsdom lacks matchMedia, which Ant Design's responsive utilities use.
Object.defineProperty(window, 'matchMedia', {
  writable: true,
  value: (query: string) => ({
    matches: false,
    media: query,
    onchange: null,
    addListener: () => {},
    removeListener: () => {},
    addEventListener: () => {},
    removeEventListener: () => {},
    dispatchEvent: () => false,
  }),
})

window.getComputedStyle = ((original) => (elt: Element) => original(elt))(window.getComputedStyle)
