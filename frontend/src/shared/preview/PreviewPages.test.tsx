/**
 * Tests of the area with the pages (032 FR-006 to FR-009, FR-014, FR-030, FR-032, FR-033; research R6).
 */
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  AREA_HEIGHT,
  stubLayout,
  testDocument,
  type TestDocument,
  type TestLayout,
} from '../../test/preview';
import { PreviewPages } from './PreviewPages';
import { initialView, zoomTo, type ViewState } from './viewState';

/** Width of the visible part; the square pages are as high. */
const WIDTH = 500;

/** The layout of the test. */
let layout: TestLayout;

/** What the pages report. */
const onProblem = vi.fn();
const onDownload = vi.fn();

/** The current view and the way to change it like the toolbar. */
let view: ViewState;
let setView: (next: ViewState) => void;

/** Properties of {@link Preview}. */
interface PreviewProps {
  /** The document. */
  readonly file: TestDocument;
  /** The view at the start. */
  readonly start: ViewState;
  /** Describes a page whose text cannot be read. */
  readonly describePage?: (page: number) => string;
}

/**
 * The pages with a view that they may change.
 *
 * @param props the properties
 * @returns the pages
 */
function Preview(props: PreviewProps): React.JSX.Element {
  const { file, start, describePage } = props;
  const [current, setCurrent] = useState(start);
  // eslint-disable-next-line react-hooks/globals -- the test plays the toolbar
  view = current;
  // eslint-disable-next-line react-hooks/globals -- the test plays the toolbar
  setView = setCurrent;
  return (
    <PreviewPages
      file={file}
      view={current}
      {...(describePage === undefined ? {} : { describePage })}
      onPage={(page) => {
        setCurrent((before) => ({ ...before, page }));
      }}
      onZoom={(zoom) => {
        setCurrent((before) => zoomTo(before, zoom));
      }}
      onProblem={onProblem}
      onDownload={onDownload}
    />
  );
}

/**
 * Shows a document and waits until its pages have a place.
 *
 * @param file the document
 * @param start the view at the start
 */
async function show(file: TestDocument, start = initialView('SCROLL')): Promise<void> {
  render(<Preview file={file} start={start} />);
  await screen.findAllByRole('group');
}

/**
 * The scrolled area.
 *
 * @returns the area
 */
function area(): HTMLElement {
  return screen.getByRole('region', { name: 'Seiten' });
}

/**
 * Scrolls like a person.
 *
 * @param top the new position
 */
function scrollTo(top: number): void {
  area().scrollTop = top;
  fireEvent.scroll(area());
}

/**
 * Names the pages that hold an image.
 *
 * @returns the names of the groups
 */
function drawnPages(): (string | null)[] {
  return screen
    .getAllByRole('group')
    .filter((group) => group.querySelector('canvas') !== null)
    .map((group) => group.getAttribute('aria-label'));
}

/**
 * Changes the view like the toolbar.
 *
 * @param change the changed values
 */
function change(change: Partial<ViewState>): void {
  act(() => {
    setView({ ...view, ...change });
  });
}

