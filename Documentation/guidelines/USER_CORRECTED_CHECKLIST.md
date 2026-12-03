# User-corrected checklist (verification)

> **Для ИИ-ревьюера:** проверь проект по пунктам ниже. Каждый пункт — реальное требование или замечание пользователя, которое уже должно быть реализовано.
> **Для агента-разработчика:** после каждого требования или замечания пользователя — добавь или обнови пункт здесь **в том же ходе**. Перед правками прочитай весь файл.
> **Для восстановления:** разделы идут в порядке сборки проекта с нуля (P → A → U → D → B → R).

Формат пункта:

    - [ ] ID — что должно быть
      Verify: где смотреть / ожидаемое поведение

Отмечай `[x]` только после проверки в коде/на устройстве.

---

## P. Продукт

- [x] P1 — Исследование сервиса `https://nos.lds.online/osm` (карта OSM через `https://maps.lds.online`): зафиксированы используемые HTTP/API endpoints, форматы данных маркеров/точек и вывод, нужен ли доступ к репозиторию NOS для нативной интеграции.
  Verify: `Documentation/research/NOS_OSM_API_RECON.md` содержит endpoints (`/ajax/ajaxmap.php` modes/types, тайлы `maps.lds.online/hot/...`), объёмы markgen и вердикт по репо; секреты входа не хранятся в репозитории.
- [x] P6 — Бриф оптимизации сервера markgen: объёмы 9 type (**≈15 MB**, не 9; лидеры `mft`~8.1 + `sw`~5.5), причина (`popupContent` HTML), приоритеты P0–P5 (lean list, detail endpoint, bbox, delta) — файл для передачи бэку.
  Verify: есть `Documentation/research/NOS_MARKGEN_SERVER_OPTIMIZATION.md` с таблицей размеров и чеклистом серверных изменений.
- [x] P7 — Ресерч производительности `https://maps.crm.lds.online/map` (Leaflet SPA, 16 слоёв): таблица объёмов/времени по endpoint’ам слоёв, причина фриза по trace (eager-попапы `q()` для каждой точки, Муфты ~14k → long task ~3.6 s) и план правок фронт F1–F7 / бэк S1–S8 с порядком. Без секретов и персональных данных.
  Verify: `Documentation/research/CRM_MAP_PERF.md` содержит таблицу слоёв (pon_links ~44k, onu ~25k, rack ~14k), раздел «Главная причина фриза» и списки F/S; в файле нет пароля/cookie/ФИО.
- [ ] P8 — Вердикт: нативный Android-клиент для `https://maps.crm.lds.online/map` **возможен** по той же схеме, что NOS (логин → cookie-сессия → lean JSON слоёв → osmdroid/canvas, без WebView карты). API CRM уже lean (точки без HTML), детали устройств догружаются отдельно; полный паритет = 16 слоёв + фильтры/автообновление/GPS/заявки — отдельный объём, не «переименовать NOS». Тяжёлые слои (ONU/муфты/PON-связи) на телефоне — только viewport/canvas как U21/U28, иначе фриз. Репо CRM для spike не обязателен; для bbox/delta — желателен бэк.
  Verify: в `Documentation/research/CRM_MAP_PERF.md` (или отдельном брифе) есть раздел «Нативный Android» с вердиктом «можно», схемой auth+endpoints и ограничением по тяжёлым слоям; секреты входа в репо не пишутся.
- [x] P2 — Нативный Android UI карты поверх NOS API (удобнее WebView `/osm`): login + `PHPSESSID`, тайлы `maps.lds.online` через **osmdroid**, lean markgen полного набора веб-`map_osm.js` (`DEFAULT_MAP_TYPES`: sw, uzel, pon_new, mft, wifi, usil, ktv_amp, line, mft_line) на общем CookieJar; без WebView `/osm`.
  Verify: tab «Карта»; osmdroid + LDS tiles; легенда Коммутаторы/Узлы/PON/КТВ/WIFI; типы = все loaders из `map_osm.js`, не ручной subset.
  Изм. 2026-11-10: убрали ручные «урезанные» списки — полный паритет markgen types с вебом.
  Изм. 2026-11-10: зафиксирован osmdroid + expect/actual (не MapLibre, не KMP-osmdroid).
- [x] P3 — Нативная авторизация = session-login как у веба: GET `/login` → POST `login`/`password`/`next`/`submit-login` → успех только при **302 на next** (или страница карты без формы входа); cookie `PHPSESSID` в Ktor CookieJar. Не считать успехом выдачу PHPSESSID и не использовать `get_count` как proof (он публичный). Неверный пароль не пускает в приложение.
  Verify: `NosAuthRepository.login` бросает на «Неверное имя…» / форме входа; после успеха открывается `/osm` без redirect на login; wrong-password тест/ручная проверка не вызывает `onAuthenticated`.
  Изм. 2026-11-10: было → успех по PHPSESSID+`get_count` (ложный пропуск) → стало → web 302/страница карты.
- [x] P5 — Сессия переживает перезапуск: `PHPSESSID` в `AppPreferences.KEY_PHPSESSID`; prefs файл `nos`. Старт: `restoreSession` → `SessionRestoreResult`: **Valid** (HTML карты) / **Invalid** (форма логина → `remove` + login) / **Unreachable** (нет сети/таймаут → **не** сбрасывать cookie, пустить в app). Preview — `InMemorySettings`.
  Verify: онлайн + живая сессия → сразу карта; airplane + сохранённый PHPSESSID → не login-экран, карта из Room если офлайн-кэш вкл; сервер вернул signin → login и cookie стёрт.
  Изм. 2026-11-10: было `NosSessionStore` → `AppPreferences`.
  Изм. 2026-11-12: третье состояние Unreachable — offline не разлогинивает.
- [ ] P4 — Первый продуктовый экран NOS на compose-cupertino (кит из `Начальный промпт.md`): форма авторизации только API Cupertino (section/textField/button/dialog/activityIndicator), без Material.
  Verify: `LoginScreen.kt` использует Cupertino + `ScreenList`; нет material3 виджетов на экране входа; сборка `:app:shared:compileKotlinJvm` ок; on-device smoke login UI.
  Изм. 2026-11-26: в `Начальный промпт.md` добавлен блок **«ТРЕБОВАНИЯ NOS»** (UI-only Cupertino, login/autofill, адаптив U31/U32, empty stubs U33, shell/insets, карта-исключение) — см. X2.

## A. Архитектура

