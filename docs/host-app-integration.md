# Host-app integration

**The setup instructions themselves live in the package README** —
[`packages/react-native-autoplay/README.md`](../packages/react-native-autoplay/README.md),
sections *Installation*, *Platform Setup*, *Android Auto Customization* and
*Android Automotive*. It has the actual `Info.plist`, `Entitlements.plist`, `AppDelegate`
and Gradle snippets, and it is what consumers read. Do not copy them here, and when you
change host-app setup, **update the README** — this file only records what the README
cannot usefully say.

What follows is that delta: the mechanics behind the setup and the failure modes that
produce no error message at all.

## Both platforms

- **`@iternio/react-native-auto-play/installTimers` (README → *Register the AutoPlay
  Components*) must be the consuming app's first *import*.** `installAutoPlayTimers()`
  (`src/utils/AutoPlayTimers.ts`) isn't exported from the package's main entry at all — it's
  deliberately only reachable through this side-effect-only module, so "runs before anything
  else" is enforced by the API shape (there's no function a caller could call from the wrong
  place) rather than left as a rule to get right. ES import declarations are hoisted and
  evaluated in source order, so this import still has to come before everything else in the
  entry file. If it's skipped, `setTimeout`/`setInterval`/`requestAnimationFrame` silently keep
  RN's default behaviour — they throttle or pause while the phone is backgrounded/locked, even
  though CarPlay/Android Auto keeps the process itself alive. No error, no warning; ETA updates
  and telemetry just quietly stop. `src/hybrid/HybridAutoPlayTiming.ts` is the rest of the JS
  side; `HybridAutoPlayTiming` (Swift/Kotlin) is the native scheduler backing it —
  a plain always-running timer on both platforms, deliberately not `CADisplayLink`
  (iOS)/`Choreographer` (Android), since those are exactly what RN's own `RCTTiming`/
  `JavaTimerManager` use and both pause under the same conditions this exists to avoid.
  On Android this replaced a permanently-running headless JS task
  (`AndroidAutoHeadlessJsTask`) that existed purely to satisfy `JavaTimerManager`'s
  `isRunningTasks` escape hatch — process survival itself is unrelated and still comes from
  `AndroidAutoService`'s own `startForeground()` call.

## iOS

- **The library owns the app's only `RCTReactNativeFactory`** (`ios/ReactHelpers/AutoPlayReactHost.mm`,
  README → *AppDelegate and the React Native factory*); the host `AppDelegate` has no React
  Native code. It is **Objective-C++ on purpose**: Swift in this pod is compiled with C++
  interop for Nitro, and with the prebuilt React core (the 0.88 default) that cannot import
  `React_RCTAppDelegate`. Keep React types out of `AutoPlayReactHost.h`, Swift only sees that
  header. Everything host-specific is resolved at runtime, so a mistake is **no compile
  error**:
  - `AutoPlayReactNativeDelegateClass` / `AutoPlayReactNativeFactoryClass` (`Info.plist`) are
    looked up with `NSClassFromString`. Expo's factory is detected as
    `Expo.ExpoReactNativeFactory` — **not** `EXReactNativeFactory`, which is its Objective-C
    base class without the react delegate handlers expo-updates relies on — and it
    `fatalError`s unless the delegate is an `ExpoReactNativeFactoryDelegate`. CarPlay views go
    through Expo's `superViewWithModuleName:…launchOptions:…`. Expo is not installed in this
    repo, so those paths are only exercised in Expo host apps.
  - `AutoPlayMainModuleName` defaults to `main`. A mismatch with JS `registerComponent` shows
    React Native's "has not been registered" error on the phone only — CarPlay keeps working.
  - The native backdrop is the optional `autoPlayNativeBackdropFor:moduleName:` selector on
    the host's factory delegate. `NitroSurface.stop` looks one level into the container the
    backdrop is stacked in to find the React root view.
  - Every CarPlay scene calls `AutoPlayReactHost.start()` on init: it mounts the main
    component in an off-screen window, as the old `AppDelegate` did on launch. Without it a
    CarPlay-only cold start never runs JS, and JS is what requests the CarPlay root views.
  - The phone (or off-screen launch) window is assigned to the `AppDelegate`'s `window` if it
    declares one, mirroring Expo's `ExpoAppSceneDelegate`: expo-system-ui,
    expo-screen-orientation and expo-updates read `UIApplication.shared.delegate?.window`.
  - The first scene to connect creates the React host and fixes its launch options. When
    CarPlay cold-starts the app, the phone's URL never reaches React Native's own
    `getInitialURL`, which is why `NitroLinkingManager` and `RCTLinkingManager+Custom.mm`
    stay. The phone's root view controller is created once and moved to each new phone
    window, read from the window that currently hosts it (`_hostWindow` in
    `AutoPlayReactHost.mm`), never cached: expo-updates replaces it once it has picked a
    bundle, so a cached one can be its launch-screen placeholder.
  - `NitroLinkingManager` forwards links through `RCTLinkingManager`'s **scene** entry points
    (`scene:openURLContexts:`, `scene:continueUserActivity:`). Since react-native 0.88 its app
    delegate entry points return `NO` for scene based apps, which silently dropped every link
    that arrives while the app is running — cold starts kept working through `launchURL`.
  - `RCTLinkingManager+Custom.mm`'s `getInitialURL` returns `launchURL` only, **never** the
    launch options like React Native's own: the phone scene passes its `connectionOptions` to
    `startReactNative`, those launch options survive a reload, and every reload would replay the
    link that cold-started the app.
