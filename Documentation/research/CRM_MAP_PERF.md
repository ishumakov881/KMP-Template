# maps.crm.lds.online/map — почему тормозит и как чинить

Дата замера: **2026-12-02**, Chrome desktop, CPU без троттлинга (на Android всё ×3–5 медленнее).
Сервис: Vite SPA, Leaflet (`preferCanvas: true`) + свой canvas-слой маркеров (rbush) + `markerClusterGroup` (опционально), Handlebars-шаблоны, REST `/api/...` (JSON, сессия).

---

## Факт: объёмы слоёв

| Слой (UI) | Endpoint | Объектов | Body | Время ответа |
|-----------|----------|---------:|-----:|-------------:|
| PON (Связи) | `GET api/pon_links` | **44 136** | **~4.5 MB** | **~5.5 s** |
| PON (ONU) | `POST api/devices/onu/points` | **25 065** | **~2.4 MB** | ~3.8 s |
| Муфты | `GET api/devices/rack` | **14 285** | **~2.0 MB** | ~3.4 s |
| Карта отсутствия 220V | `api/heat_map/electricity` | 9 полигонов | ~420 KB | ~1.5 s |
| Коммутаторы (Связи) | `api/switches_links` | 3 202 | ~400 KB | ~1.9 s |
| Коммутаторы (Клиентские) | `api/devices/access_switches/points` | 3 254 | ~250 KB | ~0.9 s |
| Заявки | `api/applications` | 209 | ~280 KB | ~0.7 s |
| Free WiFi | `api/devices/free_wifi` | 797 | ~170 KB | ~0.7 s |
| остальные (OLT, узловые, ТП, генераторы, GPS, тарифы, города) | — | ≤ 1k | ≤ 90 KB | 0.6–1.5 s |

Хорошее, что уже есть: точки lean (`coordinates` + `icon` + id), детали коммутаторов/OLT грузятся по `popupopen`; `heat_map/homes` уже ходит с `bbox` и только при zoom ≥ 15.

---

## Главная причина фриза (замер trace)

Включение ONU + PON-связи + Муфты → **long task 3.6 s** на main thread (UI мёртв), heap ~150 MB.

Из 3.6 s **~3.25 s** — функция построения DOM попапа (`q()` → `u()` в `main-*.js`): для **каждой** точки заранее создаётся `L.popup`, DOM-дерево шапки/кнопок, тело из Handlebars и `outerHTML`. Сам Leaflet (создание слоёв, проекция, отрисовка canvas) — **десятки–сотни мс**.

Худший случай — `updRack` (Муфты): 14 285 × (Handlebars render + `q()` + `L.circle(...).bindPopup(html)`) **до** показа слоя. Та же схема «попап заранее» есть в OLT/ONU/коммутаторах/заявках/GPS/улицах (часть из них потом ещё догружает детали на `popupopen`).

Вторая по весу: `updPonLink` — 44k `L.polyline` с **двумя** обработчиками (`mouseover`/`mouseout`) на каждую.

---

## Что делать — фронт (дёшево, основной выигрыш)

| # | Правка | Эффект |
|---|--------|--------|
| F1 | **Ленивые попапы**: `marker.bindPopup(() => buildPopup(data))` или сборка на `popupopen`; данные точки хранить в `marker.options`, без DOM/`outerHTML` на старте | Муфты: −3.2 s фриза; то же для всех слоёв с `q()` |
| F2 | Муфты: `L.circle` (радиус в метрах) → `L.circleMarker` (px) или в общий canvas-слой маркеров | дешевле проекция/redraw |
| F3 | PON/свич-связи: убрать per-line hover (или один обработчик на слой + hit-test по клику); стиль по слою, не 44k объектов с listeners | меньше памяти и событий |
| F4 | **Zoom-gating + bbox** для массовых слоёв (ONU, Муфты, PON-связи), как уже сделано у `heat_map/homes`: при zoom < 14 — кластеры/агрегаты, детали только в viewport | грузим сотни, а не десятки тысяч |
| F5 | Рендер чанками (`scheduler.yield()` / `requestIdleCallback`, по ~2k объектов) + индикатор | UI не замерзает даже на больших слоях |
| F6 | `JSON.parse` 2–4 MB и подготовка координат — в Web Worker (по возможности supercluster там же) | main thread свободен |
| F7 | (дальше) массовые слои на WebGL: MapLibre GL JS / Leaflet.glify / deck.gl | 100k+ точек и линий без фризов |

