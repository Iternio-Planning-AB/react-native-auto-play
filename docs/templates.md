# Templates and car-surface rendering

Templates are the core abstraction. The car platform dictates which templates are allowed;
this library provides typed TS wrappers over the native CarPlay / Android Auto templates.

| Template class | Use case |
| --- | --- |
| `MapTemplate` | Navigation map with maneuvers, trip data |
| `ListTemplate` | Sectioned list/menu |
| `GridTemplate` | Button grid |
| `SectionedItemTemplate` | List and grid sections mixed |
| `SearchTemplate` | Search input with results |
| `InformationTemplate` | Read-only information display |
| `MessageTemplate` | Alert/modal messages |
| `SignInTemplate` | Android-only authentication (QR/PIN/input) |

All except `MessageTemplate` extend `Template<TemplateConfigType, ActionsType>`
(`src/templates/Template.ts`), which provides an `id` — templates that render a surface
supply their own, everything else gets a generated uuid — lifecycle callbacks via
`TemplateConfig` (`onWillAppear`, `onDidAppear`, `onWillDisappear`, `onDidDisappear`,
`onPopped`, plus `autoDismissMs`), the navigation stack (`setRootTemplate()`, `push()`,
`popTo()`), and `setHeaderActions()`.

Stack operations not tied to a single template live on `HybridAutoPlay`: `popTemplate()`,
`popToRootTemplate()`, `popToTemplate()`.

## The gotchas

- **Native template objects are module-level singletons, not per instance.** Each
  `src/templates/*.ts` creates one `NitroModules.createHybridObject('ListTemplate')` at
  import time; a JS `Template` instance is a thin proxy holding an `id`, and every call is
  `HybridXTemplate.method(this.id, ...)`. The id is the only correlation key, so it must be
  unique and stable for the template's lifetime. There is no dispose API.
- **Calling a method on a popped template rejects with a `templateNotFound` error.** Detect
  it with `ErrorUtil.isTemplateNotFoundError(e)` — errors are plain `Error`s matched by
  `message.startsWith(...)`; there are no typed error classes. Same for
  `isVoiceInputCanceledError` / `voiceInputCancelled`.
- **`MapTemplate` is effectively a singleton with a hard-coded `id = 'AutoPlayRoot'`.** The
  class field overwrites whatever the base constructor derived, so a user-supplied `id` is
  silently discarded, and constructing a second `MapTemplate` re-registers the same
  `AppRegistry` component name. Don't create two.
- **`MessageTemplate` does not extend `Template`** — standalone, only `push()`. It always
  sits on top of the stack, and pushing a second one pops the first.
- **`SignInTemplate` silently no-ops on iOS** (`HybridSignInTemplate` is `null` there).
- **`HeaderActions<T>` / action configs pick exactly one platform branch at runtime.**
  `NitroActionUtil.convert` reads only `actions.android` or `actions.ios` based on
  `Platform.OS` — filling in one platform silently yields no buttons on the other, with no
  warning. Always fill both.
- **`setComponent()` on `AutoPlayCluster` and `CarPlayDashboard` can only be called once** —
  a second call throws.
- **`mapConfig` makes a template's `actions` a discriminated union.** With `mapConfig` set,
  the template renders as a panel — `MapWithContentTemplate` on Android, a `CPMapPanel` on
  the root map template on iOS 27+ — and `actions.ios` narrows from up to three
  `TextButton`s to `PanelActionsIos` (one `TextButton` plus one optional icon-only
  `ImageButton`), because that is all a panel can show. Two consequences that are easy to
  hit: TypeScript cannot narrow the union when `mapConfig` comes from a variable or prop
  rather than an inline literal — branch with `if (mapConfig)` into two separate
  constructor calls instead of passing it through — and on iOS a panel's own
  `headerActions` are applied to the **root map template's** nav bar, since CarPlay has no
  separate header behind a panel (`PanelHeaderActions` drops the `ios` key for that
  reason).
