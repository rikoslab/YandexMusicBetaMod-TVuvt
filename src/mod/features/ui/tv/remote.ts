import { forwardMediaKey } from "./transport";

const controls = [
  "button",
  "a[href]",
  'input:not([type="hidden"]):not([readonly])',
  "textarea",
  "select",
  '[role="button"]',
  '[role="switch"]',
  '[role="slider"]',
  '[role="tab"]',
  '[role="menuitem"]',
  '[contenteditable="true"]',
  '[tabindex]:not([tabindex="-1"])',
].join(",");

function items(root: ParentNode | null) {
  if (!root) return [];
  return Array.from(root.querySelectorAll<HTMLElement>(controls)).filter((el) => {
    if (
      el.matches(':disabled,[aria-disabled="true"],[data-slot="scroll-area-viewport"],input[readonly]') ||
      el.closest('[hidden],[inert],[aria-hidden="true"]')
    )
      return false;
    const box = el.getBoundingClientRect();
    if (box.height < 3 || box.width < 3) return false;
    const style = getComputedStyle(el);
    return style.visibility === "visible" && style.opacity !== "0";
  });
}

export function focusControl(el?: HTMLElement | null, scroll = true) {
  if (!el) return;
  // The desktop client also uses non-native buttons on cards.
  if (!el.hasAttribute("tabindex") && el.tabIndex < 0 && !el.isContentEditable) {
    el.tabIndex = -1;
    el.addEventListener(
      "blur",
      () => {
        if (el.getAttribute("tabindex") === "-1") el.removeAttribute("tabindex");
      },
      { once: true },
    );
  }
  el.focus({ preventScroll: true });
  if (scroll) el.scrollIntoView({ block: "nearest", inline: "nearest" });
}

// Prefer nearby controls in the same row/column. Include off-screen controls
// in scroll containers so a remote can reach the last setting in a long list.
function neighbor(nodes: HTMLElement[], current: HTMLElement, dx: number, dy: number, rowOnly = false) {
  const a = current.getBoundingClientRect();
  let best: HTMLElement | undefined;
  let cost = Infinity;
  for (const el of nodes) {
    if (el === current || el.contains(current) || current.contains(el)) continue;
    const b = el.getBoundingClientRect();
    const x = (b.left + b.right - a.left - a.right) / 2;
    const y = (b.top + b.bottom - a.top - a.bottom) / 2;
    const distance = dx * x + dy * y;
    if (distance < 3) continue;
    const gap = dx ? Math.max(0, a.top - b.bottom, b.top - a.bottom) : Math.max(0, a.left - b.right, b.left - a.right);
    if (rowOnly && dx && gap > 0) continue;
    const lateral = Math.abs(dy * x + dx * y);
    const score = rowOnly ? distance + lateral * 0.04 : distance + lateral * 0.65 + gap * 3;
    if (score < cost) {
      cost = score;
      best = el;
    }
  }
  return best;
}

function moveInMenu(sheet: HTMLElement, current: HTMLElement, dx: number, dy: number) {
  const selected = sheet.querySelector<HTMLElement>('[role="tab"][aria-selected="true"]');
  const tabs = items(sheet.querySelector(".ymtv-body nav"));
  const panel = items(sheet.querySelector(".ymtv-page:not([hidden])"));
  const header = items(sheet.querySelector(".ymtv-header"));
  const footer = items(sheet.querySelector(".ymtv-footer"));
  if (tabs.includes(current)) {
    if (dx > 0) return panel[0];
    const index = tabs.indexOf(current) + dy;
    if (index < 0) return header[0];
    if (index === tabs.length) return footer[0] ?? current;
    return tabs[index];
  }
  if (header.includes(current)) return dy > 0 ? selected : neighbor(header, current, dx, dy);
  if (footer.includes(current)) return dy < 0 ? selected : neighbor(footer, current, dx, dy);
  if (!panel.includes(current)) return selected;
  // Skip a potentially long experiment list when moving to its editor.
  if (dx > 0 && current.closest('#ymtv-panel-experiments [data-slot="scroll-area"]')) {
    return sheet.querySelector<HTMLElement>("#experiment-editor");
  }
  return neighbor(panel, current, dx, dy, true) ?? (dx < 0 ? selected : dy < 0 ? header[0] : dy > 0 ? footer[0] : null);
}

// Only use Android key codes for clients that expose no DOM key name.
// A named browser key (e.g. Home, keyCode 36) must keep its native meaning.
const androidKeys: Record<number, string> = {
  4: "BrowserBack",
  19: "ArrowUp",
  20: "ArrowDown",
  21: "ArrowLeft",
  22: "ArrowRight",
  23: "Select",
  66: "Select",
  82: "Menu",
  85: "MediaPlayPause",
  87: "MediaTrackNext",
  88: "MediaTrackPrevious",
  126: "MediaPlay",
  127: "MediaPause",
};

