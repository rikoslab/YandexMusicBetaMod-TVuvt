// Use the host's controls, preserving its active player, queue and disabled actions.
const selectors = {
  previous:
    '[data-test-id="PREVIOUS_BUTTON"],[data-test-id="PREV_BUTTON"],[data-test-id="PREVIOUS_TRACK_BUTTON"],button[aria-label="Предыдущий трек"]',
  next: '[data-test-id="NEXT_BUTTON"],[data-test-id="NEXT_TRACK_BUTTON"],button[aria-label="Следующий трек"]',
  toggle: '[data-test-id="PLAY_BUTTON"],[data-test-id="PAUSE_BUTTON"]',
};

export type TransportKey = keyof typeof selectors;

export function playerButton(action: TransportKey) {
  for (const root of ['[data-test-id="FULLSCREEN_PLAYER_MODAL"]', 'section[data-test-id="PLAYERBAR_DESKTOP"]']) {
    const player = document.querySelector(root);
    if (!player) continue;
    for (const button of Array.from(player.querySelectorAll<HTMLButtonElement>(selectors[action]))) {
      if (
        !button.matches("button,[role=button]") ||
        button.closest("[hidden],[inert]") ||
        !button.getClientRects().length
      )
        continue;
      const style = getComputedStyle(button);
      if (style.visibility !== "visible" || style.opacity === "0") continue;
      return button.disabled || button.getAttribute("aria-disabled") === "true" ? null : button;
    }
  }
  return null;
}

export function forwardMediaKey(key: string) {
  const action =
    key === "MediaTrackNext"
      ? "next"
      : key === "MediaTrackPrevious"
        ? "previous"
        : ["MediaPlayPause", "MediaPlay", "MediaPause"].includes(key)
          ? "toggle"
          : null;
  if (!action) return false;
  const button = playerButton(action);
  if (!button) return false;
  const paused = button.dataset.testId === "PLAY_BUTTON";
  if ((key === "MediaPlay" && !paused) || (key === "MediaPause" && paused)) return true;
  button.click();
  return true;
}