- **`mapConfig.keepRootMapButtons` / `keepRootHeaderActions` are resolved when the template
  renders, not when it's built.** The root's current controls are read at render time: on iOS
  in `applyPanelControls` (`AutoPlayMapPanelDelegate.swift`), which every panel apply path goes
  through, and on Android in `Parser.parseMapWithContentConfig`. Root changes then have to
  re-render the keeping template. On iOS the root's `_invalidate` already hands off to the top
  panel, and a revealed panel is applied again in `handlePanelPopped`. On Android,
  `MapTemplate.setMapActions` / `setTemplateHeaderActions` / `setHideControls` call
  `AndroidAutoScreen.refreshMapContentScreens`, which rebuilds covered screens too, because
  `onGetTemplate()` returns the cached template when a screen is revealed. Any new root
  control that a `mapConfig` template reads needs the same refresh.

## MapTemplate specifics

- `updateManeuvers` requires `startNavigation()` first, and differs per platform: Android
  replaces all supplied maneuvers, iOS only updates travel estimates when maneuver ids match.
- iOS navigation session lifecycle (`ios/templates/MapTemplate.swift`):
  - A trip started from the trip preview starts the session with CarPlay's own `CPTrip` (all
    route choices, `activeRouteChoice` tracks the chosen one); a follow-up `startNavigation`
    with the same trip and route id is ignored.
  - CarPlay confirms a session start asynchronously (~20 ms) and raises "Attempted to start a
    new navigation session while one is already active" when that session is finished before
    and another one started. Reproduced on device with `startNavigation(A)` immediately
    followed by `startNavigation(B)`. So JS starts are handed to CarPlay on the next main queue
    turn (back to back starts collapse to the last trip), and a session is never replaced, nor
    a new one started after a stop, before it is `minimumSessionAge` (300 ms) old.
  - All `HybridMapTemplate` calls go through `TemplateUpdateQueue` in JS call order; session
    updates sent while a start is pending are replayed once it ran (`performWithNavigationSession`).
  - A session still active on scene connect or disconnect is finished; the scene can reconnect
    without a disconnect after the app was in the background. JS is not notified
    (`onStopNavigation` only reports CarPlay cancelling navigation), so apps have to start
    navigation again after `didConnect`.
- Android matches that: `NavigationManager` also calls `onStopNavigation` when its session is
  destroyed, and `template/MapTemplate.kt` swallows that call (checked against the session
  lifecycle captured at creation). Only host-initiated stops reach JS.
- `hideControls` is applied natively:
  - Android: `Parser.parseMapActions` / `parseMapHeaderActions` add `FLAG_IS_PERSISTENT`
    (Car API 5+). Map-content and trip/route preview templates read the root map's setting
    through `Parser.getRootMapTemplateConfig()`, so every caller has to pass it.
  - iOS: `MapTemplate.applyHideControls()` sets the two `CPMapTemplate` properties. The panel
    delegate and `showTripSelector` turn auto-hide off while a panel or the trip selector is
    shown, and `_invalidate` restores the mode.
    CarPlay can't hide map buttons while keeping the bar, which is why there is no such mode.
    With auto-hide off, CarPlay never shows a bar that was presented empty once buttons are
    added (header actions set later via `setHeaderActions`, and also the root map, which is
    presented before `invalidate()` applies its buttons). `_invalidate` works around it by
    enabling auto-hide right before `applyHideControls()` disables it again — don't remove it.
- `updateTravelEstimates(steps)` must receive only *future* steps — no origin, no passed steps.
- `showTripSelector` validates synchronously and **throws** (empty trips, empty
  `routeChoices`, routes with `< 2` steps). In `__DEV__` on Android it also warns about
  non-unique destination names, because the last step's `name` becomes the Android Auto title.
- `setManeuverState` is a no-op on Android (no equivalent API). Updating an existing alert is
  broken on Android Automotive — each `updateAlert` shows a new alert.
- **CarPlay does not repaint maneuver colors in place.** To react to a dark/light switch you
  must resend the maneuver with a *new* id. Listen to `onAppearanceDidChange` and prefer
  `ThemedColor` over static colors.

## React components on car surfaces

Templates accept a React component (`component` prop) rendered on the car's surface. It
receives `RootComponentInitialProps` (`id`, `rootTag`, `colorScheme`, `window`); cluster
components receive `AutoPlayClusterInitialProps` (adds iOS `compass`, `speedLimit`).