beforeEach(() => {
  onProblem.mockReset();
  onDownload.mockReset();
  layout = stubLayout({ width: WIDTH, wide: true });
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('auf breiten Bildschirmen', () => {
  it('zeigt alle Seiten untereinander, in voller Breite und mit ihrem Seitenverhältnis', async () => {
    await show(
      testDocument(2, {
        sizes: [
          [100, 140],
          [140, 100],
        ],
      }),
    );

    const places = screen.getAllByRole('group').map((group) => {
      const place = group.querySelector('svg');
      return [place?.getAttribute('width'), place?.getAttribute('height')];
    });
    expect(places).toEqual([
      ['500', '700'],
      ['500', '357'],
    ]);
  });

  it('zeichnet nur sichtbare Seiten und ihre Nachbarn (research R6)', async () => {
    const file = testDocument(10);
    await show(file);
    await waitFor(() => {
      expect(drawnPages()).toEqual(['Seite 1 von 10', 'Seite 2 von 10', 'Seite 3 von 10']);
    });

    scrollTo(3000);

    await waitFor(() => {
      expect(drawnPages()).toEqual([
        'Seite 6 von 10',
        'Seite 7 von 10',
        'Seite 8 von 10',
        'Seite 9 von 10',
      ]);
    });
  });

  it('zeichnet nach einem Sprung zuerst, was zu sehen ist, dann die Nachbarn (SC-002)', async () => {
    const file = testDocument(10);
    await show(file);
    await waitFor(() => {
      expect(drawnPages()).toHaveLength(3);
    });
    file.draw.mockClear();

    change({ page: 6 });
    // The browser reports the scrolling caused by the jump.
    fireEvent.scroll(area());

    await waitFor(() => {
      expect(file.draw.mock.calls.map(([page]) => page)).toEqual([6, 7, 5, 8]);
    });
  });

  it('gibt den Speicher der Bilder frei, die niemand mehr sieht', async () => {
    await show(testDocument(10));
    const canvas = await waitFor(() => {
      const found = screen.getAllByRole('group')[0]?.querySelector('canvas');
      expect(found).toBeInstanceOf(HTMLCanvasElement);
      return found;
    });

    scrollTo(3000);

    await waitFor(() => {
      expect(canvas?.width).toBe(0);
    });
  });

  it('meldet beim Scrollen die Seite mit dem größten Anteil (FR-006)', async () => {
    await show(testDocument(5));

    scrollTo(1000);
    expect(view.page).toBe(3);
    scrollTo(200);
    expect(view.page).toBe(1);
  });

  it('folgt einer Person auch an die Stelle zurück, an die die Vorschau selbst gescrollt hatte', async () => {
    await show(testDocument(5));
    scrollTo(2000);
    expect(view.page).toBe(5);

    scrollTo(0);

    expect(view.page).toBe(1);
  });

  it('springt zur Seite, die jemand wählt, und bleibt dort', async () => {
    await show(testDocument(5));

    change({ page: 4 });

    expect(area().scrollTop).toBe(1500);
    fireEvent.scroll(area());
    expect(view.page).toBe(4);
  });

  it('behält eine gewählte Seite, auch wenn sie nicht nach oben scrollen kann', async () => {
    await show(testDocument(3, { sizes: [100, 100, 100].map(() => [500, 100] as const) }));

    change({ page: 3 });
    // The browser reports the scrolling caused by the jump; all pages are visible.
    fireEvent.scroll(area());

    expect(view.page).toBe(3);
  });

  it('scrollt nicht selbst, wenn die Seite durch Scrollen wechselt', async () => {
    await show(testDocument(5));

    scrollTo(600);

    expect(view.page).toBe(2);
    expect(area().scrollTop).toBe(600);
  });
});

describe('auf schmalen Bildschirmen', () => {
  it('zeigt genau eine Seite und wechselt sie nicht durch Scrollen (FR-006)', async () => {
    await show(testDocument(5), { ...initialView('SINGLE'), page: 2 });
    expect(screen.getAllByRole('group')).toHaveLength(1);
    expect(screen.getByRole('group', { name: 'Seite 2 von 5' })).toBeInTheDocument();

    scrollTo(300);

    expect(view.page).toBe(2);
  });

  it('zeichnet beim Blättern die neue Seite und beginnt oben', async () => {
    const file = testDocument(5);
    await show(file, initialView('SINGLE'));
    scrollTo(300);

    change({ page: 2 });

    await waitFor(() => {
      expect(drawnPages()).toEqual(['Seite 2 von 5']);
    });
    expect(area().scrollTop).toBe(0);
    expect(file.draw.mock.calls.map(([page]) => page)).toEqual([1, 2]);
  });

  it('behält beim Wechsel der Breite die Seite (FR-009)', async () => {
    await show(testDocument(5), { ...initialView('SINGLE'), page: 3 });

    change({ layout: 'SCROLL' });

    expect(screen.getAllByRole('group')).toHaveLength(5);
    expect(area().scrollTop).toBe(1000);
    expect(view.page).toBe(3);
  });
});

describe('Zoom und Drehen', () => {
  it('vergrößert sofort und zeichnet danach scharf nach (FR-007)', async () => {
    vi.stubGlobal('devicePixelRatio', 2);
    const file = testDocument(1);
    await show(file);
    await waitFor(() => {
      expect(file.draw.mock.calls.map(([, width]) => width)).toEqual([1000]);
    });

    change({ zoom: 1.5 });
    change({ zoom: 2 });

    expect(screen.getByRole('group').querySelector('svg')).toHaveAttribute('width', '1000');
    await waitFor(() => {
      expect(file.draw.mock.calls.map(([, width]) => width)).toEqual([1000, 2000]);
    });
    expect(screen.getByRole('group').querySelectorAll('canvas')).toHaveLength(1);
  });

  it('behält beim Vergrößern die Mitte des Ausschnitts', async () => {
    await show(testDocument(5));
    scrollTo(1000);

    change({ zoom: 2 });

    // The middle was at 60 % of page 3, which now starts at 2000 and is 1000 high.
    expect(area().scrollTop).toBe(2000 + 0.6 * 1000 - AREA_HEIGHT / 2);
    expect(view.page).toBe(3);
  });

  it('vergrößert mit zwei Fingern', async () => {
    await show(testDocument(1));
    const start = [
      { clientX: 100, clientY: 100 },
      { clientX: 200, clientY: 100 },
    ];

    fireEvent.touchStart(area(), { touches: start });
    const moved = fireEvent.touchMove(area(), {
      touches: [
        { clientX: 50, clientY: 100 },
        { clientX: 250, clientY: 100 },
      ],
    });

    expect(moved).toBe(false);
    expect(view.zoom).toBe(2);
    fireEvent.touchEnd(area(), { touches: [] });
    fireEvent.touchMove(area(), { touches: start });
    expect(view.zoom).toBe(2);
  });

  it('überlässt einen einzelnen Finger dem Browser', async () => {
    await show(testDocument(1));

    fireEvent.touchStart(area(), { touches: [{ clientX: 1, clientY: 1 }] });

    expect(fireEvent.touchMove(area(), { touches: [{ clientX: 90, clientY: 1 }] })).toBe(true);
    expect(view.zoom).toBe(1);
  });

  it('dreht alle Seiten, behält die Seite und beginnt an ihrem Anfang (FR-014)', async () => {
    const file = testDocument(3, { sizes: [1, 2, 3].map(() => [100, 200] as const) });
    await show(file);
    scrollTo(1200);
    expect(view.page).toBe(2);

    change({ rotation: 90 });

    expect(
      screen
        .getAllByRole('group')
        .map((group) => group.querySelector('svg')?.getAttribute('height')),
    ).toEqual(['250', '250', '250']);
    expect(area().scrollTop).toBe(250);
    await waitFor(() => {
      expect(file.draw).toHaveBeenLastCalledWith(expect.any(Number), 500, 90, expect.anything());
    });
  });

  it('passt die Seiten einer neuen Breite an', async () => {
    await show(testDocument(2));

    layout.resize(300);

    expect(screen.getAllByRole('group')[0]?.querySelector('svg')).toHaveAttribute('width', '300');
  });
});

describe('Breite', () => {
  it('behält bei einer neuen Breite die Stelle am oberen Rand', async () => {
    await show(testDocument(5));
    scrollTo(1100);

    layout.resize(1000);

    // The upper edge was at 20 % of page 3, which now starts at 2000 and is 1000 high.
    expect(area().scrollTop).toBe(2200);
    expect(view.page).toBe(3);
  });

  it('bleibt am Anfang der Seite, wenn das Fenster breiter wird', async () => {
    await show(testDocument(2));

    layout.resize(1000);

    expect(area().scrollTop).toBe(0);
  });
});

describe('Störungen und Zugänglichkeit', () => {
  it('zeigt den Hinweis über der Seite, damit er beim Öffnen zu sehen ist (FR-030)', async () => {
    await show(testDocument(1, { incomplete: [1] }));

    const notice = await screen.findByRole('alert');
    const image = screen.getByRole('group').querySelector('canvas');

    expect(image).not.toBeNull();
    expect(
      notice.compareDocumentPosition(image ?? notice) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).not.toBe(0);
  });

  it('weist nur an der unvollständigen Seite darauf hin (FR-030)', async () => {
    await show(testDocument(3, { incomplete: [2] }));

    const notice = await screen.findByRole('alert');

    expect(notice).toHaveTextContent(
      'Diese Seite ist möglicherweise nicht vollständig dargestellt. Bitte die Datei herunterladen.',
    );
    expect(notice.closest('[role=group]')).toHaveAttribute('aria-label', 'Seite 2 von 3');
    await userEvent.click(within(notice).getByRole('button', { name: 'Herunterladen' }));
    expect(onDownload).toHaveBeenCalledTimes(1);
  });

  it('meldet, wenn sich die Datei nicht zeichnen lässt', async () => {
    const file = testDocument(1);
    file.draw.mockRejectedValue(new Error('nicht darstellbar'));

    await show(file);

    await waitFor(() => {
      expect(onProblem).toHaveBeenCalled();
    });
  });

  it('nennt den Text der Seite für Screenreader (FR-033)', async () => {
    await show(testDocument(1, { withText: true }));

    const group = screen.getByRole('group', { name: 'Seite 1 von 1' });
    expect(await within(group).findByText('Text der Seite 1')).toHaveClass('visually-hidden');
    expect(group.querySelector('canvas')).toHaveAttribute('aria-hidden', 'true');
  });

  it('nennt auch den Text von Seiten, die noch niemand gesehen hat (FR-033)', async () => {
    const file = testDocument(12, { withText: true });
    await show(file);

    expect(await screen.findByText('Text der Seite 12')).toHaveClass('visually-hidden');
    expect(file.draw.mock.calls.map(([page]) => page)).not.toContain(12);
  });

  it('meldet, wenn sich der Text nicht lesen lässt', async () => {
    const file = testDocument(2, { withText: true });
    file.readText.mockRejectedValue(new Error('Zeit überschritten'));

    await show(file);

    await waitFor(() => {
      expect(onProblem).toHaveBeenCalled();
    });
  });

  it('meldet einen Abbruch auch dann, wenn die Seite schon neu gezeichnet werden soll', async () => {
    const file = testDocument(1);
    let fail: ((reason: Error) => void) | undefined;
    file.draw.mockReturnValueOnce(
      new Promise((_, reject) => {
        fail = reject;
      }),
    );
    await show(file);

    change({ rotation: 90 });
    fail?.(new Error('Zeit überschritten'));

    await waitFor(() => {
      expect(onProblem).toHaveBeenCalled();
    });
  });

  it('beschreibt Seiten ohne lesbaren Text (FR-033)', async () => {
    render(
      <Preview
        file={testDocument(1)}
        start={initialView('SCROLL')}
        describePage={(page) => `Kündigungsschreiben, Seite ${String(page)} von 1.`}
      />,
    );

    const group = await screen.findByRole('group', { name: 'Seite 1 von 1' });
    expect(within(group).getByText('Kündigungsschreiben, Seite 1 von 1.')).toHaveClass(
      'visually-hidden',
    );
  });

  it('lässt sich mit der Tastatur erreichen und scrollen (FR-008)', async () => {
    await show(testDocument(3));

    await userEvent.tab();

    expect(area()).toHaveFocus();
  });

  it('bricht beim Verschwinden wartende Seiten ab', async () => {
    const file = testDocument(1);
    const { unmount } = render(<Preview file={file} start={initialView('SCROLL')} />);
    await waitFor(() => {
      expect(file.draw).toHaveBeenCalled();
    });

    unmount();

    expect(file.draw.mock.calls[0]?.[3].aborted).toBe(true);
  });
});