- [ ] A6 — CRM map client: **не** долгосрочно вести как «вторая ветка = второй продукт» (синк cherry-pick/merge между ветками ломается). Допустимо: (1) копия/отдельный репо `MapsCRM` для spike, или (2) monorepo с модулями `:app:crm:*` рядом с NOS. Общее (`:kmp:udf` / `:ui` / `:ldscore` / SettingsFactory / идея canvas) переиспользовать; NOS-specific не шарить. Вынос общей map-lib — после spike. `applicationId` CRM ≠ `online.lds.nos`. Разнести на 2 репо позже — из monorepo/копии проще, чем из двух вечно расходящихся веток.
  Verify: выбранный путь зафиксирован (отдельный репо/копия или include CRM в `settings.gradle.kts`); нет пары веток `nos`/`crm` как единственной модели продукта; CRM не тянет `NosMapRepository`/NOS markgen.
  Изм. 2026-12-03: уточнено — ветка только для фич, не как замена двум продуктам.
- [x] A1 — Payload маркеров lean: в UI-стейте нет сырого HTML `popupContent`; при parse HTML разбирается в поля `LeanMapMarker` (ip, pingType, siteId, place/Адрес, model, linkDownPorts, maintenanceId, …) и отбрасывается. Пока сервер шлёт HTML — единственный источник; regex покрывает и «Место установки», и PON «Адрес:», и «Нет линков на портах».
  Verify: `parsePopupFields` / `LeanMapMarker.ip`/`place`/`linkDownPorts`; в `MapUiData.markers` нет строки HTML попапа; `gpon-ant05` → адрес + порты + АКБ в maintenanceText.
  Изм. 2026-11-10: «детали позже» → structured extract из popup HTML при markgen.
  Изм. 2026-11-26: добавлены `Адрес:` и `linkDownPorts` (раньше терялись при parse).
- [x] A2 — Загрузка карты = **полный** набор markgen из веб `map_osm.js` (`NosMapRepository.DEFAULT_MAP_TYPES`: sw, uzel, pon_new, mft, wifi, usil, ktv_amp, line, mft_line). Список сверять с JS, не выкидывать PON/MFT «для удобства» без явной просьбы. Checkbox/bbox — дальше.
  Verify: `DEFAULT_MAP_TYPES` содержит все 9 type; `MapViewModel` → `markgenMany(DEFAULT_MAP_TYPES)`; легенда включает PON; `markgenTypesInLegend` покрывает эти type.
  Изм. 2026-11-10: subset без PON → полный паритет с `map_osm.js`.
- [ ] A3 — В проекте есть UDF как в ldsonline: модуль `:kmp:udf` (`BaseViewModel`, `UiState`, `ScreenState`, `BaseScreenLayout` / effects) и зависимости `:kmp:network` (`ApiException`), `:kmp:ldscore` (notifications enums).
  Verify: `settings.gradle.kts` include `:kmp:udf`; `app/shared` зависит от `:kmp:udf`; login/экраны наследуют `BaseViewModel`.
- [x] A4 — Prefs: один универсальный `AppPreferences(Settings)` с generic get/put/remove и ключами в `companion`; не плодить доменные одноключевые `*SessionStore` / `*Store`. In-memory для Preview/тестов — `InMemorySettings`, не `MapSettings` на проде.
  Verify: есть `data/AppPreferences.kt` и `data/InMemorySettings.kt`; нет `NosSessionStore.kt`; call sites (`App`, `LoginViewModel`, `MainActivity`) используют `AppPreferences` + `KEY_*`.
- [x] A5 — Офлайн-кэш: модуль `:kmp:db` — **весь Room-код в `commonMain`**, таргеты только Android + iOS + Desktop JVM (`BundledSQLiteDriver`). `RoomMarkerOfflineStore` тоже в `commonMain` db (не копипаста по platform source sets app). JS/Wasm: `NoOpMarkerOfflineStore` в `:kmp:network` (заглушка API). Флаг `AppPreferences.KEY_OFFLINE_CACHE`: on = UI Flow из Room + сеть `replaceType`; off = network-only. Тумблер в Настройках.
  Verify: `RoomMarkerOfflineStore` только в `kmp/db/.../commonMain`; `NoOpMarkerOfflineStore` для js/wasm; Android/Desktop/iOS создают `RoomMarkerOfflineStore(createNosDatabase().markerDao())`; Settings → «Офлайн-кэш карты»; kill app с cache on → маркеры из Room до сети.
  Изм. 2026-11-11: не заглушка на desktop — тот же Room.
  Изм. 2026-11-11: store в db commonMain + NoOp для js/wasm; prefs-тумблер + MapViewModel wiring.

## U. UI / UX

- [ ] U1 — Responsive layout-токены из ldsonline (`:kmp:ui`: `WindowWidth`, `WebViewportBp`, auth metrics); визуал приложения и login — **Cupertino** (не Material UI с референса). Форма авторизации масштабируется phone/tablet portrait/landscape.
  Verify: `LoginScreen` на Cupertino (`CupertinoSection`/`CupertinoButton`/`CupertinoText`); `:kmp:udf` ErrorView/loading без Material3; колонка `innerWidth` (≤400dp с ≥768), кнопка на ширину колонки; вертикаль — оптический центр (U32).
  Изм. 2026-11-26: было «&lt;480 кнопка full width / ≥480 min 200dp влево» → колонка ≤400 + кнопка fill + vertical center (U31/U32).
- [ ] U2 — Не копировать Material/Compose UI-скин с ldsonline; источник виджетов — Cupertino в `:app:shared` / `:kmp:udf`.
  Verify: в login и udf UI нет `material3` Button/TextField/OutlinedButton; `app/shared` не тянет `compose-material3` ради экранов.
- [x] U3 — Веб-«Профиль» NOS (= тема) не дублировать отдельным bottom-tab: настройки уже в тулбаре. В `SettingsScreen` активны блоки «Оформление» и «О приложении»; демо-«Уведомления» закомментированы (не удалены). Выход — см. U19.
  Verify: открыть шестерёнку в тулбаре — видны Оформление + О приложении, секции уведомлений нет; закомментированный блок «Уведомления» остаётся в `SettingsScreen.kt`.
  Изм. 2026-11-11: logout вынесен в Settings (U19), не отдельный tab Профиль.
