import { createContext, useEffect, useState } from "react";
import { handleRemote, remoteKey } from "./remote";

export const TvLayout = createContext(false);
const preference = "ui/tvMode";

function isTelevision() {
  return (
    /Android[ -]?TV|GoogleTV|Google TV|SmartTV|BRAVIA|SHIELD Android|\bAFT[A-Z0-9]+\b/i.test(navigator.userAgent) ||
    window.matchMedia("tv").matches
  );
}

export function useTvMode(open: boolean, setOpen: (value: boolean) => void) {
  const [tv, setTv] = useState(isTelevision);
  useEffect(() => {
    let live = true;
    let changed = false;
    const bridge = window.yandexMusicMod;
    const stop: unknown = bridge.onStorageChanged((key: string, value: unknown) => {
      if (key === preference && live) {
        changed = true;
        setTv(typeof value === "boolean" ? value : isTelevision());
      }
    });
    void Promise.resolve(bridge.getStorageValue(preference)).then((value) => {
      if (live && !changed && typeof value === "boolean") setTv(value);
    });
    return () => {
      live = false;
      if (typeof stop === "function") stop();
    };
  }, []);

  function changeMode(enabled: boolean) {
    setTv(enabled);
    window.yandexMusicMod.setStorageValue(preference, enabled);
  }

  useEffect(() => {
    const root = document.documentElement;
    root.toggleAttribute("data-ymtv", tv);
    function onKey(event: KeyboardEvent) {
      if (event.isComposing || event.defaultPrevented || event.ctrlKey || event.metaKey || event.shiftKey) return;
      // A TV without a desktop navbar must be able to leave PC mode using only a remote.
      const restoreTV = !tv && ["Menu", "ContextMenu"].includes(remoteKey(event)) && isTelevision();
      if ((event.altKey && event.code === "KeyT") || restoreTV) {
        event.preventDefault();
        event.stopPropagation();
        if (!event.repeat) {
          if (!tv) changeMode(true);
          setOpen(true);
        }
        return;
      }
      if (tv && !event.altKey) handleRemote(event, open, setOpen);
    }
    window.addEventListener("keydown", onKey, true);
    return () => {
      window.removeEventListener("keydown", onKey, true);
      root.removeAttribute("data-ymtv");
    };
  }, [tv, open, setOpen]);

  return { tv, changeMode };
}
