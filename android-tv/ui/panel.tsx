import { useEffect } from "react";
import { createRoot } from "react-dom/client";
import { Heart, ListMusic, Palette, Settings2, Type, Volume2 } from "lucide-react";
import { TvMenuLayout, TvTransport } from "../../src/mod/features/ui/tv/menu";
import { handleRemote } from "../../src/mod/features/ui/tv/remote";
// @ts-expect-error Vite inlines the project logo in the offline document.
import logo from "../../src/mod/features/ui/assets/logo.webp?inline";
import "./panel.css";

interface State {
  version: string;
  accent: number;
  font: number;
  scale: number;
  paint: boolean;
  motion: boolean;
  kids: boolean;
  concerts: boolean;
  "non-music": boolean;
  player: { title: string; artist: string; playing: boolean; previous: boolean; toggle: boolean; next: boolean };
}

const palette = ["#fed42b", "#4a9eff", "#34c72c", "#e74343", "#b74bd9", "#f161c4"];
const colors = ["Жёлтый", "Синий", "Зелёный", "Красный", "Фиолетовый", "Розовый"];
const fonts = ["Manrope", "Системный", "С засечками"];
const root = createRoot(document.getElementById("panel")!);
let channel: MessagePort | undefined;
const send = (action: string) => channel?.postMessage(action);
const close = () => send("close");

function Row({ label, action, value }: { label: string; action: string; value?: string | boolean }) {
  const toggle = typeof value === "boolean";
  return (
    <button
      className="option"
      onClick={() => send(action)}
      role={toggle ? "switch" : undefined}
      aria-checked={toggle ? value : undefined}
    >
      {label}
      {toggle ? <i aria-hidden="true" /> : <b>{value ?? "›"}</b>}
    </button>
  );
}

function Panel({ state: s }: { state: State }) {
  useEffect(() => {
    const frame = requestAnimationFrame(() => send("painted"));
    return () => cancelAnimationFrame(frame);
  }, []);
  const player = s.player;
  const available = player.previous || player.toggle || player.next;
  const pages = [
    {
      id: "theme",
      title: "Оформление",
      icon: Palette,
      content: (
        <section className="ymtv-card">
          <h2>
            <Palette />
            Интерфейс и тема
          </h2>
          <div className="swatches" role="group" aria-label="Цвет темы">
            {palette.map((color, index) => (
              <button
                key={color}
                aria-pressed={s.accent === index}
                aria-label={colors[index]}
                style={{ backgroundColor: color }}
                onClick={() => send("color" + index)}
              />
            ))}
          </div>
          <Row label="Цвет темы в плеере" action="paint" value={s.paint} />
          <Row label="Анимация «Моей волны»" action="motion" value={s.motion} />
        </section>
      ),
    },
    {
      id: "type",
      title: "Шрифт и масштаб",
      icon: Type,
      content: (
        <section className="ymtv-card">
          <h2>
            <Type />
            Текст и размер
          </h2>
          <Row label="Шрифт меню" action="font" value={fonts[s.font]} />
          <div className="scale">
            <button aria-label="Уменьшить масштаб" onClick={() => send("smaller")} disabled={s.scale <= 80}>
              −
            </button>
            <strong>Масштаб музыки · {s.scale}%</strong>
            <button aria-label="Увеличить масштаб" onClick={() => send("larger")} disabled={s.scale >= 135}>
              +
            </button>
          </div>
          <Row label="Вернуть масштаб 100%" action="normal" />
        </section>
      ),
    },
    {
      id: "audio",
      title: "Воспроизведение",
      icon: Volume2,
      content: (
        <section className="ymtv-card">
          <h2>
            <Volume2 />
            Воспроизведение
          </h2>
          <p>{player.title || (available ? "Яндекс Музыка" : "Выберите музыку для воспроизведения")}</p>
          {player.artist && <p>{player.artist}</p>}
          <Row label="Открыть плеер" action="player" />
          <Row label="Моя волна" action="vibe" />
          <Row label="Поиск" action="search" />
        </section>
      ),
    },
    {
      id: "collection",
      title: "Коллекция",
      icon: Heart,
      content: (
        <section className="ymtv-card">
          <h2>
            <Heart />
            Моя музыка
          </h2>
          <Row label="Открыть коллекцию" action="collection" />
          <Row label="Мне нравится" action="likes" />
          <Row label="Чарт" action="chart" />
        </section>
      ),
    },
    {
      id: "sections",
      title: "Разделы",
      icon: ListMusic,
      content: (
        <section className="ymtv-card">
          <h2>
            <ListMusic />
            Показывать на главной
          </h2>
          <Row label="Подкасты" action="show2" value={s["non-music"]} />
          <Row label="Детям" action="show3" value={s.kids} />
          <Row label="Концерты" action="show4" value={s.concerts} />
        </section>
      ),
    },
    {
      id: "system",
      title: "Система",
      icon: Settings2,
      content: (
        <section className="ymtv-card">
          <h2>
            <Settings2 />
            Настройки приложения
          </h2>
          <Row label="Яндекс ID" action="account" />
          <Row label="Сбросить оформление" action="reset" />
          <Row label="Классические настройки" action="classic" />
          <Row label="Очистить данные сайта…" action="logout" />
        </section>
      ),
    },
  ];
  return (
    <TvMenuLayout
      pages={pages}
      logo={logo}
      version={s.version}
      onClose={close}
      transport={available && <TvTransport {...player} onCommand={send} />}
    />
  );
}

// A single private port from the activity. This entry is never loaded on Music or Passport.
window.addEventListener("message", (event) => {
  if (channel || event.data !== "tv-panel" || !event.ports[0]) return;
  channel = event.ports[0];
  channel.onmessage = ({ data }) => {
    if (data.startsWith("{")) {
      const state: State = JSON.parse(data);
      const style = document.documentElement.style;
      style.setProperty("--yandexMusicModAccent", palette[state.accent]!);
      style.fontFamily = state.font === 2 ? "serif" : "sans-serif";
      root.render(<Panel state={state} />);
    } else {
      handleRemote(new KeyboardEvent("keydown", { key: data, cancelable: true }), true, close);
    }
  };
  send("ready");
});
window.addEventListener("keydown", (event) => handleRemote(event, true, close), true);