- [x] U4 — Bottom nav: tabs **Карта** (`MainTab.Map`, дефолт), **Поиск** (`MainTab.Search`, U35), **Свичи** (`MainTab.Switches`, markgen `sw`), **Узлы** (`MainTab.Sites`, веб `/sw` left menu). «Профиль» / демо Desktop/Requests убраны из bar (файлы экранов не удалять, entries закомментированы). Тема — Settings overlay.
  Verify: bottom bar показывает «Карта», «Поиск», «Свичи», «Узлы»; нет «Профиль»/«Рабочий стол»/«Заявки»; `ProfileScreen.kt` / `DesktopScreen.kt` / `RequestsScreen.kt` на месте; `MainTab` entries в `CorporateShell.kt`.
  Изм. 2026-11-10: добавлен tab Карта; демо Desktop/Requests тоже закомментированы в nav.
  Изм. 2026-11-10: добавлен tab «Свичи» (markgen).
  Изм. 2026-11-10: добавлен tab «Узлы» (веб `#s_sw`); markgen-tab **Свичи** не удалять.
  Изм. 2026-11-26: добавлен tab **Поиск** (каталог point-типов, U35); **Свичи** и **Узлы** без изменений по смыслу.
- [x] U9 — Экран **Свичи** (оставить): список lean markgen `type=sw` (`NosMapRepository.markgen(TYPE_SW)`); фильтр сегментами Все/OK/DN/LD/NV по `layer_*`; поиск по имени/статусу; иконки как на карте (`resolvedIconUrl`); refresh в тулбаре (ArrowClockwise). Тап по строке → тот же `MapMarkerPopup`, что у маркера на карте (Ping/Графики/Узел/SNMP/техработы/share). Не заменяет веб-меню `/sw`.
  Verify: tab «Свичи» → список; тап строку → попап как на Карте; Графики/Узел/SNMP открывают те же overlay; сегмент DN / поиск / иконки / refresh в top bar; файлы `ui/switches/*` на месте.
  Изм. 2026-11-11: клик айтема → `MapMarkerPopup` (паритет карте).
- [x] U10 — Экран **Узлы** = веб left menu `#s_sw`: список с `GET /sw` (`NosSwRepository.sites`); тап → деталь `GET /sw/{id}` (таблица устройств: IP/адрес/тип/место/vlan, down=`red`, **mrtg** thumb как веб); поиск по имени; back из детали; refresh списка в тулбаре. Без хардкода имён узлов и без WebView.
  Verify: tab «Узлы» → ~сотни имён вроде `pumba`/`yablochnaya44a` с `/sw/{id}`; открыть узел (напр. `/sw/89`) — список IP + PNG график `/inc/other/rrd/{ip}/nolegend.png` под строкой **целиком** (не обрезан сверху/снизу); красные = down; имена не зашиты в коде.
  Изм. 2026-11-10: под каждым устройством mrtg-график как колонка веб-таблицы.
  Изм. 2026-11-10: mrtg без crop — `aspectRatio(647/182)` + `ContentScale.Fit`, не фиксированная высота/`FillWidth`.
  Изм. 2026-11-10: пустые mrtg — Coil `ImageRequest.listener` пишет в logcat `NosMrtg START|OK|ERR|CANCEL` + URL/source/throwable (диагностика, не теория).
  Изм. 2026-11-11: не подменять mrtg текстом «График временно недоступен» — как веб, всегда грузить `/inc/other/rrd/{ip}/nolegend.png` (пустой трафик = пустой RRD PNG). `MainActivity` → `httpClient` в `App` (Coil+Ktor). Text-stub запрещён.
  Изм. 2026-11-11: empty «Нет свичей на узле» по центру экрана (`fillParentMaxSize` + `Alignment.Center` в Lazy item), не прилипший к верху.
  Изм. 2026-11-26: все empty-list → `CupertinoEmptyListStub` (U33), в т.ч. «Нет графиков».
  Изм. 2026-11-11: mrtg — не залипать на закэшированном Coil HTTP 404 (`diskCachePolicy WRITE_ONLY` + clear memory/disk при создании ImageLoader); URL как веб `/inc/other/rrd/{ip}/nolegend.png` (пустой RRD PNG).
  Изм. 2026-11-12: уточнение text-stub — заглушка «График временно недоступен!» показывается **только** при реальной ошибке загрузки (файла нет, HTTP 404), как браузер рисует `<img alt>`. Пустой трафик = валидный пустой PNG (не 404) → грузится как есть, без заглушки. Общий хелпер `ui/sites/MrtgGraphImage.kt` (`SubcomposeAsyncImage` + `error`-слот), используется в `SiteDetailScreen` и `SwPicScreen`.
  Verify: открыть узел с несуществующим графиком → под строкой «График временно недоступен!» (не битая/пустая картинка); узел с реальным (в т.ч. пустым) графиком → PNG грузится.
- [x] U11 — Клик по устройству/mrtg на детали узла открывает экран как веб `/sw/pic/{ip}` (`NosSwRepository.picPage`): список day-графиков; тап по linked-графику → `/sw/pic/{ip}/{n}` (hour/day/week/month/year). Back по стеку. Без WebView.
  Verify: Узлы → сайт → тап строку/график → страница с `*.day.png`; тап day → набор `*.hour/day/week/month/year.png`; данные с `GET /sw/pic/...`, не хардкод списка PNG.
- [x] U5 — Сворачиваемая легенда как веб `#legend`: иконка + подпись + count; **чекбоксы** вкл/выкл слои на карте (`visibleLayers` / `ToggleLayer` / `ToggleGroup`) без перезагрузки markgen; данные из OOP-каталога. Панели **TopStart**, порядок сверху вниз: **Обновление** → **Легенда** (не кроют zoom +/-). Старт — обе панели **свёрнуты** (`initiallyExpanded = false`). Состояние чекбоксов переживает перезапуск: скрытые `layer` в `AppPreferences.KEY_MAP_HIDDEN_LAYERS`; новые слои по умолчанию видны.
  Verify: холодный вход на Карту — видны только заголовки «Обновление» и «Легенда» (свёрнуты), Обновление выше Легенды; развернуть → чекбоксы; снять «Свич доступен» → зелёные свичи пропадают; kill app → снова скрыты; zoom свободны.
  Изм. 2026-11-10: checkbox show/hide; панели снизу → TopStart (не кроют зум).
  Изм. 2026-11-11: persist hidden layers через `AppPreferences`.
  Изм. 2026-11-12: строка легенды «Скрытые свичи» (`item("nv", …, "layer_nv")`, серый `mm_20_grey.png`) — **наше добавление поверх веба**, в веб-легенде `#legend` её нет. Слой `layer_nv` при этом реальный (сервер отдаёт `layer_ok|ld|dn|nv`); используется и как фильтр «NV» на экране Свичи. **Не удалять** (намеренно, подтверждено пользователем).
  Изм. 2026-11-11: порядок Обновление над Легендой; старт свёрнутыми.