- **`ios/ReactHelpers/CarPlaySceneWindows.m` gives the CarPlay scene classes an empty
  `windows` (dev-menu builds only).** `-[RCTDevMenu showOnShake]` sends `windows` to every
  connected scene, so shaking the phone while CarPlay is connected crashes with an unrecognized
  selector otherwise. It must stay **empty**: `RCTAppearance.setColorScheme` overrides the style
  of every window it gets from `windows`, so real CarPlay windows would follow the phone app's
  forced theme instead of the car's day/night. Remove it once React Native skips non-
  `UIWindowScene`s there; no React Native patch, the prebuilt core must keep working.
- **A React reload keeps the car surfaces' React Native surfaces and restarts them in the new
  JS instance**, which only works if that instance registers their components again. The head
  unit gets this from `HybridAutoPlay.addListener('didConnect')` replaying the current session;
  clusters from `HybridCluster.addListener('didConnectWithWindow')` replaying every cluster
  with a window (`SceneStore.getClusterIdsWithWindow()`, same as Android's
  `getClusterSessions()`), and `HybridCluster.initRootView` keeps a root view that is already
  there. Without it a cluster's random module name is never registered again and the reload
  ends in a "has not been registered" red screen.
- The four scene delegates ship with the library but are referenced by **string class
  name** in the consumer's `Info.plist` (README → *Scene delegates*). Nothing links the two,
  so a typo breaks exactly one surface while the others keep working — a very quiet partial
  failure. Renaming a delegate class is therefore a breaking change that must be reflected
  in the README's `UISceneConfigurations` block.
- Native template/window mutation is main-thread-only, enforced via `@MainActor`
  annotations rather than manual dispatch. Keep new Swift code annotated the same way.
