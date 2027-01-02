import { useLayoutEffect, useRef, useState, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import {
  ArrowLeft,
  ArrowUpRight,
  ChevronRight,
  CornerDownLeft,
  Download,
  FlaskConical,
  Heart,
  Monitor,
  Palette,
  Pause,
  Play,
  Settings2,
  SkipBack,
  SkipForward,
  Type,
  Volume2,
} from "lucide-react";
import { FaGithub, FaDiscord } from "react-icons/fa";
import { TvLayout } from "./mode";
import { playerButton } from "./transport";
import "./tv.css";

type Cards = Record<
  | "theme"
  | "snow"
  | "font"
  | "scale"
  | "quality"
  | "discord"
  | "downloads"
  | "collection"
  | "settings"
  | "devtools"
  | "experiments",
  ReactNode
>;

interface TvMenuProps {
  cards: Cards;
  logo: string;
  version: string;
  discord: string;
  github: string;
  update?: { version: string; url: string };
  onDesktop: () => void;
  onClose: () => void;
}

function Transport() {
  const { data } = useQuery({
    queryKey: ["tv", "player-controls"],
    queryFn: () => ({
      toggle: playerButton("toggle")?.dataset.testId,
      previous: Boolean(playerButton("previous")),
      next: Boolean(playerButton("next")),
    }),
    refetchInterval: 1000,
  });
  if (!data?.toggle && !data?.previous && !data?.next) return null;
  const playing = data.toggle === "PAUSE_BUTTON";
  return (
    <TvTransport
      previous={data.previous}
      next={data.next}
      toggle={Boolean(data.toggle)}
      playing={playing}
      onCommand={(action) => playerButton(action)?.click()}
    />
  );
}

interface TransportProps {
  previous: boolean;
  next: boolean;
  toggle: boolean;
  playing: boolean;
  onCommand: (action: "previous" | "toggle" | "next") => void;
}

export function TvTransport({ previous, next, toggle, playing, onCommand }: TransportProps) {
  return (
    <div className="ymtv-transport" role="group" aria-label="Плеер">
      <button type="button" disabled={!previous} onClick={() => onCommand("previous")} aria-label="Предыдущий трек">
        <SkipBack />
      </button>
      <button
        type="button"
        disabled={!toggle}
        onClick={() => onCommand("toggle")}
        aria-label={playing ? "Пауза" : "Воспроизвести"}
      >
        {playing ? <Pause fill="currentColor" /> : <Play fill="currentColor" />}
      </button>
      <button type="button" disabled={!next} onClick={() => onCommand("next")} aria-label="Следующий трек">
        <SkipForward />
      </button>
    </div>
  );
}

export function TvMenu({ cards, logo, version, discord, github, update, onClose, onDesktop }: TvMenuProps) {
  const pages = [
    {
      id: "theme",
      title: "Оформление",
      icon: Palette,
      content: (
        <>
          {cards.theme}
          {cards.snow}
        </>
      ),
    },
    {
      id: "type",
      title: "Шрифт и масштаб",
      icon: Type,
      content: (
        <>
          {cards.font}
          {cards.scale}
        </>
      ),
    },
    {
      id: "audio",
      title: "Воспроизведение",
      icon: Volume2,
      content: (
        <>
          {cards.quality}
          {cards.discord}
        </>
      ),
    },
    { id: "downloads", title: "Загрузки", icon: Download, content: cards.downloads },
    { id: "collection", title: "Коллекция", icon: Heart, content: cards.collection },
    {
      id: "system",
      title: "Система",
      icon: Settings2,
      content: (
        <>
          {cards.settings}
          {cards.devtools}
        </>
      ),
    },
  ];
  if (cards.experiments)
    pages.push({ id: "experiments", title: "Эксперименты", icon: FlaskConical, content: cards.experiments });
  return (
    <TvMenuLayout
      pages={pages}
      logo={logo}
      version={version}
      onClose={onClose}
      transport={<Transport />}
      actions={
        <>
          {update && (
            <button onClick={() => window.open(update.url, "_blank", "noreferrer")}>
              Обновление {update.version} <ArrowUpRight />
            </button>
          )}
          <button aria-label="Сервер Discord" onClick={() => window.open(discord, "_blank", "noreferrer")}>
            <FaDiscord />
          </button>
          <button aria-label="Исходный код на GitHub" onClick={() => window.open(github, "_blank", "noreferrer")}>
            <FaGithub />
          </button>
          <button onClick={onDesktop}>
            <Monitor />
            Режим ПК
          </button>
        </>
      }
    />
  );
}

interface LayoutProps {
  pages: { id: string; title: string; icon: typeof Palette; content: ReactNode }[];
  logo: string;
  version: string;
  actions?: ReactNode;
  transport?: ReactNode;
  onClose: () => void;
}

// Both the Electron sheet and Android's offline settings panel use the same
// navigation, persistent tabs and player controls. Each host supplies its actions.
export function TvMenuLayout({ pages, logo, version, actions, transport, onClose }: LayoutProps) {
  const [selected, setSelected] = useState("theme");
  const tabs = useRef<HTMLElement>(null);
  const active = pages.some((page) => page.id === selected) ? selected : "system";

  useLayoutEffect(() => {
    const frame = requestAnimationFrame(() =>
      tabs.current?.querySelector<HTMLElement>("[aria-selected=true]")?.focus(),
    );
    return () => cancelAnimationFrame(frame);
  }, []);

  useLayoutEffect(() => {
    if (active !== selected) {
      setSelected(active);
      tabs.current?.querySelector<HTMLElement>("[aria-selected=true]")?.focus();
    }
  }, [active, selected]);

  return (
    <TvLayout.Provider value={true}>
      <header className="ymtv-header">
        <img src={logo} alt="" />
        <strong>Yandex Music Mod</strong>
        <span className="ymtv-tv">TV</span>
        {version && <small>v{version}</small>}
        <div className="ymtv-actions">
          {actions}
          <button onClick={onClose}>
            <ArrowLeft />К музыке
          </button>
        </div>
      </header>
      <div className="ymtv-body">
        <nav ref={tabs} role="tablist" aria-label="Настройки мода" aria-orientation="vertical">
          {pages.map(({ id, icon: Icon, title }) => (
            <button
              key={id}
              id={`ymtv-tab-${id}`}
              type="button"
              role="tab"
              aria-selected={active === id}
              aria-controls={`ymtv-panel-${id}`}
              tabIndex={active === id ? 0 : -1}
              onFocus={() => setSelected(id)}
              onClick={() => {
                setSelected(id);
                requestAnimationFrame(() =>
                  document
                    .getElementById(`ymtv-panel-${id}`)
                    ?.querySelector<HTMLElement>(
                      'button:not(:disabled), input:not(:disabled):not([readonly]), [role="slider"]',
                    )
                    ?.focus(),
                );
              }}
            >
              <Icon />
              <span>{title}</span>
              <ChevronRight />
            </button>
          ))}
        </nav>
        {/* Keep each feature mounted while moving between tabs. A running task, its
            progress, text input and unsaved editor values belong to the original card. */}
        {pages.map(({ id, content }) => (
          <div
            key={id}
            className="ymtv-page"
            id={`ymtv-panel-${id}`}
            role="tabpanel"
            aria-labelledby={`ymtv-tab-${id}`}
            hidden={active !== id}
          >
            {content}
          </div>
        ))}
      </div>
      <footer className="ymtv-footer">
        <span>
          <kbd>↑ ↓</kbd> Выбрать
        </span>
        <span>
          <kbd>OK</kbd> Открыть
        </span>
        <span>
          <kbd>
            <CornerDownLeft />
          </kbd>{" "}
          Назад
        </span>
        {transport}
      </footer>
    </TvLayout.Provider>
  );
}