- [x] U6 — Иконки маркеров на карте совпадают с легендой/markgen: `LeanMapMarker.resolvedIconUrl()` (`icon` с сервера, иначе catalog по `layer`) → osmdroid `Marker.icon` через `MarkerIconCache` (не дефолтный пин). На карте отрисовка **×1.5** от пикселей PNG (`MarkerIconCache.DISPLAY_SCALE`); легенда/списки без этого scale.
  Verify: свичи/узлы/wifi на карте цветными PNG с `nos.lds.online/images/map/...`, как в легенде; уникальные URL кэшируются; маркеры заметно крупнее исходного PNG (~1.5×).
  Изм. 2026-11-11: маркеры на карту только **после** загрузки иконок (`displayMarkers`); параллельный download + disk cache `map_icons` — без вспышки стандартного osmdroid-пина.
  Изм. 2026-11-11: `DISPLAY_SCALE = 1.5f` при создании drawable для osmdroid.
- [x] U17 — Связи на карте (`type=line` / `mft_line`): сервер отдаёт **отрезки** `lat1,lng1,lat2,lng2` (числа или строки), **без** `layer`/`color` — слой выводится из типа (`line`→`layer_line`, `mft_line`→`layer_mft_line`). Отдельная модель `LeanMapLine` (не точка-маркер), парсер `NosMapRepository.markgenLines`/`parseLeanLines` (пропускать вырожденные `p1==p2`). В `MapViewModel` держатся отдельным списком `MapUiData.lines` (в памяти, грузятся параллельно маркерам; `buildData`/offline-observe их сохраняют), фильтр по `visibleLayers` (чекбокс «Связи»). На Android линии рисует единый `NosMapFeaturesOverlay` (canvas, под точками); `NosMapCanvas(lines=…)` в expect + все actual. ~3270 отрезков `line` + ~10 `mft_line`. Room-персист линий — отдельный этап (пока только в памяти).
  Изм. 2026-11-23: было N× `Polyline` → один canvas overlay.
  Verify: Карта → включён слой «Связи» → синяя сеть линков (плотный клубок у хабов + длинные магистрали); снять «Связи» → линии исчезают; маркеры поверх линий; экран входа — поле пароля с иконкой глаза.
- [x] U7 — Клик по маркеру (все типы sw/uzel/pon/wifi/…) открывает попап паритета вебу: поля IP/узел/место/модель; **Ping** (`ajaxping`); **Графики** → `/sw/pic/{ip}`; **Узел** → `/sw/{id}`; **SNMP** — те же данные, что веб тянет в UI (`GET /sw/snmp/{ip}` shell + `ajax/ajaxsnmp.php`: на open как веб `LabelOff`→`mode=label_off`, `Ports`→`mode=new_port_description`), показ в **своём** Compose UI (`SnmpScreen`), **не** WebView и не браузер; **техработы** (`maintenance` + комментарий). В заголовке попапа — иконка маркера (`resolvedIconUrl`) рядом с именем. FDB/RMON/Getmac — позже, не блокер закрытия SNMP-базы.
  Verify: тап маркер / deep link → SNMP → нативный список портов + label/free из ajaxsnmp; в коде нет `openUri(.../sw/snmp/)`; Ping/Графики/Узел/техработы как раньше; в title попапа PNG как на карте/легенде.
  Изм. 2026-11-26: ключ SNMP на вебе — **только IPv4** в path (`/sw/snmp/{ip}`). Имя/hostname маркера — текст ссылки / поле `sw_hostname` на странице, не path. Проверено живой сессией: `/sw/snmp/` и `/sw/snmp` **байт-в-байт = `/sw`** (меню узлов `s_sw`, без `nb_id`/портов). Hostname в path (`50_let_43_p1-bs`, `gpon-a01`, `pumba`, muff `S02-3-9`, …) → **тот же** `/sw`-шелл, не деталь устройства. IPv4 (`10.0.10.126`, `10.0.91.247`) → SNMP UI (`nb_id`, LabelOff/Ports). Mft в `map_osm.js` клеит `'/sw/snmp/'+ip` при пустом ip → по сути ссылка на список свичей. Нативный SNMP — только непустой IPv4.
  Изм. 2026-11-10: было bare InfoWindow name/type → полный попап как веб.
  Изм. 2026-11-11: SNMP не в браузер — `Overlay.SwSnmpDetail` + `NosSwRepository.snmpPage`.
  Изм. 2026-11-11: принцип — веб-UI только подтягивает ajax; мобильный UI подтягивает **те же** mode’ы, свой экран.
  Изм. 2026-11-11: парсер портов принимает `id="l_"` без цифры (недоступный свич / eth0), не показывает ложное «Нет данных портов».
  Изм. 2026-11-11: SNMP-база закрыта (open = label+ports + deep link); доп. mode’ы — отдельный шаг.
  Изм. 2026-11-11: иконка в title `MapMarkerPopup`.
- [x] U17 — Deep link для теста SNMP: `VIEW https://nos.lds.online/sw/snmp/{ip}` (manifest pathPrefix) или extra `snmp_ip` → после логина сразу `Overlay.SwSnmpDetail` (не браузер). `MainActivity` `singleTop` + `onNewIntent`.
  Verify: `adb shell am start -a android.intent.action.VIEW -d "https://nos.lds.online/sw/snmp/10.0.93.243"` (или `-e snmp_ip 10.0.93.243`) открывает нативный SNMP с этим IP.
- [x] U16 — Попап маркера: **Копировать** (буфер) и **Поделиться** (системный share sheet) — plain text только из реальных полей `LeanMapMarker` / `formatShareText()` (имя/тип/слой/IP/узел/место/модель/серийник/MAC/техработы/координаты + URL `/sw/{id}`, `/sw/pic/{ip}`, `/sw/snmp/{ip}` если ключи есть). Ничего не выдумывать. Фича mobile, на вебе её нет.
  Verify: тап маркер → «Копировать»/«Поделиться»; в тексте есть IP/узел если они на маркере; пустых выдуманных полей нет; Android share sheet открывается.
  Изм. 2026-11-26: плюс поштучное копирование полей — см. U34.
- [x] U34 — Попап маркера (`MapMarkerPopup`): у каждого показанного айтема (имя в заголовке, тип, слой, IP, узел, **Адрес**, модель, серийник, MAC, **Нет линков на портах**, техработы) иконка **DocOnDoc** копирует **только значение** этого поля в буфер (`TextShare.copy`); иконка **рядом с текстом** (`weight(1f, fill=false)`). Фидбек — **cmptoast** через `showCopiedToast` (`network.chaintech:cmptoast:1.0.8`, expect/actual — **нет JS**); Android `CMPToastApp` в манифесте; Desktop/Wasm — `CmpToastHost()`/`ToastHost`. Кнопки «Копировать»/«Поделиться» карточки (U16) остаются.
  Verify: тап DocOnDoc у поля → toast «Скопировано: …»; значение в буфере; на tablet иконка у текста, не у правого края; полное «Копировать» → «Скопировано»; у `gpon-ant05` видны Адрес и линки портов.
  Изм. 2026-11-26: фидбек через cmptoast вместо «· скопировано» в label.
  Изм. 2026-11-26: label «Место»→«Адрес»; поле `linkDownPorts` в попапе (A1).