Providers are wired automatically and cannot be opted out of:
`MapTemplateProvider` (`src/components/MapTemplateContext.tsx`, exposes `useMapTemplate()`),
`SafeAreaInsetsProvider` (`src/components/SafeAreaInsetsContext.tsx`, exposes
`useSafeAreaInsets()`; `SafeAreaView` applies them), and `WindowInformationWrapper` (keeps
`window` current — a passthrough on iOS, since CarPlay windows never resize).

Only three places render arbitrary React: a `MapTemplate`'s `component`, a cluster, and the
dashboard. `useMapTemplate()` / `useSafeAreaInsets()` / `useFocusedEffect()` work nowhere else.

## Scenes (non-template surfaces)

- `CarPlayDashboard` — iOS only, rendered alongside the main app.
- `AutoPlayCluster` — both platforms. Cluster ids are generated natively and arrive via
  `RootComponentInitialProps.id`.

## Hooks

| Hook | Platform | Purpose |
| --- | --- | --- |
| `useMapTemplate()` | both | Current `MapTemplate` instance |
| `useNavigationIntent()` | Android | Latest OS navigation intent plus `resetNavigationIntent()` |
| `useSafeAreaInsets()` | both | Screen-safe padding |
| `useFocusedEffect()` | both | `useEffect` tied to template visibility |
| `useAndroidAutoTelemetry()` | Android | Vehicle telemetry |

- `useFocusedEffect` treats **only** `didAppear` as focused; every other render state
  (including `willAppear`) counts as unfocused. The effect is held in a ref, so changing the
  callback does not re-run it — only `isFocused` and `deps` do.
- `useAndroidAutoTelemetry` starts only when connected **and** permissions granted. An empty
  `requiredPermissions` array trivially counts as granted. With `isAndroidAutomotive: true`,
  connection events are ignored entirely and `isConnected` comes from the initial prop.
  Telemetry payloads may be **partial** (gear changes are emitted immediately, outside the
  timed update) — consumers must merge, not replace.
- Native drops a navigation intent with neither location nor query (and non-`geo:` ones
  without `act`), so listeners never see an empty one. `useNavigationIntent` subscribes on
  mount.
- Native holds one navigation intent nobody received (the cold-start one) and replays it to
  the **first** navigation-intent listener added, then drops it — a second
  hook mounted later does not get it. Disconnect drops it too.

## Surface ids (`AutoPlayModules`)

Per-surface APIs are keyed by a module name, not by template instance. `AutoPlayModules`
(`src/index.ts`) is the enum of the fixed ones — `App = 'main'`, `AutoPlayRoot`, and
`CarPlayDashboard`. Pass one of these to `HybridAutoPlay.addListenerRenderState(moduleName,
cb)` and `addSafeAreaInsetsListener(moduleName, cb)`. Cluster ids are **not** in the enum:
they are generated natively and arrive on the component's `RootComponentInitialProps.id`,
so a cluster must read its own id from props rather than assume a constant.

## Initialization flow

1. On car connection native invokes the `CarAppService` session (Android) / the scene
   delegate (iOS) directly. There is no headless JS task involved on either platform anymore
   — `installAutoPlayTimers()` (`docs/host-app-integration.md` → *Both platforms*) is what
   keeps timers running while the car surface is active, replacing a permanently-pending
   headless task that used to exist purely to satisfy Android's `JavaTimerManager`.
2. The app creates templates and calls `template.setRootTemplate()`.
3. Connection events: `HybridAutoPlay.addListener('didConnect' | 'didDisconnect', cb)`,
   where `cb(sessionId)` gets the id of the head unit session that connected or ended (a new
   one per connect, none for dashboard and cluster). Query with `getCurrentSessionId()`,
   `isConnected()` and `isCarServiceRunning()` — the latter distinguishes a car-triggered
   start from e.g. a notification-triggered one. A disconnect frees the session's templates,
   so a `didConnect` listener re-checks `getCurrentSessionId() === sessionId` after every
   `await`: an app launched from CarPlay only is suspended mid-`await` on disconnect and
   resumes in a later session or none (README → *Create the AutoPlay Experience*).
4. Per-surface visibility: `addListenerRenderState(moduleName, cb)`; safe area:
   `addSafeAreaInsetsListener(moduleName, cb)`.
