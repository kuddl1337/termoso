/**
 * A single click on a host opens the side panel, which can reflow the list
 * before the second click of a double-click arrives. That click would then hit
 * (or drag) whatever moved under the pointer. Claim it before anything else
 * sees it and run the action of the host that was clicked first.
 */
const capture = { capture: true };
let disarm: () => void = () => undefined;

export function armDoubleClick(
  click: { button: number; detail: number },
  onDouble: () => void,
  target: EventTarget = window,
): void {
  disarm();
  // Keyboard clicks report 0; only the first click of a mouse sequence counts.
  if (click.button !== 0 || click.detail !== 1) return;

  let claimed = false;
  // Only the rest of this double-click: a click from the keyboard (Enter or Space
  // on a button) reports 0 and must reach the dialog that connecting opens.
  const swallow = (e: Event) => {
    if ((e as MouseEvent).detail !== 2) return;
    e.preventDefault();
    e.stopPropagation();
    if (e.type === "dblclick") disarm();
  };
  const onMouseDown = (e: Event) => {
    const { button, detail } = e as MouseEvent;
    // The click count only goes up within the system's double-click time and distance.
    if (claimed || button !== 0 || detail !== 2) return disarm();
    claimed = true;
    // preventDefault also keeps the browser from starting a drag.
    swallow(e);
    target.addEventListener("click", swallow, capture);
    target.addEventListener("dblclick", swallow, capture);
    onDouble();
  };

  target.addEventListener("mousedown", onMouseDown, capture);
  disarm = () => {
    target.removeEventListener("mousedown", onMouseDown, capture);
    target.removeEventListener("click", swallow, capture);
    target.removeEventListener("dblclick", swallow, capture);
  };
}