- [x] U35 — Вкладка **Поиск** (`MainTab.Search`): каталог markgen **точечных** типов `NosMapRepository.SEARCHABLE_POINT_TYPES` (`sw`, `uzel`, `pon_new`, `wifi`, `usil`, `ktv_amp`) — **без** `mft` и линий. Фильтр сегментами Все/Свичи/PON/Узлы/Wi‑Fi/КТВ; поиск по имени/IP/месту/модели/узлу/типу. При «Все» без запроса — stub «Введите…», не полный дамп. Тап → тот же `MapMarkerPopup`. Tab **Свичи** (U9) и **Узлы** `/sw` (U10) **не** заменяются. Refresh в тулбаре. `DeviceSearchViewModel` в shell `remember` (U13).
  Verify: bottom «Поиск» → `gpon-ant05` / `10.0.95.54` находит PON; сегмент PON без запроса показывает список; «Свичи» tab по-прежнему только `type=sw`; файлы `ui/search/*`.
- [x] U36 — Zabbix из попапа маркера: URL парсится из `popupContent` (`href` на `zabbix.lds.online`, `//…` → `https://…`) в `LeanMapMarker.zabbixUrl` (на практике только `pon_new`). Кнопка **Zabbix** → `DeviceWebUi.openUrl` — Android **chooser** `ACTION_VIEW` (юзер выбирает браузер, адресная строка редактируемая; **не** Custom Tabs), iOS Safari sheet, Desktop browse; **не** WebView. Нет URL — кнопки нет. Share text включает строку Zabbix.
  Verify: Поиск → `gpon-ant05` → «Zabbix» → системный выбор браузера → `zabbix.lds.online/...hostids[]=…`; свич без кнопки Zabbix; `DeviceWebUi.android.kt` `openUrl` = `Intent.createChooser`, не `CustomTabsIntent`.
  Изм. 2026-11-26: было Custom Tabs → chooser (редактирование URL).
- [x] U8 — Блок **Обновление** как веб `#intval` / `#more_intval`: интервалы 10 секунд / 1 минута / 5 минут (default 5 мин = 300000); `setInterval` → `loadData(isRefreshing)`; UI `MapRefreshPanel` **над** легендой, старт свёрнут. Выбор **переживает перезапуск**: `AppPreferences.KEY_MAP_REFRESH_INTERVAL_MS` (ms); нет ключа → `MapRefreshInterval.WebDefault`.
  Verify: на Карте «Обновление» выше «Легенда», оба свёрнуты при старте; выбрать «10 секунд» → kill app → снова «10 секунд» в панели и tick ~10с; дефолт без prefs = 5 минут; ключ `pref_nos_map_refresh_interval_ms`.
  Изм. 2026-11-11: позиция выше легенды; старт свёрнут.
  Изм. 2026-11-26: persist интервала в prefs (раньше сбрасывался на 5 мин).
- [x] U12 — Login: `CupertinoLoginField` / `CupertinoPasswordField` на `BasicTextField` + CupertinoTheme; `ContentType`+`ContentDataType.Text` на BTF; форма в **не-lazy** `CupertinoSection`/`Column` (не `LazyColumn`/`section{}` item — Autofill слепнет). `commit()` после успешного логина. Цель — Android Autofill / Password Manager (сохранить + быстрый ввод). Без Material TextField / `CupertinoTextField`.
- [x] U12.1 — Поле пароля: встроенная иконка показа/скрытия пароля в `trailingIcon` (`CupertinoIcons.Default.Eye` / `EyeSlash`, tint = `secondaryLabel`), переключает `VisualTransformation` (None ↔ `PasswordVisualTransformation`). Состояние `revealed` внутри `CupertinoPasswordField`. Размер — **как кнопка очистки логина**: голая `CupertinoIcon` c `.size(CupertinoIconDefaults.MediumSize)` + `detectTapGestures` (не `CupertinoIconButton` — у него крупнее touch-таргет/иконка). Глаз виден **только** когда инпут в фокусе и не пустой — как `TextFieldClearButton` у логина (`focused && value.isNotEmpty()`); при очистке `revealed` сбрасывается.
  Verify: без фокуса на пароле — глаза нет даже с текстом; фокус + символы — глаз есть; убрать фокус / очистить — глаз пропадает (паритет крестику логина).
  Изм. 2026-11-13: глаз только при непустом пароле.
  Изм. 2026-11-13: глаз только при фокусе + непустом (как clear у логина).
- [ ] U12.2 — Android Autofill работает только когда на устройстве выбрана служба автозаполнения (`settings get secure autofill_service` ≠ null). Если None — не предлагает ни в NOS, ни в примере ldsonline (это настройка устройства, не код). Включение: Настройки → Пароли и автозаполнение → Google/Samsung Pass, либо `adb shell settings put secure autofill_service "com.google.android.gms/.autofill.service.AutofillService"`.
  Verify: фокус логина/пароля → предложение из Password Manager; после успешного «Вход» — диалог сохранить пароль; `LoginScreen` без ScreenList для полей.
  Изм. 2026-11-12: BTF-поля; убрать lazy section; commit после успеха.
- [x] U13 — Смена bottom-tab не перезагружает markgen/списки: `MapViewModel` / `DeviceSearchViewModel` / `SwitchesViewModel` / `SitesViewModel` живут в `CorporateShell` (`remember`), не внутри `AnimatedContent` tab content.
  Verify: Карта → Узлы → Карта без повторного полного markgen; список маркеров/легенда на месте; то же для Поиск/Свичи/Узлы.
- [x] U14 — Системный Back как ldsonline: **один** `NavigationBackHandler` — sheet → overlay pop → tab≠Карта→Карта; на Карте без overlay — double-back (<2с) выход (`MainActivity` + toast `press_again_to_exit`). Не три отдельных handler’а.
  Verify: Узлы → Back → Карта (иконка Карта сразу selected); Карта → Back → toast; второй Back <2с → `finish()`; из детали узла Back сначала pop overlay.