- **Template updates and navigation calls (`setRootTemplate`, `pushTemplate`, the pops,
  `setTemplateHeaderActions`, every `update*`/`set*` on the template hybrids and all of
  `HybridMapTemplate`) go through `TemplateUpdateQueue` (`ios/utils/`)**, which runs them on
  the main actor one after another in JS call order, each awaiting CarPlay's completion
  before the next starts. **Don't use `Promise.async` + `MainActor.run` or
  `DispatchQueue.main.async` for these**: unstructured tasks reach the main actor in any
  order, so a later `setHeaderActions` could be overwritten by an earlier one, and a pop could
  run while a push is still animating. `enqueue` for `Promise` methods, `post` for sync ones
  (after a synchronous template lookup, so a missing template still throws). A queued
  operation must never await another queued one — it would wait for itself. Voice input
  stays off the queue since it holds its template on screen for seconds. Native-initiated
  pushes (e.g. `SearchTemplate`'s results list) go through the queue too. The head unit
  scene calls `TemplateUpdateQueue.reset()` on connect and when the current session
  disconnects (not on a late disconnect of an older one), so a CarPlay completion that never
  fires for a scene that went away can't block every later call.
- **Two threads reach the Swift side: the main thread (UIKit/CarPlay delegate callbacks)
  and the JS/Nitro thread.** Hybrid spec methods that are plain `throws` — no
  `Promise.async`, no `MainActor.run` — run *on the JS thread*, and `createXTemplate` and
  every `addListener*` are in that group. Any shared mutable state they touch must be
  synchronised: Swift `Dictionary`/`Array` are not thread-safe, and a concurrent access
  crashes with `KERN_INVALID_ADDRESS` inside `Dictionary.subscript` or silently loses
  writes (read-filter-reassign, as in `TemplateStore.purge()`). The convention is an
  `NSLock` plus a private `withLock` / `withListenersLock` helper — see `HybridAutoPlay`,
  `HybridCluster`, `HybridCarPlayDashboard`, `SceneStore`, `TemplateStore`, `SymbolFont`,
  and `VoiceInputManager.ResultBox` for the original.
- **Exception: `CPInstrumentClusterControllerDelegate` can be called from CarPlay's XPC
  queue.** Unlike the scene delegates, which the SDK declares main-actor, it has no thread
  annotation. On a dropped car connection `_invalidate` calls
  `instrumentClusterControllerDidDisconnectWindow` two or three times for the same window,
  from the XPC queue and once on main, in varying order. Touching UIKit off main (e.g.
  clearing a `rootViewController`) traps Swift's `@MainActor` isolation check, so the window
  disconnect ignores the off-main calls and the main one does the cleanup. Don't re-dispatch
  them instead: a deferred call can land after a later connect and tear down the live window.
- **A cluster mode switch (map ↔ navigation app) connects a new window without disconnecting
  the old one**, and the old window never gets a disconnect later either, so
  `instrumentClusterControllerDidConnect` stops the previous window's React root itself.
- **Always snapshot listeners under the lock and invoke the callbacks outside it.**
  Callbacks run JS and can re-enter: `TemplateStore.removeTemplate` → `onPopped` →
  `VoiceInputTemplate.onDidDisappear` → `removeTemplate`.
- Both `NSLocking.withLock { }` and explicit `lock()` / `defer { unlock() }` are fine and
  both appear in the codebase (`VoiceInputManager` uses the former, the newer locks the
  latter). `withLock` *looks* like it needs iOS 16, but Foundation declares it
  `@available(iOS 8.0, *)` with `@_alwaysEmitIntoClient`, so it is inlined into the client
  and back-deploys below the pod's deployment floor. This has been flagged as an
  availability problem in review before, wrongly. **Don't rewrite one form into the other.**
- Cluster support requires iOS 15.4+. The `com.apple.developer.carplay-maps` entitlement is
  Apple-approval-gated (the Simulator works without it).
- Dashboard "open head unit" buttons open a generated `<bundleId>://<uuid>` URL, which is
  why `CFBundleURLSchemes` must contain the bundle identifier (README → *Dashboard buttons*).

## Android

- **No manifest setup is required in the host app.** The `CarAppService`, permissions,
  `automotive_app_desc.xml` and `minCarApiLevel` all live in the library's own
  `AndroidManifest.xml` and are merged in.
  `apps/example/android/app/src/main/AndroidManifest.xml` is nearly empty for that reason.
- **`AndroidAutoService.onCreate()` calls `(application as? ReactApplication)?.reactHost?.start()`
  — do not remove it.** Android Auto can start this service directly (a car icon press) with
  `MainActivity` never having launched, and `reactHost` is a `by lazy` property nothing else
  touches in that path. Without this call the service and session come up fine but the JS
  instance never boots, so the car screen is stuck on the placeholder `AppIcon` message
  forever with no error. `start()` is documented as safe to call even when the instance is
  already running (e.g. the phone app was opened first) — it no-ops in that case. This used
  to happen as a side effect of binding to the now-removed `HeadlessTaskService`; removing
  that for the `installAutoPlayTimers()` rework (*Both platforms*, above) silently broke
  cold starts from Android Auto until this call was added back explicitly.
- **Behaviour is controlled by Gradle properties, not code.** The defaults live in
  `packages/react-native-autoplay/android/gradle.properties`; the consumer-facing ones are
  documented in the README (*Android Auto Customization* and *Android Automotive*). Don't
  re-list them here — read the file for the current set, and add new ones to the README.
- **The property resolution order is the footgun.** `getExtOrDefault(name)` reads
  `rootProject.ext.<name>` first, then falls back to
  `project.properties["ReactNativeAutoPlay_" + name]`. So an unprefixed property in
  `gradle.properties` is **silently ignored**, and an existing `rootProject.ext` value
  (the React Native template defines `ext.minSdkVersion`) **wins over** the prefixed
  property. Any new property must be documented with the prefix.
  - A non-`navigation` category swaps in the lean `AndroidManifest-nonnav.xml` (drops
    navigation/map/surface permissions, cluster category, geo intent filter). An invalid
    category fails the build with a `GradleException`.
  - `isAutomotiveApp=true` swaps the Kotlin sourceSet (`src/automotive/java` instead of
    `src/auto/java`), the manifest (`src/automotive/` instead of `src/main/`), and the
    `androidx.car.app` artifact (`app-automotive` instead of `app-projected`). It also adds
    `useLibrary 'android.car'`, which requires API 29 — the build does **not** enforce that,
    so the host app must raise `ReactNativeAutoPlay_minSdkVersion` itself (the library's
    default in `android/gradle.properties` is lower). The host app must also remove its
    launcher activity in that variant, or the Automotive launcher shows two icons.
- **Every config change, rebuild and stack operation goes through `TemplateUpdateQueue`**
  (`utils/`), a single background thread that keeps them in JS call order: `enqueue` for
  `Promise` methods, `post` for sync methods (after a synchronous template lookup, matching
  iOS) and from the main thread, `runAndWait` only off the JS thread — it waits for
  everything queued before it. **Never mutate a template config from `Promise.async` or the
  main thread directly** — a setter copies the config and rebuilds from the registry, so two
  running at once silently drop one change (e.g. `setHeaderActions` and `setMapButtons`
  fired from the same React commit). Inside the template use `updateConfig { it.copy(…) }`,
  which applies the change to the currently registered instance. Queued jobs must never
  wait on the JS or main thread.
- **Stack operations** (`setRootTemplate`, `pushTemplate`, `popTemplate`,
  `popToRootTemplate`, `popToTemplate` on `HybridAutoPlay`, plus `showTripSelector`,
  `hideTripSelector` and the trip selector callback) are main-thread-only, so they use
  `enqueueOnUi` / `postOnUi`: the queue posts them to the main thread without waiting, and
  both being FIFO keeps JS call order. **Never post a stack operation to the main thread
  directly** — it overtakes a pop still in the queue, e.g. a message template popped in an
  effect cleanup followed by `showTripSelector` re-pushed the message above the trip
  selector, and Android Auto, throttling the burst ("too many refreshes"), stayed on the
  message. Look the template up inside the job: every config update registers a new
  instance. Failures come back as rejected promises by design.
- OS-triggered navigation intents are handled in `AndroidAutoSession` — `onCreateScreen` for
  the one that starts the session, `onNewIntent` afterwards — parsed by
  `NavigationIntentParser` and emitted through `HybridAndroidAutoNavigation`; coordinates
  `0,0` are a sentinel meaning "no coordinates, geocode the query". The merged manifests
  declare `NAVIGATE geo:` on the car app service and, on Android Automotive, on
  `CarAppActivity` together with `VIEW geo:` (search) and `VIEW geo.action:` (custom
  actions). The car Assistant checks those activity filters before routing to the app, so a
  host that overrides `CarAppActivity`'s manifest entry must keep them. Details in
  [`types-and-conversions.md`](types-and-conversions.md#voice-input).
- Clusters are given a placeholder `APPICON` action because `androidx.car.app` crashes
  without one, even though clusters can't display actions.
- Release builds need `-keep class com.margelo.nitro.swe.iternio.reactnativeautoplay.** { *; }`
  in ProGuard rules.
- `fix-prefab.gradle` works around an AGP/Prefab ordering bug where the prefab publication is
  configured before the `.so` is built, producing header-only output and undefined-symbol
  link errors downstream. **Don't remove it.** `CMakeLists.txt` requires C++20.
