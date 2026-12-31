import { describe, expect, it, vi } from "vitest";
import { armDoubleClick } from "./doubleClick";

const first = { button: 0, detail: 1 };

function press(target: EventTarget, type: string, detail: number, button = 0) {
  const e = Object.assign(new Event(type, { cancelable: true }), { detail, button });
  target.dispatchEvent(e);
  return e;
}

describe("armDoubleClick", () => {
  it("runs the first host's action once and swallows the rest of the double-click", () => {
    const target = new EventTarget();
    const connect = vi.fn();
    armDoubleClick(first, connect, target);

    expect(press(target, "mousedown", 2).defaultPrevented).toBe(true);
    expect(press(target, "click", 2).defaultPrevented).toBe(true);
    expect(press(target, "dblclick", 2).defaultPrevented).toBe(true);
    expect(connect).toHaveBeenCalledTimes(1);
  });

  it("lets everything through again after the double-click", () => {
    const target = new EventTarget();
    const connect = vi.fn();
    armDoubleClick(first, connect, target);
    press(target, "mousedown", 2);

    expect(press(target, "mousedown", 3).defaultPrevented).toBe(false);
    expect(press(target, "click", 3).defaultPrevented).toBe(false);
    expect(connect).toHaveBeenCalledTimes(1);
  });

  it("lets keyboard clicks through right after the double-click", () => {
    const target = new EventTarget();
    armDoubleClick(first, vi.fn(), target);
    press(target, "mousedown", 2);

    // Enter on the focused button of the host key prompt, before the mouse button is up.
    expect(press(target, "click", 0).defaultPrevented).toBe(false);
    expect(press(target, "click", 2).defaultPrevented).toBe(true);
    expect(press(target, "dblclick", 2).defaultPrevented).toBe(true);
    expect(press(target, "click", 0).defaultPrevented).toBe(false);
  });

  it("stops listening once the double-click is over", () => {
    const target = new EventTarget();
    armDoubleClick(first, vi.fn(), target);
    press(target, "mousedown", 2);
    press(target, "click", 2);
    press(target, "dblclick", 2);

    expect(press(target, "click", 2).defaultPrevented).toBe(false);
    expect(press(target, "dblclick", 2).defaultPrevented).toBe(false);
  });

  it("ignores a later, separate click", () => {
    const target = new EventTarget();
    const connect = vi.fn();
    armDoubleClick(first, connect, target);

    expect(press(target, "mousedown", 1).defaultPrevented).toBe(false);
    press(target, "mousedown", 2);
    expect(connect).not.toHaveBeenCalled();
  });

  it("does not arm for keyboard clicks", () => {
    const target = new EventTarget();
    const connect = vi.fn();
    armDoubleClick({ button: 0, detail: 0 }, connect, target);
    press(target, "mousedown", 2);
    expect(connect).not.toHaveBeenCalled();
  });
});