- [x] U15 — Main tabs keep-alive: Карта/Поиск/Свичи/Узлы остаются в composition (`TabKeepAlive` alpha/zIndex), не через `AnimatedContent` на tab. Смена tab/Back не пересобирает osmdroid-маркеры и не тормозит подсветку bottom-nav.
  Verify: Узлы → Back → иконка «Карта» активна сразу, без ожидания «прогрузки» карты; уход/возврат на Карту без полной пересборки overlays.
- [x] U18 — Экран **Карта** не ждёт полный markgen за `BaseScreenLayout`/shimmer: сразу shell (тайлы osmdroid + заглушка легенды из каталога, чекбоксы неактивны пока нет маркеров) и стриминг типов markgen по мере ответа; индикатор у панелей пока `markersLoading`. Остальные экраны по-прежнему на `BaseScreenLayout`.
  Verify: холодный вход на Карту — карта/легенда видны до конца всех 9 запросов; маркеры появляются пачками; нет полноэкранного спиннера ~3с; `MapScreen` без `BaseScreenLayout`; `MapViewModel.loadMarkersProgressive`.
- [x] U19 — **Выйти из аккаунта** в Настройках (шестерёнка): кнопка внизу `SettingsScreen` → confirm → `remove(KEY_PHPSESSID)` + `AuthGate.NeedLogin` (экран логина). Можно убрать позже без затрагивания темы.
  Verify: Шестерёнка → «Выйти из аккаунта» → «Выйти» → форма логина; после kill app снова login (нет `pref_nos_phpsessid`); тема/легенда prefs не сбрасываются.
- [x] U20 — LeakCanary подключён **только** для debug: `debugImplementation(libs.leakcanary.android)` в `:app:androidApp` (каталог `leakcanary = "2.14"`). Инициализация автоматом через ContentProvider, кода не трогаем. В release не попадает (нет `releaseImplementation`).
  Verify: debug-запуск → logcat `D LeakCanary: LeakCanary is running and ready to detect memory leaks.`; в `assembleRelease` зависимости `leakcanary` нет (`dependencies --configuration releaseRuntimeClasspath`).
- [x] U21 — **Муфты на карте**: легенда «Муфты» оставляет иконку `/images/map/pon.png` как есть; на карте `layer_pon_mft` / `type=mft` **не** создают osmdroid `Marker` и **не** качают иконку — кружки в `NosMapFeaturesOverlay.draw` (паритет веб `L.circleMarker` + `preferCanvas`), viewport-cull. Тап → тот же `onMarkerClick` (hit в том же overlay).
  Verify: легенда — `pon.png`; на карте — чёрные полупрозрачные точки; нет ~14k `Marker` для mft.
  Изм. 2026-11-23: `MftCirclesOverlay` влит в единый `NosMapFeaturesOverlay`.
- [ ] U22 — iOS карта на **обычном MapKit** без затрагивания Android: `NosMapCanvas` ios actual = `UIKitView` + `MKMapView` (стандартные тайлы Apple, **без API key**, без LDS `maps.lds.online/hot/`). Маркеры — `NosMarkerAnnotation` / `MKMarkerAnnotationView`; муфты `type=mft`/`layer_pon_mft` — `MftCircleAnnotationView` (кружок, не pin); связи — `MKPolyline`; тап → `onMarkerClick`. Файлы `androidMain` osmdroid/`NosMapFeaturesOverlay` не менять ради iOS.
  Verify: `app/shared/src/iosMain/.../NosMapCanvas.ios.kt` (+ Delegate/Annotation); `git diff` по `androidMain/**/map` пустой; на Mac/симуляторе — карта Apple, маркеры/линии/муфты, тап открывает тот же попап.
- [x] U23 — Попап маркера: кнопка **«Веб-морда»** при наличии IPv4 → открывает **HTTP UI самого устройства** `http://{ip}/` (не NOS `/sw/snmp/` и не WebView в приложении). Android: Custom Tabs; **iOS: SFSafariViewController** (+ `NSAllowsLocalNetworking`, link `SafariServices`); **Desktop: Desktop.browse** с fallback `rundll32`/`open`/`xdg-open`. SNMP остаётся нативным (U7).
  Verify: маркер с IP → «Веб-морда» → Custom Tab / Safari sheet / системный браузер на `http://10.x.x.x/`; SNMP → `SnmpScreen`; `DeviceWebUi.*.kt` + кнопка в `MapMarkerPopup`.
  Изм. 2026-11-16: `androidx.browser:1.8.0`; `rememberDeviceWebUi()`; compileAndroidMain OK.
  Изм. 2026-11-16: iOS SFSafariViewController + Desktop OS fallback.
- [x] U25 — DEBUG мигалка карты **выключена** (код `DebugBlinkOverlay` / `LaunchedEffect` / add overlay **закомментирован** в `NosMapCanvas.android.kt`, не удалён). На карте нет красного квадрата.
  Verify: Карта → нет мигающего красного квадрата в центре; в файле блоки с пометкой `DEBUG U25` в комментариях.
  Изм. 2026-11-23: было активно 600 ms → закомментировано по просьбе.
- [ ] U26 — Старт карты без «пустого» дёрганья скролла (~3 с): progressive markgen обновляет легенду/counts, но **не** должен пересобирать osmdroid overlays, если `visibleMarkers`/`visibleLines` не менялись (легенда всё выкл — тоже). Фикс: `remember` для `onMarkerClick` в `MapShellContent` (иначе Compose не скипает canvas) + early-return в `NosMapCanvas.android.kt` `AndroidView.update`.
  Verify: все слои легенды выкл → холодный вход → первые секунды скролл гладкий, красный DEBUG-мигалка продолжает мигать; после конца markgen без рывка.
- [x] U27 — **DEBUG perf:** логи tag **`NosMapPerf`**. Команда: `adb logcat -s NosMapPerf:I`. Убрать вместе с U25.
  Verify: Карта → `progressive START`…`DONE`. До: `offline replaceType mft ~2.6s` на Main. После `Dispatchers.Default` (fg cold 2026-11-23): mft replace **1.94s на worker** (tid≠Main), progressive DONE **~5.2s**, scroll gfxinfo janky **~6%** (50p 13ms / 90p 18ms). Остаток Main: `legend.snapshotFor` ~20–80ms, canvas REBUILD sw~3k ~209ms.
- [x] U28 — Карта с **офлайн-кэш выкл** + **все слои легенды вкл**: cold-start и скролл не залипают из‑за наложения маркеров. Android: один `NosMapFeaturesOverlay`; apply = списки + `invalidate` (лог `canvas update APPLY`), не N× Marker/Polyline.
  Verify: prefs cache off, hidden empty; `NosMapPerf` APPLY full set **~88µs** (было REBUILD ~512ms); scroll gfx **0.26%** janky, 50p **8ms** / 90p **11ms** (было 100% / 150ms).