## Что делать — бэк / транспорт

| # | Правка |
|---|--------|
| S1 | `bbox` + `zoom` в `pon_links`, `onu/points`, `rack` (контракт уже есть у `heat_map/homes`) |
| S2 | Координаты числами, не строками (`onu`, `rack`, `pon_links` сейчас `"48.64"`) |
| S3 | TTFB API **0.4–0.9 s даже на 190-байтный `map/config`** → профилировать бэкенд (сессия/БД на каждый запрос) |
| S4 | На открытии страницы `map/config` запрашивается 2×, `map/config/upd` и `map/layers/upd` POST-ятся без действий пользователя — убрать |
| S5 | `ETag`/304 или `since=` для слоёв с автообновлением |
| S6 | `/assets/*` с хешем в имени — `Cache-Control: public, max-age=31536000, immutable`; nginx и тайлы (`maps.lds.online`, Apache) сейчас **HTTP/1.1** → включить HTTP/2 |
| S7 | `api/applications` в списке точек отдаёт ФИО и комментарии (с телефонами) по каждой заявке → в списке только id/координаты/иконка, детали — отдельным запросом (размер + приватность) |
| S8 | (дальше) статичные слои (муфты, связи) — векторные тайлы (PostGIS `ST_AsMVT` / Martin / tippecanoe): тот же источник для веба (MapLibre GL JS) и Android (MapLibre Native) |

---

## Порядок

1. **F1** (+F2) — один день фронта, снимает главный фриз.
2. **F4 + S1** — масштабируемость (zoom/bbox).
3. **F3, F5, F6** — плавность на слабых Android.
4. **S3, S4, S6** — отклик API и кэш.
5. F7 / S8 — если слоёв станет ещё больше.

Повторить замер: открыть `/map`, DevTools Performance, включить «Муфты» — до F1 видна long task ~3.6 s с `u` / `q` в `main-*.js`.

---

## Нативный Android (аналог NOS)

**Вердикт: да, можно** — по API CRM проще, чем NOS `/osm`.

| | NOS (уже сделали) | CRM map |
|--|-------------------|--------|
| Auth | form → cookie `PHPSESSID` | form `/login` → cookie-сессия (тот же логин сработал в ресерче) |
| Данные карты | `ajaxmap` + HTML `popupContent` → парсим lean | уже lean JSON (`coordinates`, `icon`, id) |
| Детали | из HTML / отдельные `/sw/...` | отдельный GET по id (как веб на `popupopen`) |
| Тайлы | `maps.lds.online/hot/...` | те же OSM (+ Яндекс в конфиге) |
| Слоёв | 9 markgen types | **16** system layers + custom |
| Тяжёлые | mft ~14k (canvas circles) | ONU ~25k, rack ~14k, pon_links ~44k |

Схема клиента: login → CookieJar → `api/map/layers` + filters → по активным слоям `api/devices/.../points` / links / heat_map → osmdroid + **один canvas overlay** (как NOS U21/U28), попап Compose только по тапу + detail request. WebView `/map` не нужен.

**Не «скопировать NOS за неделю»:** другой хост/сессия, другой каталог слоёв и фильтров, заявки/GPS/тепловые карты — отдельные экраны. Spike: login + 1–2 лёгких слоя (OLT / Free WiFi) + попап. Полный паритет — после bbox/zoom на бэке для ONU/rack/pon_links (S1), иначе на телефоне те же 2–4 MB JSON × несколько слоёв.
