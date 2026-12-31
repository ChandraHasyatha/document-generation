import '@testing-library/jest-dom/vitest';
import '@mantine/core/styles.css';

Object.defineProperty(window, 'matchMedia', {
  writable: true,
  configurable: true,
  value: (query: string): MediaQueryList => {
    const listeners = new Set<EventListenerOrEventListenerObject>();
    const mediaQueryList = {
      matches: false,
      media: query,
      onchange: null as ((this: MediaQueryList, event: MediaQueryListEvent) => unknown) | null,
      addListener(listener: ((this: MediaQueryList, event: MediaQueryListEvent) => unknown) | null) {
        if (listener) listeners.add(listener as EventListener);
      },
      removeListener(listener: ((this: MediaQueryList, event: MediaQueryListEvent) => unknown) | null) {
        if (listener) listeners.delete(listener as EventListener);
      },
      addEventListener(type: string, listener: EventListenerOrEventListenerObject | null) {
        if (type === 'change' && listener) listeners.add(listener);
      },
      removeEventListener(type: string, listener: EventListenerOrEventListenerObject | null) {
        if (type === 'change' && listener) listeners.delete(listener);
      },
      dispatchEvent(event: Event) {
        if (event.type === 'change') {
          const mediaEvent = event as MediaQueryListEvent;
          mediaQueryList.onchange?.call(mediaQueryList as MediaQueryList, mediaEvent);
          for (const listener of listeners) {
            if (typeof listener === 'function') listener.call(mediaQueryList as MediaQueryList, mediaEvent);
            else listener.handleEvent(mediaEvent);
          }
        }
        return true;
      },
    };
    return mediaQueryList as MediaQueryList;
  },
});

class TestResizeObserver implements ResizeObserver {
  constructor(_callback: ResizeObserverCallback) {}

  observe(_target: Element, _options?: ResizeObserverOptions): void {}

  unobserve(_target: Element): void {}

  disconnect(): void {}
}

globalThis.ResizeObserver = TestResizeObserver;

Element.prototype.scrollIntoView = (): void => {};

let nextBlobUrl = 0;
Object.defineProperty(URL, 'createObjectURL', {
  configurable: true,
  value: (): string => `blob:test-${++nextBlobUrl}`,
});
Object.defineProperty(URL, 'revokeObjectURL', { configurable: true, value: (): void => {} });