- [x] U29 — Ресерч perf overlays vs веб: вывод зафиксирован в `Documentation/research/NOS_MAP_OVERLAY_PERF.md` (+ Project Brain `NOS/knowledge/map-overlay-perf-vs-web.md`). `MapView` не пересоздаётся; фриз = Main wipe+`Marker`/`Polyline`×N; веб = инкремент в `L.layerGroup` + `preferCanvas`; фон готовит данные/лёгкий Overlay, attach только Main. Направление фикса U28: (A) инкремент FolderOverlay по type/layer, (B) icon/line custom overlay как `MftCirclesOverlay`.
  Verify: файл ресерча есть; в нём таблица «карта/поток/фон/веб» и приоритеты A–E; код пока можно не менять до явного «делай A/B».
  Изм. 2026-11-23: принятый порядок работ — **сначала B (IconMarkersOverlay + LinkLinesOverlay)**, потом A (инкремент по layer); не чанковый drip Marker; не трогать `@Preview`/комменты; U25/U27 убрать перед релизом.
  Изм. 2026-11-23: B = **один** `NosMapFeaturesOverlay` (lines+mft+icons+hit), не три overlay.
  Изм. 2026-11-23: после замера U28 (APPLY ~88µs, scroll ~0.26% jank) — **карта-perf считать достаточным** для продукта; опционально позже: zoom-LOD/иконки, инкремент A, bbox API. Перед релизом обязательно снять U25/U27.
- [x] U30 — Клики: единый hit в `NosMapFeaturesOverlay` — ближайшая точка среди icons+mft в hitSlop; tie → icon (рисуется выше); miss → false (pan); линии не участвуют в hit. Не `true` на любой тап по карте.
  Verify: код `NosMapFeaturesOverlay.onSingleTapConfirmed`; на устройстве тап по иконке/муфте → попап, пустое место → pan (ручная проверка пользователем желательна).
- [x] U31 — Login на планшете (≥768dp): форма **центрирована**, колонка ≤ `AuthFormTokens.innerFormWidth` (400dp); кнопка «Вход» на **всю ширину колонки** (не 200dp слева у края экрана). Phone &lt;768 — колонка на доступную ширину, кнопка тоже full width колонки.
  Verify: `LoginScreen` — `horizontalAlignment = CenterHorizontally` + `widthIn(max = metrics.innerWidth)`; `rememberAuthFormLayoutMetrics.innerWidth` с ≥`WebViewportBp.mlg`; на 25099RP13G (portrait 1600×2560@320) uiautomator: колонка ~x400–1200 (по центру), текст «Вход» ~x762–839.
  Изм. 2026-11-26: вертикаль — см. U32 (не top-stick).
- [x] U32 — Login: **оптический центр** по вертикали на всех макетах (phone/tablet × portrait/landscape), не «прибито к верху». `BoxWithConstraints` + `heightIn(min=maxHeight)` + `Arrangement.Center` + `verticalScroll` + `imePadding`. Токены в `rememberAuthFormLayoutMetrics`: `innerWidth` / `titleSp` / `contentGap` / paddings по ширине и короткой высоте (&lt;560dp). Debug-строка «Широкий layout…» убрана.
  Verify: `LoginScreen.kt` + `WindowLayout.kt` AuthFormLayoutMetrics; 25099RP13G port — блок формы ~41–60%H; land — ~36–66%H; phone — колонка full width, тоже по центру.
- [x] U33 — Заглушки пустого списка в `ScreenList`/`LazyColumn`: общий `CupertinoEmptyListStub` (`LazyItemScope` + `fillParentMaxSize` + `Alignment.Center`), иконка+текст по **центру viewport**, не top-padded Column. Экраны: Switches / DeviceSearch (U35) / Sites / SiteDetail / SwPic («Нет графиков») / Snmp / Requests. Заголовок над пустым (pic title) — слот `above` внутри stub. Правило также в `Начальный промпт.md` (блок заглушек).
  Verify: код `ui/CupertinoEmptyListStub.kt` + call sites; нет локальных `EmptyGraphsState`/`EmptySwitchesState`/`EmptySitesState`/`EmptyDevicesState`/`EmptyState`; пустой pic — «Нет графиков» по центру списка.


## D. Данные

- [ ] D1 — Маркер — одна сущность со сменным статусом/слоем (`layer`/`state`/`icon`, напр. wifi ok↔dn); UI-группы — фильтр по полям, не отдельные копии объекта. Офлайн Room: PK стабильный (`type`+`entityId`/`ip`/`lat,lng,name`); sync markgen = **replace по `type`** в одной `@Transaction` (`DELETE WHERE type=?` + `INSERT` batch), не wipe всей таблицы и не поштучный replace всего листа; точечный upsert одного маркера (maintenance/ping) не ломает остальной type. Список узлов `SwSite` — replace всего меню; детали узла — по `siteId`. API delta — позже.
  Verify: `MarkerEntity` + `replaceType(type, rows)`; Map progressive пишет type-batch в DAO → Flow обновляет UI; смена одного maintenance не чистит другие type; фильтр UI по `layer`, не дубли групп.
- [x] D6 — Координаты markgen как веб Leaflet: пустые/`null`/отсутствующие `lat`/`lng` (и `lat1`… для линий) → **0.0** (Null Island), не отбрасывать маркер. Явный `0` тоже рисуем. Парсер `NosMapRepository.coord`; старый `coordOrNull`+skip **закомментирован**, не удалён.
  Verify: `Test-SW` / `ZZ` на карте в (0,0); линии с нулём видны. Замер markgen 2026-11-23: **точки** empty/null **4**/19092 (mft:1 ZZ; ktv_amp:3), явных point `0,0` **0**; **линии** zero-endpoint **3**/3270 (`line`), empty **0**.
  Изм. 2026-11-23: раньше blank → skip маркера.
- [x] D2 — Легенда карты — статический OOP-каталог (`MapLegendItem` / `MapLegendGroup` / `NosMapLegendCatalog`, паритет веб) **плюс** авто-дополнение: неизвестные `layer` из markgen → `discoverUnknownLayers` (title/icon с маркера), в свою группу по `type` или в «Другие»; `snapshotFor` даёт counts. Не парсить `/osm`.
  Verify: `NosMapLegendCatalog.snapshotFor` / `discoverUnknownLayers`; известные слои из каталога; новый `layer_*` в ответе появляется в легенде без правки каталога; `MapViewModel` кладёт `legend` в `MapUiData`.
  Изм. 2026-11-10: было только static catalog → static + discovery из markgen.