export function remoteKey(event: Pick<KeyboardEvent, "key" | "keyCode">) {
  if (event.key && event.key !== "Unidentified") return event.key;
  return androidKeys[event.keyCode] ?? "";
}

export function handleRemote(event: KeyboardEvent, open: boolean, setOpen: (next: boolean) => void) {
  const current = document.activeElement instanceof HTMLElement ? document.activeElement : document.body;
  const key = remoteKey(event);
  const back = ["Escape", "BrowserBack", "GoBack", "Back"].includes(key) || event.keyCode === 461;
  const enter = ["Enter", "Select", "Accept"].includes(key);
  const dx = key === "ArrowRight" ? 1 : key === "ArrowLeft" ? -1 : 0;
  const dy = key === "ArrowDown" ? 1 : key === "ArrowUp" ? -1 : 0;
  const consume = () => {
    event.preventDefault();
    event.stopPropagation();
  };
  const sheet = document.querySelector<HTMLElement>("[data-ymtv-sheet]");
  const editable = current.matches('input,textarea,[contenteditable="true"]') || current.isContentEditable;
  const popup = document.querySelector<HTMLElement>(
    '[data-slot="select-content"][data-state=open],[data-slot="alert-dialog-content"][data-state=open]',
  );

  // Let Radix process its own Escape, list navigation and selection. Translate
  // TV-specific key names once for controls that expect regular keyboard events.
  if (open && popup) {
    const alert = popup.getAttribute("role") === "alertdialog";
    if (enter && key !== "Enter" && alert) {
      consume();
      if (!event.repeat && popup.contains(current)) current.click();
    } else if ((back && key !== "Escape") || (enter && key !== "Enter") || (dy && !alert && key !== event.key)) {
      consume();
      if (!event.repeat || dy)
        current.dispatchEvent(
          new KeyboardEvent("keydown", {
            key: back ? "Escape" : enter ? "Enter" : key,
            bubbles: true,
            cancelable: true,
          }),
        );
    } else if ((dx || dy) && alert) {
      consume();
      const actions = items(popup);
      focusControl(actions[Math.max(0, Math.min(actions.length - 1, actions.indexOf(current) + (dx || dy)))]);
    }
    return;
  }
  if (key === "ContextMenu" || key === "Menu") {
    consume();
    if (!event.repeat) setOpen(!open);
    return;
  }
  if (open && !sheet) return;
  if (back) {
    if (!open || !sheet) return;
    consume();
    if (event.repeat) return;
    if (current.closest(".ymtv-body nav")) setOpen(false);
    else focusControl(sheet.querySelector<HTMLElement>('[role="tab"][aria-selected="true"]'));
    return;
  }
  // Preserve caret movement. Let Up/Down leave the TV editor at its ends.
  if (editable) {
    const exitSearch =
      dx > 0 &&
      current instanceof HTMLInputElement &&
      current.closest("#ymtv-panel-experiments") &&
      current.selectionStart === current.value.length;
    if ((!dy && !exitSearch) || current.isContentEditable || current.getAttribute("aria-expanded") === "true") return;
    if (current instanceof HTMLTextAreaElement) {
      if (!sheet?.contains(current)) return;
      const before = current.value.slice(0, current.selectionStart);
      const after = current.value.slice(current.selectionEnd);
      if ((dy < 0 ? before : after).includes("\n")) return;
    }
  }
  if (key.startsWith("Media") && forwardMediaKey(key)) {
    consume();
    return;
  }
  if (enter) {
    if (event.repeat) return consume();
    // Preserve native Enter (including Radix keyboard handlers) and the host's
    // own shortcuts. Only emulate activation for non-standard OK key names.
    if (key === "Enter" && !current.matches('[role="button"]:not(button,a,input)')) return;
    if (!current.matches(controls)) return;
    consume();
    if (current.matches("[data-slot=select-trigger]")) {
      current.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter", bubbles: true, cancelable: true }));
    } else current.click();
    return;
  }
  if (!dx && !dy) return;
  if (dx && current.matches('[role="slider"],input[type="range"]')) {
    if (key !== event.key && current.matches('[role="slider"]')) {
      consume();
      current.dispatchEvent(new KeyboardEvent("keydown", { key, bubbles: true, cancelable: true }));
    }
    return;
  }

  if (sheet && open) {
    consume();
    focusControl(moveInMenu(sheet, current, dx, dy));
    return;
  }

  // The music client owns the catalog and the real player. Move focus on
  // its existing DOM without replacing elements or modifying its routes.
  if (current.closest('select,[role="listbox"],[role="menu"],[role="combobox"]')) return;
  const host = current.closest<HTMLElement>('dialog[open],[aria-modal="true"]') ?? document.body;
  const candidates = items(host);
  const next = candidates.includes(current)
    ? neighbor(candidates, current, dx, dy)
    : (candidates.find((el) => el.matches("[data-ymtv-trigger]")) ?? candidates[0]);
  if (next) {
    consume();
    focusControl(next);
  }
}