- [x] D3 — Узлы `/sw`: нет JSON-списка — `NosSwRepository` тянет HTML `GET /sw`, `GET /sw/{id}`, `GET /sw/pic/{path}`, SNMP `GET /sw/snmp/{ip}` + `ajaxsnmp.php` (тот же CookieJar/сессия); парсит `#s_sw` → `SwSite`, таблицу → `SwDevice`/`SwSitePage`, pic → `SwPicPage`/`SwPicGraph`, snmp → `SwSnmpPage`. Не хардкодить меню/список PNG из HTML-снимка чата.
  Verify: `sites` / `sitePage` / `picPage` / `snmpPage`; `NosEndpoints.swPic`/`swSnmp`/`AJAX_SNMP`; парсеры; `SwDevice.mrtgUrl` → `nolegend.png`; UI только через репозиторий.
- [x] D4 — Room offline не падает с `SQLException: Error code: 5, database is locked`: (1) `buildNosDatabase` → `JournalMode.WRITE_AHEAD_LOGGING`; (2) Android `createNosDatabase` — process singleton (один файл / одно соединение); (3) `RoomMarkerOfflineStore` — все записи (`replaceType`/`upsert`) через один `Mutex` + `NonCancellable` + retry на SQLITE_BUSY.
  Verify: Настройки → «Офлайн-кэш карты» вкл → несколько Home/resume и авто-refresh markgen → нет FATAL `database is locked`; в `NosDatabase.kt` есть WAL; в `RoomMarkerOfflineStore` — `writeMutex`.
- [x] D5 — Запись офлайн-маркеров (`replaceType` / `upsert`, map Entity) и progressive markgen — **не на Main**: `RoomMarkerOfflineStore` → `withContext(Dispatchers.Default)`; `MapViewModel` → `async(Dispatchers.Default)`; `mergeMutex` только вокруг UI-merge (online), не вокруг Room. Конспект: Project Brain `NOS/knowledge/room-offline-markers.md`.
  Verify: `RoomMarkerOfflineStore.kt` / `MapViewModel.loadMarkersProgressive`; `adb logcat -s NosMapPerf:I` → `offline replaceType mft` tid≠Main; жесты карты во время progressive не залипают на секунды из‑за SQLite.

## B. Сборка

- [x] B1 — Подпись APK debug **и** release через **глобальный** `~/.gradle/gradle.properties`: `KEYSTORE` / `KEYSTORE_PASSWORD` / `KEY_ALIAS_LDS` / `KEY_PASSWORD` (тот же store, что Element `signing.element.*` → `C:/keystore/lds.keystore`). Паттерн как ldsonline: `signingConfigs.release` + оба buildType на него. Секреты/пути **не** в репо и не в `local.properties`.
  Verify: `app/androidApp/build.gradle.kts` читает `hasProperty("KEYSTORE")`; `assembleDebug`/`assembleRelease` SUCCESS; в репо нет паролей keystore.
- [x] B2 — Android app id: `namespace` + `applicationId` = `online.lds.nos` (reverse DNS `nos.lds.online`). Исходники `:app:*` перенесены `git mv` `dev/walhalla/lazagne` → `online/lds/nos`, package/import обновлены. `:kmp:*` / `core` / `server` не трогать.
  Verify: `app/androidApp/build.gradle.kts`; пути `app/**/kotlin/online/lds/nos/**`; манифест `.MainActivity`; установка APK `online.lds.nos`.
  Изм. 2026-11-10: убран хардкод Desktop `debug.keystore` / `lds.signing.dir` — только global gradle props.
- [x] B3 — Desktop JVM: cupertino defaults `WindowInsets.systemBars` → `NoSuchMethodError` на CMP 1.12. Обход: `compose-material3 = "1.9.0"` + `ScaffoldDefaults.contentWindowInsets` на всех cupertino bars (`LoginScreen`, `CorporateShell` TopAppBar/NavigationBar/Scaffold). **`CupertinoBottomSheetScaffold` не использовать** — внутри всегда зовёт `CupertinoTopAppBarDefaults.windowInsets` при measure sheet; shell на `CupertinoScaffold` + overlay `RequestActionsSheet`.
  Verify: `:app:desktopApp:run` — логин → карта/свичи/узлы/настройки без `getSystemBars`; Android ок.
  Изм. 2026-11-13: ScaffoldDefaults + отказ от BottomSheetScaffold на Desktop/везде.
- [x] B4 — Имя выходного APK как в ldsonline (`archivesBaseName = applicationId-versionName`). На AGP 9: `android.base.archivesName.set("$applicationId-$versionName")` → `online.lds.nos-1.0-release.apk` (AGP добавляет `-<buildType>`).
  Verify: `app/androidApp/build.gradle.kts` → `base { archivesName.set(...) }`; `assembleRelease` → `outputs/apk/release/online.lds.nos-1.0-release.apk`, не `androidApp-release.apk`.
- [x] B5 — Сборку **веба** не вести: `include(":app:webApp")` в `settings.gradle.kts` закомментирован; js/wasmJs в `:app:shared` / `:app:webApp` / `:kmp:*` / `:core` `build.gradle.kts` закомментированы. Причина: `IrLinkageError` cupertino `0.1.0-alpha04` (Kotlin 1.9.23) vs CMP `1.12` на `CupertinoTopAppBar` / `ProvidedValue$stable`. Чинить = обновлять fork cupertino под CMP или даунгрейд Compose — не сейчас. Продукт: Android / Desktop / iOS.
  Verify: `settings.gradle.kts` без активного `webApp`; js/wasmJs закомментированы с пометкой B5; `jsBrowserDevelopmentRun` / `wasmJsBrowserDevelopmentRun` не используются.

## X. Процесс

- [x] X1 — Учётные данные NOS (логин/пароль) не коммитить и не писать в документацию репозитория; для исследований использовать только локальную сессию.
  Verify: поиск по репо не находит пароль; в `Documentation/` только плейсхолдеры/`<username>`.
- [x] X2 — Документ кита `Начальный промпт.md` содержит блок **ТРЕБОВАНИЯ NOS** с правилами продукта (Cupertino-only UI, login fields/autofill, адаптив формы, shell без BottomSheetScaffold, Desktop insets, empty-list stubs U33, ссылки на чеклист U1/U2/U12/U31–U33/B3/P4).
  Verify: в файле есть секция после Desktop-нюансов; требования согласованы с чеклистом, не противоречат B3.
  Изм. 2026-11-26: добавлен блок заглушек пустого списка (U33).
