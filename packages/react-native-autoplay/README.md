




# React Native Auto Play

**React Native Auto Play** provides a comprehensive solution for integrating your React Native application with both **Apple CarPlay** and **Android Auto**. This library allows you to build automotive-specific user interfaces using familiar React Native components and concepts.

[![npm version](https://img.shields.io/npm/v/@iternio/react-native-auto-play.svg)](https://www.npmjs.com/package/@iternio/react-native-auto-play)
[![npm downloads](https://img.shields.io/npm/dm/@iternio/react-native-auto-play.svg)](https://www.npmjs.com/package/@iternio/react-native-auto-play)
[![License](https://img.shields.io/npm/l/@iternio/react-native-auto-play.svg)](https://github.com/Iternio-Planning-AB/react-native-auto-play/blob/master/LICENSE.md)

## Features

-   **Cross-Platform:** Write once, run on both Apple CarPlay and Android Auto.
-   **New Architecture:** Supports React Native new architecture only.
-   **Template-Based UI:** Utilize a rich set of templates like `MapTemplate`, `ListTemplate`, `GridTemplate`, and more to build UIs that comply with automotive design guidelines.
-   **Navigation APIs:** Build full-featured navigation experiences with APIs for trip management, maneuvers, and route guidance.
-   **Dashboard & Cluster Support:** Extend your app's presence to the CarPlay Dashboard (CarPlay only) and instrument cluster displays (CarPlay & Android Auto).
-   **Hooks-Based API:** A modern and intuitive API using React Hooks (`useMapTemplate`, `useNavigationIntent`, etc.) for interacting with the automotive system.
-   **Headless Operation:** Runs in the background to keep the automotive experience alive even when the main app is not in the foreground.
-   **Powered by [NitroModules](https://nitro.margelo.com/)**

## Requirements

-   **iOS builds require Xcode 27+** (the iOS 27 SDK), even for apps that don't use any `mapConfig`/panel features — the library references `CPMapPanel`/`CPPanel` types internally behind `@available(iOS 27.0, *)` checks, but `@available` only defers *runtime* execution, not compile-time symbol resolution, so the SDK must be present to build at all.
-   **React Native 0.88 or newer** — on iOS the library starts React Native from its scene delegates using the 0.88 scene APIs. Stay on 0.10.x of this library for older React Native versions.
-   **`react-native-nitro-modules` 0.37.1 or newer** — the generated native bindings target that runtime shape; an older nitro-modules install fails at native build time.

## Installation

1.  **Install the package and its peer dependencies:**

    ```bash
    yarn add @iternio/react-native-auto-play react-native-nitro-modules
    ```

2.  **For iOS, install the pods:**

    ```bash
    cd ios && pod install && cd ..
    ```

3.  **For Android, the library will be autolinked.**

## Platform Setup

### iOS

#### Bundle identifier
To get the CarPlay app showing up you need to set a proper Bundle Identifier:
-   Open your app's `.xcodeproj` in Xcode.
-   Select your app target, go to the  **Signing & Capabilities**  tab.
-   Under  **Signing > Bundle Identifier**, enter your unique bundle ID (e.g.,  `at.g4rb4g3.autoplay.example`).

#### Entitlements
Create a `Entitlements.plist` file in your project, paste the content below and adjust the **com.apple.developer.carplay-maps** key to your needs. Check [Apple docs](https://developer.apple.com/documentation/carplay/requesting-carplay-entitlements) for details.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
    <dict>
        <key>com.apple.developer.carplay-maps</key>
        <true/>
        <key>application-identifier</key>
        <string>$(AppIdentifierPrefix)$(CFBundleIdentifier)</string>
    </dict>
</plist>
```
-   Open   `example.xcodeproj`
- Select the example target, go to the **Build Settings tab** and filter for entitlement.
- On **Code Signing Entitlements** enter the path to the Entitlements.plist file you just created.

#### Scene delegates
Depending on your needs you need to set up the scene delegates. The library brings following delegates:

- WindowApplicationSceneDelegate - The main scene visible on your mobile device
- HeadUnitSceneDelegate - The main scene on CarPlay device
- DashboardSceneDelegate - Scene visible on the CarPlay overview screen usualy with some other widgets like calendar, weather or music.
- ClusterSceneDelegate - Scene visible on a cars instrument cluster.

Paste this into your Info.plist and adjust it to your needs. Check [Apple docs](https://developer.apple.com/documentation/carplay/displaying-content-in-carplay) for details.
```xml
<key>UIApplicationSceneManifest</key>
	<dict>
		<key>CPSupportsDashboardNavigationScene</key>
		<true/>
		<key>CPSupportsInstrumentClusterNavigationScene</key>
		<true/>
		<key>UIApplicationSupportsMultipleScenes</key>
		<true/>
		<key>UISceneConfigurations</key>
		<dict>
			<key>CPTemplateApplicationDashboardSceneSessionRoleApplication</key>
			<array>
				<dict>
					<key>UISceneClassName</key>
					<string>CPTemplateApplicationDashboardScene</string>
					<key>UISceneConfigurationName</key>
					<string>CarPlayDashboard</string>
					<key>UISceneDelegateClassName</key>
					<string>DashboardSceneDelegate</string>
				</dict>
			</array>
			<key>CPTemplateApplicationInstrumentClusterSceneSessionRoleApplication</key>
			<array>
				<dict>
					<key>UISceneClassName</key>
					<string>CPTemplateApplicationInstrumentClusterScene</string>
					<key>UISceneConfigurationName</key>
					<string>CarPlayCluster</string>
					<key>UISceneDelegateClassName</key>
					<string>ClusterSceneDelegate</string>
				</dict>
			</array>
			<key>CPTemplateApplicationSceneSessionRoleApplication</key>
			<array>
				<dict>
					<key>UISceneClassName</key>
					<string>CPTemplateApplicationScene</string>
					<key>UISceneConfigurationName</key>
					<string>CarPlayHeadUnit</string>
					<key>UISceneDelegateClassName</key>
					<string>HeadUnitSceneDelegate</string>
				</dict>
			</array>
			<key>UIWindowSceneSessionRoleApplication</key>
			<array>
				<dict>
					<key>UISceneClassName</key>
					<string>UIWindowScene</string>
					<key>UISceneConfigurationName</key>
					<string>WindowApplication</string>
					<key>UISceneDelegateClassName</key>
					<string>WindowApplicationSceneDelegate</string>
				</dict>
			</array>
		</dict>
	</dict>
```

#### Deep links
`WindowApplicationSceneDelegate` forwards custom URL schemes and universal links to React Native's `Linking` API, so no extra `AppDelegate` or scene wiring is needed.

- **App not running:** the link is returned by `Linking.getInitialURL()`.
- **App already running:** the link is delivered as a `Linking` `'url'` event. This includes the case where CarPlay launched the app and the phone UI is opened by a link afterwards.
- **Links that arrive before JS has called `getInitialURL()`** are kept and returned by that first call. Only the first call returns the link; later calls resolve to `null`.

Call `getInitialURL()` once, as early as possible, and before you subscribe to `'url'` events. If you subscribe first and call `getInitialURL()` later, a link that arrives in between is delivered by both, and your app handles it twice. Do not defer the call until a splash screen or sign-in has finished. Read the URL right away and keep it until your app is ready to act on it.

```tsx
import { useEffect } from 'react';
import { Linking } from 'react-native';

function handleLink(url: string) {
  // navigate, or store the URL until the app is ready
}

export function App() {
  useEffect(() => {
    // Read the initial URL first, then subscribe, in the same effect.
    Linking.getInitialURL().then((url) => {
      if (url) {
        handleLink(url);
      }
    });
    const subscription = Linking.addEventListener('url', ({ url }) => handleLink(url));
    return () => subscription.remove();
  }, []);

  // ...
}
```

React Navigation's `linking` prop already follows this order, so it needs no extra setup.

#### AppDelegate and the React Native factory
The library starts React Native itself: it owns the app's single `RCTReactNativeFactory`, mounts your main component in the phone window from `WindowApplicationSceneDelegate`, and creates the CarPlay root views from the same React instance, whichever scene connects first. Your `AppDelegate` contains no React Native code:

```swift
import UIKit

@main
class AppDelegate: UIResponder, UIApplicationDelegate {
  /// set to the phone window by the library, for libraries reading UIApplication.shared.delegate?.window
  var window: UIWindow?

  func application(
    _ application: UIApplication,
    didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
  ) -> Bool {
    true
  }
}
```

Expo apps keep their `ExpoAppDelegate` subclass and its `var window: UIWindow?`, but drop the factory, `reactNativeDelegate`, `reactNativeFactory`, the `ExpoReactNativeFactoryProvider` conformance and `getRootViewForAutoplay`. The library assigns the phone window to `window` if your `AppDelegate` declares it, the way Expo's own scene delegate does, because expo-system-ui, expo-screen-orientation and expo-updates read it. Keep it in bare apps as well: without it, libraries reading `UIApplication.shared.delegate?.window` get `nil`.

Do **not** add the `SceneDelegate.swift` that the React Native 0.88 template generates. The phone scene must be the library's `WindowApplicationSceneDelegate` (see *Scene delegates*), otherwise the phone and CarPlay run in two separate React Native instances.

Everything else is configured in `Info.plist`, all keys are optional:

| Key | Default | Purpose |
| --- | --- | --- |
| `AutoPlayMainModuleName` | `main` | Name of the phone root component. Must match `AppRegistry.registerComponent` in JS and `getMainComponentName()` in your Android `MainActivity`. Expo always registers `main`. |
| `AutoPlayReactNativeDelegateClass` | the library's delegate | Your own `RCTDefaultReactNativeFactoryDelegate` (or `ExpoReactNativeFactoryDelegate`) subclass, e.g. for `expo-updates` or a custom `bundleURL()`. Swift classes need the module prefix: `$(PRODUCT_MODULE_NAME).ReactNativeDelegate`. |
| `AutoPlayReactNativeFactoryClass` | Expo's factory when Expo is installed, otherwise `RCTReactNativeFactory` | Only needed if the factory class cannot be detected. Must be an `RCTReactNativeFactory` subclass. |

The default delegate behaves like the React Native template: it loads `index` from Metro in debug builds and `main.jsbundle` in release builds. Expo apps **must** name their delegate: Expo's factory crashes on launch unless the delegate is an `ExpoReactNativeFactoryDelegate`, and Expo's Metro entry point differs:

```swift
// ReactNativeDelegate.swift, moved out of the AppDelegate unchanged
import Expo
import React

class ReactNativeDelegate: ExpoReactNativeFactoryDelegate {
  override func bundleURL() -> URL? {
#if DEBUG
    RCTBundleURLProvider.sharedSettings().jsBundleURL(forBundleRoot: ".expo/.virtual-metro-entry")
#else
    Bundle.main.url(forResource: "main", withExtension: "jsbundle")
#endif
  }
}
```

```xml
<key>AutoPlayReactNativeDelegateClass</key>
<string>$(PRODUCT_MODULE_NAME).ReactNativeDelegate</string>
```

The delegate is created by the library with `init()`, and `dependencyProvider` is set to the app's generated `RCTAppDependencyProvider` unless your delegate sets one itself.

#### Native backdrop under the CarPlay React content
To render a native view **under** the React content of a CarPlay surface, e.g. a native map SDK view with your React tree drawn on top as an overlay, implement this optional method on your factory delegate (see above, so the delegate has to be named in `Info.plist`):

```swift
class ReactNativeDelegate: RCTDefaultReactNativeFactoryDelegate {
  /// display is "root", "dashboard" or "cluster", moduleName is the surface's module name
  /// (the cluster id for clusters). Return nil to render the React content only.
  @objc func autoPlayNativeBackdrop(for display: String, moduleName: String) -> UIView? {
    guard display == "root" else { return nil }
    return MyNativeMapView()
  }
}
```

It is called each time the React root view of a surface is created. The returned view fills the surface underneath the React root view, which is made transparent so the backdrop shows wherever your React tree does not draw. The view is removed with the surface's window, so tear down anything it owns in `didMoveToWindow` when `window` becomes `nil`. The view follows the car's light and dark mode through its trait collection. This is the iOS counterpart of the Android `NativeBackdrop` (see *Native backdrop under the MapTemplate surface*).

#### Migrating from `getRootViewForAutoplay` (library 0.10 and React Native < 0.88)
1. Update React Native to 0.88 or newer.
2. Remove the React Native factory and its delegate property, the `startReactNative` call and `getRootViewForAutoplay` from your `AppDelegate`, so it looks like the one above. Keep `var window: UIWindow?`: the library doesn't need it, but assigns the phone window to it for other libraries that read `UIApplication.shared.delegate?.window`.
3. If your `AppDelegate` used a custom delegate class, move it to its own file and name it in `AutoPlayReactNativeDelegateClass`. Expo apps always do this (see above).
4. If your main component is not registered as `main`, set `AutoPlayMainModuleName`.
5. If `getRootViewForAutoplay` returned a custom view hierarchy around the React root view, return only your native part from `autoPlayNativeBackdrop(for:moduleName:)` instead.

#### MapTemplate maneuver dark & light mode
It is recommended to attach a listener to MapTemplate.onAppearanceDidChange and send maneuver updates based on this to make sure the colors are applied properly.
Reason for this is that CarPlay does not allow for color updates on maneuvers shown on the screen. You need to send maneuvers with a new id to get them updated properly on the screen.
The color properties do not need to handle the mode change, best practice is to use ThemedColor whenever possible and set appropriate light and dark mode colors.
This is mainly required on CarPlay. Android Auto redraws on its own when the day/night state changes, but note that Android Auto 17.8 introduced white templates in day mode while older versions always show dark templates. The car's day/night state (`isDarkMode`) is the same on both, so it does not tell you which template color you are drawn on. Use the `'default'` color for icons that have to stay readable in both cases, see **Icon colors and Android Auto light templates**.

#### CPListTemplate day/night header

**Known CarPlay platform bug, not fixable in this library:** on `ListTemplate` (`CPListTemplate`) only, the entire header — title text and buttons alike — doesn't track live light/dark mode switches; each toggle flips it to the *opposite* of the actual current theme instead, until the template is popped and pushed again. Other templates work fine, this seems to be an iOS 26 issue only.

#### Dashboard buttons
In case you wanna open up your CarPlay app from one of the CarPlay dashboard buttons set `launchHeadUnitScene` on the button and add this to your Info.plist. Make sure to apply your "Bundle Identifier" instead of the example one.
```xml
<key>CFBundleURLTypes</key>
<array>
	<dict>
		<key>CFBundleTypeRole</key>
		<string>Editor</string>
		<key>CFBundleURLSchemes</key>
		<array>
			<string>at.g4rb4g3.autoplay.example</string>
		</array>
	</dict>
</array>
```

### Android Auto
No platform specific setup required - we got you covered with all the required stuff.

#### ProGuard
In case you have ProGuard enabled (`def enableProguardInReleaseBuilds = true` in `android/app/build.gradle`), add the following rule to `android/app/proguard-rules.pro`:

```
-keep class com.margelo.nitro.swe.iternio.reactnativeautoplay.** { *; }
```

#### Native backdrop under the MapTemplate surface
On Android the React content of a `MapTemplate` is rendered onto the car screen through a virtual display. Some native views cannot be hosted there as React Native views — Fragment-based map SDK wrappers, for example, are bound to the phone `Activity`. For those the library can place a host-provided native `View` **under** the React surface of a display: the Android counterpart of the iOS `autoPlayNativeBackdrop(for:moduleName:)` hook (see *Native backdrop under the CarPlay React content*). Your React tree then draws on top of it as an overlay. The factory is asked for the root display and for each cluster display, and may answer `null` for either.

```kotlin
interface NativeBackdrop {
    /** Added as the presentation root's FIRST child, match-parent. */
    val view: View

    /** The car's day/night changed (CarContext.isDarkMode) — redraw accordingly. */
    fun onColorSchemeChanged(dark: Boolean)

    /** Release everything; must be idempotent. */
    fun destroy()
}

/** Which car display is asking for a backdrop. */
enum class NativeBackdropDisplay { ROOT, CLUSTER }

object NativeBackdropRegistry {
    /** Return null to render that display without a backdrop. */
    @Volatile
    var factory: ((CarContext, NativeBackdropDisplay) -> NativeBackdrop?)? = null
}
```

Register the factory in your `Application.onCreate`, before the `CarAppService` can start:

```kotlin
NativeBackdropRegistry.factory = { carContext, display ->
    when (display) {
        NativeBackdropDisplay.ROOT -> MyMapBackdrop(carContext)
        NativeBackdropDisplay.CLUSTER -> null   // or a second map view for the cluster
    }
}
```

Lifecycle contract:

-   The factory is consulted once per presentation of each display — i.e. again after every surface resize — and each backdrop is destroyed when its presentation is replaced or the renderer stops. A `destroy()` that throws is logged and does not interrupt teardown.
-   A factory that throws is logged and ignored; the React surface still renders.
-   The React surface view is transparent only while a backdrop is attached. Without a registered factory nothing changes: the surface stays opaque as before.
-   `onColorSchemeChanged(dark)` is forwarded from each session's `onCarConfigurationChanged` to that display's backdrop, so it can follow the car's day/night setting (car app quality guideline MR-1). It fires regardless of which template is currently on screen.

### Android Auto Customization
You can customize certain behaviors of the library on Android Auto by setting properties in your app's `android/gradle.properties` file.

-   **App Category**: Declare which Android Auto / Automotive app type the `CarAppService` advertises — the Android counterpart to choosing your CarPlay scene type in `Info.plist`.
    ```properties
    ReactNativeAutoPlay_androidAutoAppCategory=navigation
    ```
    Supported values are `navigation`, `poi`, `parking`, `charging`, `iot`, `messaging`, `calling`, and `weather` (see the [supported app categories](https://developer.android.com/training/cars)); each maps to `androidx.car.app.category.<UPPERCASE>`. An unrecognized value fails the build. The default `navigation` keeps the existing behavior. Any other value selects a lean manifest that declares the chosen category and omits the navigation-only permissions (`NAVIGATION_TEMPLATES`, `MAP_TEMPLATES`, `ACCESS_SURFACE`), the `FEATURE_CLUSTER` category, and the `NAVIGATE`/`geo` intent filters — a non-navigation, no-map template app needs none of these, and declaring them gets the app reviewed against the navigation-app bar on the Play Store.

    On Android Automotive, the app-focus helpers on `HybridAndroidAutomotive` (`requestAppFocus`, `registerAppFocusListener`, `getAppFocusState`) request/observe **navigation** focus specifically; they are meant for navigation apps and should not be used with a non-navigation category.

-   **Telemetry Update Interval**: Control how often telemetry data is updated.
    ```properties
    ReactNativeAutoPlay_androidTelemetryUpdateInterval=4000
    ```
    The value is in milliseconds. The default is `4000`.

-   **UI Scale Factor**: Apply a scaling factor to the React Native UI rendered on the car screen. This does not affect the templates.
    ```properties
    ReactNativeAutoPlay_androidAutoScaleFactor=1.5f
    ```
    The default value is `1.5`.

-   **Cluster Splash Screen**: Customize the splash screen shown on the instrument cluster.
    ```properties
    # Delay in milliseconds after the root component is rendered before the splash screen hides.
    ReactNativeAutoPlay_clusterSplashDelayMs=1000
    # Duration of the splash screen fade out animation in milliseconds.
    ReactNativeAutoPlay_clusterSplashDurationMs=500
    ```
    The default values are `1000` for the delay and `500` for the duration.

#### Notification channel name
The navigation notification channel is listed as **Android Auto Navigation** in the system notification settings. To rename or localize it, define the same string resource in your app (e.g. `android/app/src/main/res/values/strings.xml`, plus `values-<lang>/strings.xml` for translations):

```xml
<resources>
    <string name="AutoPlayNotificationChannelName">Navigation</string>
</resources>
```

Renaming also applies to users who already have the channel: Android updates its name the next time the `CarAppService` starts.

### Android Automotive

This library also supports Android Automotive. To enable Android Automotive support, you need to configure a few properties in your Android project.

-   **`minSdkVersion`**: The minimum API level for Android Automotive is 29. You must set `minSdkVersion` to at least `29`. For Android Auto, the minimum is `24`.

-   **`isAutomotiveApp` flag**: You need to inform the library if this is an Automotive app by setting the `isAutomotiveApp` property to `true`. For Android Auto, it should be `false`.

You can set these properties directly in your `android/gradle.properties` file. **Note the
`ReactNativeAutoPlay_` prefix** — the library reads `rootProject.ext.<name>` first and falls
back to the prefixed project property, so an unprefixed `isAutomotiveApp=true` in
`gradle.properties` is silently ignored and you get an Android Auto build instead:

```properties
# For Android Automotive
ReactNativeAutoPlay_minSdkVersion=29
ReactNativeAutoPlay_isAutomotiveApp=true
```

If your app's `android/build.gradle` already defines `ext.minSdkVersion` (the React Native
template does), that `rootProject.ext` value wins over the property above — raise it there
instead.

Alternatively, if you need to support different build variants (e.g., for both Android Auto and Android Automotive from the same codebase), using `react-native-config` is the recommended approach.

1.  Install `react-native-config`:
    ```bash
    yarn add react-native-config
    ```

2.  Create different `.env` files for your variants. Create a default `.env` for Android Auto:
    ```
    # .env (for Android Auto)
    isAutomotiveApp=false
    minSdkVersion=24
    ```
    And an `.env.automotive` for Android Automotive:
    ```
    # .env.automotive
    minSdkVersion=29
    isAutomotiveApp=true
    ```

3.  In your `android/app/build.gradle`, apply the configuration from `react-native-config` based on your build flavors.
    ```groovy
    // android/app/build.gradle

    project.ext.envConfigFiles = [
        automotive: ".env.automotive",
        // other flavors...
    ]
    apply from: project(':react-native-config').projectDir.getPath() + "/dotenv.gradle"

    if (project.ext.has("env")) {
        rootProject.ext.minSdkVersion = project.ext.env.minSdkVersion
        rootProject.ext.isAutomotiveApp = project.ext.env.isAutomotiveApp
    }
    ```
Adjust to the build variants your app provides. Check the example app for details.

This approach allows you to dynamically set the required flags based on your build variant, which is demonstrated in the example app.

#### App launch on Android Automotive

Android Automotive requires you to remove your app activity since it invokes the libraries Android Auto service in a different way. Not doing so will bring up 2 app icons on the Android Automotive launcher.
To get rid of your default activity, do an automotive specific build variant and add this AndroidManifest.xml for that variant.
```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <application>
        <activity
            android:name=".MainActivity"
            tools:node="remove" /> <!-- remove main activity -->
    </application>

</manifest>
```
For details check the example app and its build variants.

#### Non-template Automotive app ####

The library can also be used for Android Automotive apps that do not make use of templates. In case you do a navigation app HybridAndroidAutomotive provides methods to monitor and request the app focus to let the system know your app is taking over the navigation focus.
Do not use app focus related functions on template applications as it fights with the navigation manager used on the map template.

#### A Note on Android Studio

When using build variants, Android Studio may not be aware of the selected variant during a Gradle sync. This can cause the IDE to show the incorrect implementation of native classes like `AndroidTelemetryObserver` (e.g., it might show the Android Auto version instead of the Automotive version).

To work around this and allow for debugging or enhancing the Android Automotive-specific implementation, you can temporarily set the automotive flags in your `gradle.properties` file or your default `.env` file before running a Gradle sync.

## Icons
The library does **not** bundle any icon font — the consuming app must provide one.

### Setup

1. Add a `.ttf` font file to your native projects:
   - **iOS** — add `<name>.ttf` to your app bundle (no `UIAppFonts` entry needed — the library registers it via CoreText automatically).
   - **Android** — place `<name>.ttf` in `res/font/`.

   For cross-platform compatibility use **lowercase names with underscores only** (e.g. `material_symbols`).

**or**

1. use expo-font
    ```js
    [
      'expo-font',
      {
        android: {
          fonts: [
            {
              fontFamily: 'MaterialSymbols',
              fontDefinitions: [
                {
                  path: './assets/fonts/material_symbols.ttf',
                  weight: 800,
                },
              ],
            },
          ],
        },
        ios: ['./assets/fonts/material_symbols.ttf'],
      },
    ],
    ```
    For cross-platform compatibility use **lowercase names with underscores only** (e.g. `material_symbols`).

2. Register the font and an optional glyph map at startup:

   ```ts
   import { setIconFont } from '@iternio/react-native-auto-play';
   import { glyphMap } from './assets/Glyphmap';

   setIconFont('material_symbols', glyphMap);
   ```

3. Use glyph images by name or code point:

   ```ts
   { type: 'glyph', name: 'directions_car' }
   { type: 'glyph', codepoint: 0xe531 }
   ```

Glyphs can be drawn on a colored background with `backgroundColor`. `backgroundShape` sets its shape, `'circle'` or `'roundedRect'`. A `'roundedRect'` requires `backgroundCornerRadius`, its corner radius in dp (Android) / pt (iOS), capped at half the image size; a `'circle'` does not take one:

```ts
{ type: 'glyph', name: 'warning', backgroundColor: 'red', backgroundShape: 'circle' }
{ type: 'glyph', name: 'warning', backgroundColor: 'red', backgroundShape: 'roundedRect', backgroundCornerRadius: 6 }
```

Without `backgroundShape` each platform keeps its previous look: a circle on CarPlay and a rounded rect with a fixed 8px corner radius on Android Auto. Set it explicitly to get the same shape on both.

`setIconFont` must be called once before the first glyph is used (subsequent calls are ignored). If no font is registered, the library throws an error when a glyph image is rendered.

### Type-safe glyph names

To get autocompletion and type checking for glyph names, create a declaration file in your app (e.g. `autoplay-glyphs.d.ts`):

```ts
import type { GlyphName } from './assets/Glyphmap';

declare module '@iternio/react-native-auto-play' {
  interface AutoPlayGlyphMap extends Record<GlyphName, number> {}
}
```

Without this augmentation, `name` accepts any `string`. With it, only keys from your glyph map are allowed and you get full autocompletion.

The example app uses [Material Symbols](https://fonts.google.com/icons). See `apps/example/assets/symbolFont/` for the glyph map generation script.

It is also possible to use custom bundled images (e.g. PNG, WEBP or Vector Drawables). Make sure to add them to your native projects.
- iOS: Add to your `Images.xcassets`
- Android: Add to `res/drawable`

### Remote images

**Prefer glyphs and bundled assets over remote images.** Templates are built natively in one go, so an uncached remote image is downloaded while the template is built:

- Each uncached remote image waits for its download for up to `timeoutMs` (default 500 ms). Images are loaded one after another, so a template with several uncached remote images can take several times that to show up or update.
- Template updates are applied in order, so every update queued after a slow one waits too. On Android this includes navigation updates such as `updateManeuvers`, and since those rebuild the `MapTemplate`, remote images on its map buttons and header actions are loaded again on every navigation update until they are cached.
- A download that times out or fails is not cached and is retried on the next build, so on a slow connection every update waits again. An image that arrives after the timeout is not shown; the template shows a placeholder icon instead.
- Successfully loaded images are downscaled (on iOS to the size CarPlay draws them at; on Android to 224 dp as [recommended for large images](https://developer.android.com/reference/androidx/car/app/model/Row#IMAGE_TYPE_LARGE())) and kept in an in-memory cache (8 MB), so the cost only applies the first time. Serve images close to that size; a full-size photo is downloaded completely just to be scaled down.

If you need remote images, use them for content that is only known at runtime (e.g. logos in search results), keep their number per template low, and lower `timeoutMs` where a placeholder is acceptable.

#### Placeholders

Give a remote image a `placeholder` (a glyph or a bundled asset, any `LocalAutoImage`) and none of the above applies: the template is built right away with the placeholder, the image downloads in the background, and the template is redrawn once it arrives. Glyph placeholders are drawn larger than icons so they stay sharp in large grid items; an asset is drawn at its own size, e.g. a blurred photo shown in place of the real one.

```ts
{
  type: 'remote',
  uri: 'https://example.com/charger.jpg',
  placeholder: { type: 'glyph', name: 'photo', color: 'default' },
}
```

-   `timeoutMs` then limits the background download (default 10 s). When it times out or fails, the placeholder stays and the download is not retried for 30 s, so redraws don't hammer a broken URL.
-   Only the templates that showed the placeholder are redrawn, and only while they are still on screen. A template popped in the meantime is skipped; the image is cached for the next time it is shown. Downloads finishing close together are drawn in one redraw. A finished image is not downloaded again for 10 s, so if the cache drops it before the redraw (many large images), the placeholder stays instead of the template reloading in a loop.
-   This works for every image drawn while a template is built, which happens when it is pushed or updated, including header actions and map buttons.
-   Images drawn outside of a template build have nothing to redraw, so they don't accept remote images at all (`LocalAutoImage`, or `WithoutRemoteImages<…>` for whole configs): navigation alerts, CarPlay dashboard buttons, the cluster's attributed descriptions, the trip selector's map buttons and the CarPlay options panel. Maneuver images never accepted remote images.
-   One exception on CarPlay: when a template shows as a map panel (iOS 27+), its header actions and map buttons are applied as the panel appears, outside of a build. A remote image there waits for its download like one without a placeholder, always for the default 500 ms since `timeoutMs` is meant for the background download, and shows the placeholder if that fails.

#### Images created or downloaded by your app

Where only `LocalAutoImage` is accepted, e.g. in a navigation alert, an image your app creates or downloads can still be shown as an `asset` image with a `file://` or `data:` URI. Create the alert (or set the buttons) once the image is ready.

A local file, e.g. a download saved with a file system library:

```ts
mapTemplate.showAlert({
  // ...
  image: { type: 'asset', image: { uri: 'file:///path/to/image.png', scale: 3 } },
});
```

Without a file system library, a download can be passed as a `data:` URI instead:

```ts
async function fetchAsDataUri(uri: string): Promise<string> {
  const response = await fetch(uri);
  const blob = await response.blob();

  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onloadend = () => resolve(reader.result as string);
    reader.onerror = reject;
    reader.readAsDataURL(blob);
  });
}

const image = { type: 'asset', image: { uri: await fetchAsDataUri('https://example.com/charger.jpg') } };
```

-   **Set `scale` on iOS** to the scale the image was made for, e.g. `3` for an image sized for a 3x screen. Without it iOS uses the image at one pixel per point, so such an image comes out three times too big wherever CarPlay doesn't resize it. Android ignores it.
-   **Keep the file** as long as a template uses it. iOS doesn't cache asset images and reads the file again on every update that contains it (e.g. on a light/dark switch), Android when it drops out of its cache. A file deleted in the meantime makes the image disappear.
-   **Use a new file name for new content.** Android caches asset images by URI, so writing a new image to the same path keeps showing the old one there.
-   **Prefer files over `data:` URIs.** A `data:` URI sends the whole image to native as a string every time it is set, and iOS decodes it again on every update that contains it, so keep those images small.

### Icon colors and Android Auto light templates

Starting with **Android Auto 17.8** the host can show white (light) templates in day mode. Older versions (e.g. 17.6) always use dark templates, even in day mode. Both report the same car app API level, so an app cannot tell them apart, and a fixed icon color that is readable on one (white on dark) can be invisible on the other (white on white).

Use the color `'default'` for every monochrome icon that has to stay readable in both cases:

```ts
{ type: 'glyph', name: 'search', color: 'default' }
{ type: 'asset', image: require('./icon.png'), color: 'default' }
{ type: 'remote', uri: 'https://example.com/icon.png', color: 'default' }
```

-   **Android Auto**: the host tints the icon with its own default icon color for the template it is currently showing, so it follows dark and light templates on every Android Auto version.
-   **CarPlay**: `'default'` resolves to black in light mode and white in dark mode, so it is safe to use on iOS and does not change anything there.
-   **Glyphs** use `'default'` automatically when no `color` is set. Exception on Android Auto: a glyph with a non-transparent `backgroundColor` is not tinted, since the tint would recolor the background as well. It keeps the plain white (dark mode) / black (light mode) glyph color, so set `color` explicitly if that does not contrast with your background.
-   **Asset and remote images** are not tinted unless you set a `color`, so colorful images such as a logo keep their original colors. Only pass `'default'` for monochrome icons.
-   Any other color (a string or a `ThemedColor`) is applied as specified. Only use those where the color works on both dark and light templates, e.g. a colored icon.
-   Known limitation: the host may not apply the tint to header action icons on Android Auto 17.8. That is an issue in Android Auto itself, not something the library can work around.

## Usage

### 1. Register the AutoPlay Components

You need to register your AutoPlay components in your app's entry file (e.g., `index.js`). Import `@iternio/react-native-auto-play/installTimers` — a side-effect-only module that replaces the global `setTimeout`/`setInterval`/`requestAnimationFrame` (and their `clear*`/`cancel*` counterparts) with versions that keep running while CarPlay/Android Auto is actively driving the car screen, even if the phone itself is backgrounded or its screen is locked. React Native's own timers throttle or pause in that state regardless of whether the app process is actually still alive, which would otherwise stall ETA updates and telemetry polling. It must run before any other module has a chance to capture a reference to the original globals, which means it must be your entry file's **first import** — ES import declarations are hoisted and evaluated in source order, so it needs to come before everything else, including `react-native` itself:

```javascript
// index.js
import '@iternio/react-native-auto-play/installTimers';
import { AppRegistry } from 'react-native';
import App from './src/App';
import registerAutoPlay from './src/AutoPlay'; // Your AutoPlay setup

// must match AutoPlayMainModuleName on iOS (default `main`) and getMainComponentName() on Android
AppRegistry.registerComponent('main', () => App);
registerAutoPlay();
```

The React Native template registers the `app.json` name instead. Either register `main` as above and return `"main"` from `getMainComponentName()` in your Android `MainActivity`, or keep your name and set it as `AutoPlayMainModuleName` in your `Info.plist` (see *AppDelegate and the React Native factory*).

### 2. Create the AutoPlay Experience

Create a file (e.g., `src/AutoPlay.js`) to define your automotive UI. This is where you will configure your templates and the React components they will render.

```tsx
// src/AutoPlay.tsx
import {
  AutoPlayCluster,
  CarPlayDashboard,
  HybridAutoPlay,
  MapTemplate,
  useMapTemplate,
} from '@iternio/react-native-auto-play';
import React, { useEffect } from 'react';
import { Platform, Text, View } from 'react-native';

// A simple component that can be reused across different screens
const MyCarScreen = ({ title }: { title: string }) => (
  <View style={{ flex: 1, alignItems: 'center', justifyContent: 'center' }}>
    <Text style={{ color: 'white', fontSize: 24 }}>{title}</Text>
  </View>
);

// The React component to be rendered inside the MapTemplate
const MapScreen = () => {
  const mapTemplate = useMapTemplate();

  useEffect(() => {
    // Show an alert on the car screen when the component mounts
    mapTemplate?.showAlert({
      id: 'welcome-alert',
      title: { text: 'Welcome!' },
      subtitle: { text: 'Your app is now running on the car screen.' },
      durationMs: 5000,
      priority: 'low',
    });
  }, [mapTemplate]);

  return <MyCarScreen title="Hello, Map!" />;
};

const registerAutoPlay = () => {
  const onConnect = () => {
    // When a car is connected, create a MapTemplate and set it as the root
    const rootTemplate = new MapTemplate({
      component: MapScreen, // Render our map component
      headerActions: {
        android: [
          {
            type: 'image',
            image: { name: 'search', type: 'glyph' },
            onPress: () => console.log('Search pressed'),
          },
          {
            type: 'image',
            image: { name: 'cog', type: 'glyph' },
            onPress: () => console.log('Settings pressed'),
          },
        ],
        ios: {
          leadingNavigationBarButtons: [
            {
              type: 'image',
              image: { name: 'search', type: 'glyph' },
              onPress: () => console.log('Search pressed'),
            },
          ],
          trailingNavigationBarButtons: [
            {
              type: 'image',
              image: { name: 'cog', type: 'glyph' },
              onPress: () => console.log('Settings pressed'),
            },
          ],
        },
      },
    });

    rootTemplate.setRootTemplate();
  };

  // Register components for the Dashboard and Cluster
  if (Platform.OS === 'ios') {
    CarPlayDashboard.setComponent(() => <MyCarScreen title="Hello, Dashboard!" />);
  }
  AutoPlayCluster.setComponent(() => <MyCarScreen title="Hello, Cluster!" />);


  // Add listeners for car connection and disconnection events
  HybridAutoPlay.addListener('didConnect', onConnect);
  HybridAutoPlay.addListener('didDisconnect', () => {
    console.log('Car disconnected');
  });
};
export default registerAutoPlay;
```

Set the root template from a `didConnect` listener rather than once at startup. A listener registered while a car is already connected is called right away, so this covers the app starting before or after the car connects, every reconnect, and a JS reload while connected: the reload discards the rendered car screen, and the re-registered listener sets the root template again.

Templates belong to the session they were shown in, and a disconnect frees them. If your `didConnect` listener awaits anything before building templates, check that its session is still the current one afterwards. On iOS, an app launched from CarPlay only is suspended when CarPlay disconnects, so a pending `await` resumes only when CarPlay reconnects or the app is opened on the phone, by then in a different session or none at all:

```ts
HybridAutoPlay.addListener('didConnect', async (sessionId) => {
  const isCurrentSession = () => HybridAutoPlay.getCurrentSessionId() === sessionId;

  // any async work, e.g. loading translations, settings or data from the network
  await somethingAsync();

  // re-check after every await, before calling any template method
  if (!isCurrentSession()) {
    return;
  }

  new MapTemplate({ ... }).setRootTemplate();
});
```

A template from a session that has ended rejects with an error that `ErrorUtil.isTemplateNotFoundError(error)` detects.

## API Reference

### Main Object

-   `HybridAutoPlay`: The primary interface for interacting with the native module, handling connection status and events.

### Core Types

#### AutoText
Most text props accept `AutoText` so you can localize and provide variants. You can pass either a string or an object with `text`/`variants` as used throughout the example app.

#### AutoImage
Images are provided as `AutoImage` objects with a `type` and `name`. The built-in icon set is Material Symbols (see **Icons**). You can also use bundled images from your native project.

#### RootComponentInitialProps
All root components rendered by templates/scenes receive `RootComponentInitialProps`:

-   `id`: Module identifier (e.g. `AutoPlayRoot`, `CarPlayDashboard`, or a cluster UUID).
-   `rootTag`: React Native root tag.
-   `colorScheme`: `'light' | 'dark'` initial color scheme (listen to `onAppearanceDidChange` on `MapTemplate` for updates). On Android Auto this is the car's day/night state and does not tell you whether the templates are dark or white (17.8+ can show white templates in day mode, older versions never do).
-   `window`: `{ width, height, scale }`.

### Template Configs (Props)

Below is a concise overview of the most important props per template. Optional props are marked as **optional**. Required props are marked as **required**.

#### MapTemplateConfig

| Prop | Type | Required | Notes |
| --- | --- | --- | --- |
| `component` | `React.ComponentType<RootComponentInitialProps>` | ✅ | React component to render on the map surface. |
| `onStopNavigation` | `(template: MapTemplate) => void` | ✅ | Called when navigation is stopped by the system. Not called when the car disconnects — listen for `didDisconnect` instead. |
| `headerActions` | `MapHeaderActions<MapTemplate>` | ❌ | Top action strip. See **Header Actions** below. |
| `mapButtons` | `MapButtons<MapTemplate>` | ❌ | 1–4 map buttons shown on the map. To get working gestures on the MapTemplate running on Android Auto you have to add a `MapPanButton`. While a template with `mapConfig` is shown, it needs its own pan button in `mapConfig.mapButtons` (or `mapConfig.keepRootMapButtons: true` to show this template's buttons); the gestures then still go to this MapTemplate's `onDidPan`/`onClick`/zoom callbacks. |
| `visibleTravelEstimate` | `'first'` `'last'` | ❌ | Which travel estimate to display. |
| `hideControls` | `'all'` `'header'` `'none'` | ❌ | Which map controls auto-hide when the map is idle. Default `'all'`. See **Map control visibility** below. |
| `optionsPanel` | `OptionsPanelConfig<MapTemplate>` | ❌ | **iOS 27+ only, no-op on Android.** Panel shown when tapping the ellipsis button next to the travel estimates during active navigation. See **Options Panel** below. |
| `onDidPan` / `onDidUpdateZoomGestureWithCenter` | callbacks | ❌ | Map gesture events. |
| `onAppearanceDidChange` | `(colorScheme) => void` | ❌ | Listen for light/dark mode changes. |
| `onDidChangePanningInterface` | `(isPanningInterfaceVisible: boolean) => void` | ❌ | Called when the pan interface is shown or hidden, also while a template with `mapConfig` is shown on this map. |
| `onAutoDriveEnabled` | `(template) => void` | ⚠️ | Android-only auto drive callback. Make sure to take action when receiving this and simulate a drive to the set destination. [Check Android docs for details](https://developer.android.com/reference/androidx/car/app/navigation/NavigationManagerCallback#onAutoDriveEnabled()) |

#### ListTemplateConfig

| Prop | Type | Required | Notes |
| --- | --- | --- | --- |
| `title` | `AutoText` | ✅ | Header title. |
| `sections` | `Section<ListTemplate>` | ❌ | List sections/rows. Not providing anything here will result in a loading indicator on Android and an empty list on iOS. |
| `headerActions` | `HeaderActions<ListTemplate>` | ❌ | Header actions. See **Header Actions** below. |
| `mapConfig` | `MapConfig<ListTemplate>` | ❌ | Android map-with-content layout. `android.headerActions` sets its action strip. **iOS 27+**: renders as a `CPMapPanel` on the current root map template instead. `ios.showCloseButton` (default `false`) shows CarPlay's native close button on the panel, first panel in the stack only. `ios.primaryAction` (`TextButton`) and `ios.secondaryAction` (`ImageButton`, requires `primaryAction`) add buttons at the bottom of the panel. See **Map + Content** below. |

#### GridTemplateConfig

| Prop | Type | Required | Notes |
| --- | --- | --- | --- |
| `title` | `AutoText` | ✅ | Header title. |
| `buttons` | `GridButton<GridTemplate>[]` | ✅ | Grid items. Providing an empty array will result in a loading indicator on Android and an empty template on iOS. |
| `headerActions` | `HeaderActions<GridTemplate>` | ❌ | Header actions. See **Header Actions** below. |
| `imageSize` | `'unset'` `'large'` `'medium'` `'small'` | ❌ | **Android only**, requires Android Car API 8. Controls grid item image size; defaults to `unset` (platform default layout). Hosts below Car API 8 get the default layout. Ignored (with a `__DEV__` warning) when `mapConfig` is also set, since a sized grid on the map crashes Android Auto ([issue 572287914](https://issuetracker.google.com/issues/572287914)). |
| `mapConfig` | `MapConfig<GridTemplate>` | ❌ | Android map-with-content layout. `android.headerActions` sets its action strip. **iOS 27+**: renders as a `CPMapPanel` on the current root map template instead. `ios.showCloseButton` (default `false`) shows CarPlay's native close button on the panel, first panel in the stack only. `ios.primaryAction` (`TextButton`) and `ios.secondaryAction` (`ImageButton`, requires `primaryAction`) add buttons at the bottom of the panel. See **Map + Content** below. |

#### SectionedItemTemplateConfig

List and grid sections mixed in one template. A section is one of:

-   `{ type: 'default', title, items }` with `default`, `toggle` and `text` rows, like `ListTemplate`.
-   `{ type: 'grid', title, buttons, imageSize? }` with `GridButton`s, like `GridTemplate`. `imageSize: 'large'` (default `'small'`) draws the images larger, for photos: large grid items on Android (`GridSection.ITEM_SIZE_LARGE`; where the buttons fall back to rows, below Car API 8 or with `mapConfig` and several sections, large row images via `Row.IMAGE_TYPE_LARGE`; a single grid section with `mapConfig` is a `GridTemplate` and stays unchanged) and photo tiles on iOS, see the table below.

**Radio sections are not supported.** Android Auto accepts a radio group in a `SectionedItemTemplate` (`RowSection.setAsSelectionGroup`, Car API 8+) and reports taps, but shows no selection state: no radio buttons, no highlight (tested on Android Auto 17.7 with `androidx.car.app` 1.8.0-rc01 and 1.9.0-alpha03, [issue 572978190](https://issuetracker.google.com/issues/572978190)). Hosts below Car API 8 can't show a radio group next to other sections at all. For a selection, use a `ListTemplate` with a radio section, which works on both platforms.

| Prop | Type | Required | Notes |
| --- | --- | --- | --- |
| `title` | `AutoText` | ✅ | Header title. |
| `sections` | `SectionedItemSection<SectionedItemTemplate>[]` | ❌ | Sections in display order. Sections without items or buttons are not shown. Not providing anything here, or only empty sections, will result in a loading indicator on Android and an empty list on iOS. Update them with `updateSections()`. |
| `headerActions` | `HeaderActions<SectionedItemTemplate>` | ❌ | Header actions. See **Header Actions** below. |
| `mapConfig` | `MapConfig<SectionedItemTemplate>` | ❌ | Android map-with-content layout. `android.headerActions` sets its action strip. **iOS 27+**: renders as a `CPMapPanel` on the current root map template instead. `ios.showCloseButton` (default `false`) shows CarPlay's native close button on the panel, first panel in the stack only. `ios.primaryAction` (`TextButton`) and `ios.secondaryAction` (`ImageButton`, requires `primaryAction`) add buttons at the bottom of the panel. See **Map + Content** below. |

How each platform renders it:

| | List section | Grid section |
| --- | --- | --- |
| **Android, Car API 8+** | `RowSection` of a `SectionedItemTemplate` | `GridSection` |
| **Android, below Car API 8** | sectioned `ListTemplate` | one row per button |
| **Android, `mapConfig` set** | sectioned `ListTemplate` in a `MapWithContentTemplate` | exactly one grid section and nothing else: a `GridTemplate` in a `MapWithContentTemplate`, without the section title. Otherwise **no grid**: the buttons are rendered as list rows, one row per button. A `SectionedItemTemplate` on the map crashes Android Auto at runtime ([issue 572287914](https://issuetracker.google.com/issues/572287914)), so the library uses a `GridTemplate` or `ListTemplate` instead. |
| **iOS, panel** (`mapConfig` set, iOS 27+) | list items of a `CPMapPanel` section | grid buttons of a `CPMapPanel` section |
| **iOS 26+** | `CPListTemplate` section | one `CPListImageRowItem` with image grid elements, wrapping onto multiple lines |
| **iOS 26+, `imageSize: 'large'`** | `CPListTemplate` section | one `CPListImageRowItem` with row elements (photo tiles with the title below), wrapping onto multiple lines. Below iOS 26 and on panels it is drawn like any other grid section. |
| **iOS below 26** | `CPListTemplate` section | one `CPListImageRowItem`, at most `CPMaximumNumberOfGridImages` buttons in a single line, the rest are dropped. Titles below the images need iOS 17.4+. Below iOS 26 CarPlay shows a chevron on this row that does nothing when tapped and can't be hidden, iOS 26+ shows none. |

In the `CPListTemplate`, a grid section's `title` is shown as the section header, the same as for list sections. An empty `title` (`''`) shows an empty header line on CarPlay and on Android hosts below Car API 8.

#### SearchTemplateConfig

| Prop | Type | Required | Notes |
| --- | --- | --- | --- |
| `title` | `AutoText` | ✅ | Header title. |
| `results` | `SearchSection<SearchTemplate>` | ❌ | Initial results. |
| `headerActions` | `HeaderActions<SearchTemplate>` | ❌ | Header actions. See **Header Actions** below. |
| `searchHint` | `string` | ❌ | Android-only placeholder. |
| `initialSearchText` | `string` | ❌ | Android-only initial value. |
| `onSearchTextChanged` | `(text) => void` | ✅ | Fired on text input changes. |
| `onSearchTextSubmitted` | `(text) => void` | ✅ | Fired on submit. |

#### InformationTemplateConfig

| Prop | Type | Required | Notes |
| --- | --- | --- | --- |
| `title` | `AutoText` | ✅ | Header title. |
| `items` | `InformationItems` | ❌ | 1–4 rows. |
| `actions` | platform-specific | ❌ | Up to 2 buttons on Android, up to 3 on iOS. **iOS 27+ with `mapConfig` set**: at most 1 `TextButton` plus 1 icon-only `ImageButton`, enforced at the type level. |
| `headerActions` | `HeaderActions<InformationTemplate>` | ❌ | Header actions. See **Header Actions** below. |
| `mapConfig` | `MapConfigWithoutActions<InformationTemplate>` | ❌ | Android map-with-content layout. `android.headerActions` sets its action strip. **iOS 27+**: renders as a `CPMapPanel` on the current root map template instead. `ios.showCloseButton` (default `false`) shows CarPlay's native close button on the panel, first panel in the stack only. See **Map + Content** below. |

#### MessageTemplateConfig

| Prop | Type | Required | Notes |
| --- | --- | --- | --- |
| `message` | `AutoText` | ✅ | Main message text. |
| `title` | `AutoText` | ❌ | Android header title. |
| `image` | `AutoImage` | ❌ | Android-only image above the message. |
| `actions` | platform-specific | ❌ | Up to 2 buttons on Android, up to 3 on iOS. **iOS 27+ with `mapConfig` set**: at most 1 `TextButton` plus 1 icon-only `ImageButton`, enforced at the type level. |
| `headerActions` | `HeaderActions<MessageTemplate>` | ❌ | Header actions. See **Header Actions** below. **iOS**: `ios` only takes effect once this renders as a `CPMapPanel` (`mapConfig` set, iOS 27+) — without `mapConfig` (or below iOS 27) this is a full-screen `CPAlertTemplate` with no nav bar, so `ios` is silently unused. |
| `mapConfig` | `MapConfigWithoutActions<MessageTemplate>` | ❌ | Android map-with-content layout. `android.headerActions` sets its action strip. **iOS 27+**: renders as a `CPMapPanel` on the current root map template instead, trading the usual full-screen modal alert for panel content. `ios.showCloseButton` (default `false`) shows CarPlay's native close button on the panel, first panel in the stack only. See **Map + Content** below. |

#### SignInTemplateConfig (Android-only)

| Prop | Type | Required | Notes |
| --- | --- | --- | --- |
| `signInMethod` | `SignInMethod` | ✅ | The sign-in method configuration. Can be QRSignIn, PinSignIn, InputSignIn, GoogleSignIn. |
| `title` | `string` | ❌ | Header title. |
| `additionalText` | `string` | ❌ | Additional descriptive text. |
| `instructions` | `string` | ❌ | Sign-in Instructions text. |
| `actions` | `ActionButton<SignInTemplate>[]` | ❌ | Up to 2 buttons. |
| `headerActions` | `SignInHeaderActions<SignInTemplate>` | ❌ | Header actions. See **Header Actions** below. |

**SignInMethod**

| Method | Type | Notes |
| --- | --- | --- |
| QR | `QrSignIn` | QR Code sign in |
| PIN | `PinSignIn` | PIN Code sign in (1–12 characters) |
| Input | `InputSignIn` | Text sign in, for example mail/username and password |
| Google | `GoogleSignIn` | Sign in with Google. Requires Google Play services 23.08 or newer — check `SignInTemplate.isGoogleSignInAvailable()` first. |

`GoogleSignIn` takes a `serverClientId` (your **Web** OAuth client ID), a `signInButtonText` and a `callback(error?, account?)`. On success the returned `GoogleSignInAccount` always carries both `idToken` and `serverAuthCode` (offline access, `openid` `profile` `email` scopes) for your backend. If the user cancels, or either the account picker or the authorization step fails, `callback` is called with an `error` and no account.

**Sign in with Google needs a recent Play services.** Constructing a `SignInTemplate` with `GoogleSignIn` throws `playServicesUnavailable` (and `updateTemplate` rejects with it) when Google Play services is missing or older than 23.08 (e.g. Android Automotive builds without GMS). Pick a different method up front instead:

```ts
const signInMethod: SignInMethod = SignInTemplate.isGoogleSignInAvailable()
  ? { method: SignInMethods.GOOGLE, serverClientId, signInButtonText: 'Sign in with Google', callback }
  : { method: SignInMethods.QR, url: loginUrl };
```

`isGoogleSignInAvailable()` always returns `false` on iOS.

For InputSignIn the keyboard and input fields can be configured with following properties:

**KeyboardType enum:** `DEFAULT`, `EMAIL`, `PHONE`, `NUMBER`

**TextInputType enum:** `PASSWORD`, `DEFAULT`


### Map control visibility

Both platforms hide the header actions and map buttons after the map has been idle for a while. `hideControls` on the `MapTemplate` controls that, the same way on both platforms:

| `hideControls` | Header actions | Map buttons |
| --- | --- | --- |
| `'all'` (default) | auto-hide | auto-hide |
| `'header'` | auto-hide | always visible |
| `'none'` | always visible | always visible |

```ts
const mapTemplate = new MapTemplate({ component: MapScreen, onStopNavigation, hideControls: 'header' });

// change it later, e.g. keep everything visible while navigating
mapTemplate.setHideControls('none');
```

- **Android:** applied with `Action.FLAG_IS_PERSISTENT` on every affected action, which requires Car API 5 — older hosts keep hiding all controls. A per-action `flags` value on a header action is kept and combined with it. The root's setting also applies to templates shown with `mapConfig` and to the trip selector's map buttons. Templates shown with `mapConfig` pick up a change right away, the trip selector the next time it updates. `Persistent` does not make a pan button appear on hosts that normally leave it out.
- **iOS:** maps to `CPMapTemplate.automaticallyHidesNavigationBar` / `hidesButtonsWithNavigationBar`. While a template with `mapConfig` is shown (iOS 27+) or the trip selector is open, all controls stay visible so the panel doesn't move under the user's finger; the setting is restored when it closes.

### Header Actions (Important)

On Android, header actions may be omitted, although this is not recommended. If `headerActions` is `undefined`, the system automatically renders the app icon in the header. Because Android Auto enforces monochrome icons, this can result in a poor-looking button.

**Use these rules to avoid crashes:**

1. **For List/Grid/Information/Search/Message/SignIn templates on Android**, always pass the structured object format (alignment is implicit via `startHeaderAction`/`endHeaderActions`):

```ts
const headerActions: HeaderActions<MyTemplate> = {
  android: {
    startHeaderAction: { type: 'back', onPress: (t) => HybridAutoPlay.popTemplate() },
    endHeaderActions: [
      { type: 'image', image: { name: 'help', type: 'glyph' }, onPress: () => {} },
    ],
  },
  ios: {
    backButton: { type: 'back', onPress: (t) => HybridAutoPlay.popTemplate() },
    trailingNavigationBarButtons: [
      { type: 'image', image: { name: 'close', type: 'glyph' }, onPress: () => {} },
    ],
  },
};
```

⚠️ **Do not pass a raw array of actions** to `headerActions` on Android for these templates. Arrays are only valid for **MapTemplate** header actions (see below). Passing an array for header-based templates results in actions without alignment and can crash on Android.

2. **For MapTemplate on Android**, you can use the array format (1–4 actions) for the action strip:

```ts
const mapHeaderActions: MapTemplateConfig['headerActions'] = {
  android: [
    { type: 'image', image: { name: 'list', type: 'glyph' }, onPress: () => {} },
    { type: 'image', image: { name: 'search', type: 'glyph' }, onPress: () => {} },
  ],
  ios: {
    leadingNavigationBarButtons: [
      { type: 'image', image: { name: 'list', type: 'glyph' }, onPress: () => {} },
    ],
  },
};
```

**Header action shapes (structured overview):**

| Platform | Property | Shape | Limits / Notes |
| --- | --- | --- | --- |
| Android (header templates) | `headerActions.android` | `{ startHeaderAction?, endHeaderActions? }` | `endHeaderActions`: 1–2 buttons, **use `image` buttons with `mapConfig`**: Android Auto drops `text` buttons there and strips the title from `textImage` buttons. `startHeaderAction` can only be `appIcon` or `back`. |
| Android (MapTemplate) | `headerActions.android` | `ActionButton[]` | 1–4 action strip buttons. |
| iOS | `headerActions.ios` | `{ backButton?, leadingNavigationBarButtons?, trailingNavigationBarButtons? }` | Each list supports 1–2 buttons. `backButton` optional (system back is added if omitted). |

### Actions & Button Types (Quick Reference)

-   **Android header actions** use `startHeaderAction` + `endHeaderActions`:
    - `startHeaderAction`: `AppButton | BackButton` only, Android Auto's `Header` rejects custom start actions (`ACTIONS_CONSTRAINTS_HEADER` allows no click listener)
    - `endHeaderActions`: 1–2 buttons. **With `mapConfig`, use `image` buttons**: Android Auto drops `text` buttons there and strips the title from `textImage` buttons
    - **If `headerActions` is omitted**: Android renders the **app icon** automatically.
-   **iOS header actions** use:
    - `backButton` (optional, otherwise iOS provides a default back action)
    - `leadingNavigationBarButtons` (1–2)
    - `trailingNavigationBarButtons` (1–2)
-   **MapTemplate map buttons**: 1–4 buttons, including the special `pan` button.

### Event & Listener APIs

This section lists the available listeners and lifecycle callbacks so you can wire up connection state, visibility, cluster settings, and system events.

#### HybridAutoPlay listeners

| API | Payload | Notes |
| --- | --- | --- |
| `HybridAutoPlay.addListener(event, cb)` | event: `'didConnect'` `'didDisconnect'`, `cb(sessionId)` | Connection changes for the head unit. `sessionId` is the session that connected or disconnected. |
| `HybridAutoPlay.getCurrentSessionId()` | returns `number \| undefined` | The connected head unit session, `undefined` while disconnected. A new id is assigned on every connect, see [Create the AutoPlay Experience](#2-create-the-autoplay-experience). |
| `HybridAutoPlay.getCarAppApiLevel()` | returns `number \| undefined` | Android only: the Car App API level negotiated with the connected host, `undefined` while disconnected and on iOS. Below level 7 a template with `mapConfig` shows full screen without the map; from level 8 the host's ETA panel has its own stop-navigation button. |
| `HybridAutoPlay.hasTouchScreen()` | returns `boolean \| undefined` | Android only: whether the connected head unit screen accepts touch (`Configuration.touchscreen` is finger or stylus), `false` on rotary/touchpad-only units, `undefined` while disconnected and on iOS, which cannot report it. |
| `HybridAutoPlay.addListenerRenderState(moduleName, cb)` | `cb(visibility: 'willAppear' \| 'didAppear' \| 'willDisappear' \| 'didDisappear')` | Use `AutoPlayModules.*` or a cluster UUID. |
| `HybridAndroidAutoNavigation?.addListenerNavigationIntent(cb)` | `cb(intent: NavigationIntent)` | Android-only. Destinations and searches the OS sends, e.g. "Hey Google, navigate to…", see [Navigation intents](#navigation-intents-android-only). For in-app recording use `startVoiceInput` instead. |
| `HybridAndroidAutoNavigation?.addListenerNavigationAction(cb)` | `cb(action: NavigationAction)` | Android-only. Commands without a destination, e.g. "mute navigation", see [Navigation actions](#navigation-actions-android-only). |
| `HybridAutoPlay.addSafeAreaInsetsListener(moduleName, cb)` | `cb(insets)` | Safe area inset changes for any module. |
| `HybridAutoPlay.addListenerCarLocation(cb)` | `cb(location: CarLocation)` | Android Auto only. The head unit's own GPS fix, see [Head unit location](#head-unit-location-android-auto-only). |

```ts
import { AutoPlayModules, HybridAutoPlay } from '@iternio/react-native-auto-play';

const cleanup = HybridAutoPlay.addListener('didConnect', () => {
  console.log('Head unit connected');
});

const removeVisibility = HybridAutoPlay.addListenerRenderState(
  AutoPlayModules.AutoPlayRoot,
  (state) => console.log('AutoPlayRoot state', state)
);
```

#### Template lifecycle callbacks

All templates accept these lifecycle callbacks in their config:

- `onWillAppear(animated?)`
- `onDidAppear(animated?)`
- `onWillDisappear(animated?)`
- `onDidDisappear(animated?)`
- `onPopped()` (not supported on all iOS templates, see notes in code)

```ts
const template = new ListTemplate({
  title: { text: 'Menu' },
  onWillAppear: () => console.log('will appear'),
  onPopped: () => console.log('popped forever'),
});
```

#### MapTemplate callbacks

Map-specific callbacks live on `MapTemplateConfig`:

- `onDidPan({ x, y })`
- `onDidUpdateZoomGestureWithCenter({ x, y }, scale)`
- `onClick({ x, y })` (Android)
- `onDoubleClick({ x, y })` (Android)
- `onAppearanceDidChange(colorScheme)`
- `onAutoDriveEnabled(template)` (Android)
- `onStopNavigation(template)` (**required**)

#### Navigation alerts

`mapTemplate.showAlert(alert)` shows an alert with a `primaryAction` and an optional
`secondaryAction`; `updateAlert` changes its title and subtitle and `dismissAlert` removes it.
`onDidDismiss(reason)` reports `timeout`, `user` (an action or the close button) or `system` (the app
dismissed it, another alert replaced it, or the host dropped it). On both platforms a pressed
action's `onPress` runs before `onDidDismiss` reports `user`.

Android Automotive drops an alert shown while the app is not on the screen: it is never drawn,
also not once the app is back, and `onDidDismiss` reports `system` right away.

Both platforms draw the countdown on the primary action, so make that the action that stands for
doing nothing, e.g. a Dismiss button. When the alert times out no action is pressed and
`onDidDismiss` reports `timeout`. Android Auto has been seen to report a timeout only as a press of
the primary action, though (17.8 on one phone): its `onPress` then runs and `onDidDismiss` reports
`user`.

A primary action with `style: 'cancel'` is drawn plain and the secondary action highlighted, as
CarPlay does with any `cancel` action. Otherwise Android Auto highlights nothing. As a best
practice, don't give both actions the same style.

**Android Auto drops navigation alerts while the app is minimized**, e.g. in the small
split-screen tile: the host only draws them while the app is full screen or in the large tile. Set
`shouldShowNotificationWhenBackgrounded: true` on an alert to have it posted as a notification
instead while it is active and the app is minimized, or not on the car screen at all because
another app is in full screen. The notification shows the title, subtitle
and image, no actions; tapping it swaps the app into the large tile, where the host draws the
alert again. It is removed when the alert is dismissed or times out, when the host shows the app
full size again, and when the session ends. An alert the user has already seen, because the host drew
it in full screen or in the large tile, is not posted again, e.g. after a tile swap; showing it
again with `showAlert` counts as a new alert. Use it for information that does not need an
answer, e.g. a faster route or a speed camera ahead.

-   The host does not report the minimized state, the library estimates it from the width of the
    map surface's stable area: below 600dp counts as minimized. In testing that area was, for
    example, 1090dp full screen, 670dp in the large tile and 386dp in the small tile on a 720p
    head unit, and 700dp full screen and 442dp in the split-screen tile on 480p; portrait screens
    keep the full width in split screen. The space the host's alert card takes is not counted.
-   It is a phone notification: the host app has to hold `POST_NOTIFICATIONS` on Android 13+
    (declare it and request it at runtime), nothing is posted without it. On the phone it goes
    to an `IMPORTANCE_MIN` channel, so it is listed silently there only; override the channel
    name with a string resource named `AutoPlayAlertNotificationChannelName`.
-   Distance and duration placeholders in the title and subtitle are formatted as plain text.
-   Ignored on Android Automotive, which drops such alerts instead, see above.

On CarPlay the flag is the answer to `mapTemplate(_:shouldShowNotificationFor:)`: with it set,
CarPlay shows the alert as a notification while the app is in the background, when and how it
decides. While the app is shown on the CarPlay Dashboard, CarPlay shows neither the alert nor the
notification, and CarPlay offers no API to change that.

#### AutoPlayCluster listeners (instrument cluster)

| API | Payload | Notes |
| --- | --- | --- |
| `AutoPlayCluster.addListenerColorScheme(cb)` | `(clusterId, colorScheme)` | iOS + Android. |
| `AutoPlayCluster.addListenerZoom(cb)` | `(clusterId, zoomEvent)` | iOS only. |
| `AutoPlayCluster.addListenerCompass(cb)` | `(clusterId, enabled)` | iOS only. |
| `AutoPlayCluster.addListenerSpeedLimit(cb)` | `(clusterId, enabled)` | iOS only. |

```ts
const removeCompass = AutoPlayCluster.addListenerCompass((clusterId, enabled) => {
  console.log('Cluster', clusterId, 'compass', enabled);
});
```

#### CarPlayDashboard listeners (iOS)

| API | Payload | Notes |
| --- | --- | --- |
| `CarPlayDashboard.addListener(event, cb)` | event: `'didConnect'` `'didDisconnect'` | Connection changes for the dashboard scene. |
| `CarPlayDashboard.addListenerRenderState(cb)` | `cb(visibility)` | Scene visibility changes. |
| `CarPlayDashboard.addListenerColorScheme(cb)` | `cb(colorScheme)` | Light/dark changes. |

### Localization
The library allows you to pass distances and durations and formats them according to the system defaults.
For iOS make sure to provide all supported app languages in Info.plist CFBundleLocalizations for this to work properly, missing languages will use CFBundleDevelopmentRegion as fallback which is **en** most of the time. This results in a mix up with the region which might result in **en**_AT instead of **de**_AT for example.

### Component Props

#### RootComponentInitialProps

Every component registered with a template (e.g., via `MapTemplate`'s `component` prop) or a scene (e.g., `CarPlayDashboard.setComponent`) receives `RootComponentInitialProps` as its props. This object contains important information about the environment where the component is being rendered.

-   `id`: A unique identifier for the screen. Can be `AutoPlayRoot` for the main screen, `CarPlayDashboard` for the dashboard, or a UUID for cluster displays.
-   `rootTag`: The React Native root tag for the view.
-   `colorScheme`: The initial color scheme (`'dark'` or `'light'`). Listen for changes with the `onAppearanceDidChange` event on the template.
-   `window`: An object containing the dimensions and scale of the screen:
    -   `width`: The width of the screen.
    -   `height`: The height of the screen.
    -   `scale`: The screen's scale factor.

**iOS Specific Properties:**

On iOS, the component registered with `AutoPlayCluster.setComponent` receives additional props in its `RootComponentInitialProps` that indicate user preferences for the cluster display. You can also listen for changes to these settings.

-   `compass: boolean`: Indicates if the compass display is enabled by the user. The initial value is passed as a prop.
-   `speedLimit: boolean`: Indicates if the speed limit display is enabled by the user. The initial value is passed as a prop.

You can listen for changes to these settings using listeners on the `AutoPlayCluster` object:

```tsx
// Listen for compass setting changes
const compassCleanup = AutoPlayCluster.addListenerCompass((clusterId, isEnabled) => {
  console.log(`Compass is now ${isEnabled ? 'enabled' : 'disabled'} for cluster ${clusterId}`);
});

// Listen for speed limit setting changes
const speedLimitCleanup = AutoPlayCluster.addListenerSpeedLimit((clusterId, isEnabled) => {
  console.log(`Speed limit is now ${isEnabled ? 'enabled' : 'disabled'} for cluster ${clusterId}`);
});

// Don't forget to clean up the listeners when your component unmounts
useEffect(() => {
  return () => {
    compassCleanup();
    speedLimitCleanup();
  };
}, []);
```


### Templates

| Template | Purpose | Notes |
| --- | --- | --- |
| `MapTemplate` | Navigation, map rendering | Use as root; supports map buttons & navigation APIs. |
| `ListTemplate` | Lists/menus | Supports sections, radio/toggle rows. Can render as a CarPlay map panel, see **Map + Content**. |
| `GridTemplate` | Action grid | Use `GridButton` items. Can render as a CarPlay map panel, see **Map + Content**. |
| `SectionedItemTemplate` | Mixed lists and grids | List and grid sections in one template. Can render as a CarPlay map panel, see **Map + Content**. |
| `SearchTemplate` | Search UI | Android-only search bar callbacks. |
| `InformationTemplate` | Info panels | Android uses PaneTemplate; iOS uses InformationTemplate. Can render as a CarPlay map panel, see **Map + Content**. |
| `MessageTemplate` | Modal messages | Always shown on top until popped (a true full-screen modal alert on iOS). Can render as a CarPlay map panel instead, see **Map + Content**. |

#### Item limits

Both platforms silently drop items beyond their limits. The library passes everything through and doesn't clip, so put the important entries first.

| Template | CarPlay | Android Auto |
| --- | --- | --- |
| `ListTemplate`, `SectionedItemTemplate` (full screen) | `CPListTemplate.maximumItemCount` / `maximumSectionCount`, set by the system and varying by car | host-defined list limit (`ConstraintManager`), varies by car and driving state |
| `GridTemplate` | `CPGridTemplateMaximumItems` buttons (8 per Apple's guidelines) | host-defined grid limit |
| `InformationTemplate` | 10 items, 3 actions | host-defined pane limit |
| Grid section of a `SectionedItemTemplate` below iOS 26 | `CPMaximumNumberOfGridImages` buttons in one line | host-defined grid limit |
| Any CarPlay panel (`mapConfig` on iOS 27+, `optionsPanel`) | 12 items across all sections. A list row counts as one, a `waypoint` row with `travelEstimates.visible` as two, a whole grid section as one. Debug builds log a warning to the Xcode console when a panel goes over. | n/a |

**Template quick examples:**

```ts
// MapTemplate
const map = new MapTemplate({
  component: MapScreen,
  onStopNavigation: () => {},
  headerActions: { android: [{ type: 'image', image: { name: 'list', type: 'glyph' }, onPress: () => {} }] },
});
map.setRootTemplate();

// ListTemplate
new ListTemplate({
  title: { text: 'Destinations' },
  sections: [{ type: 'default', title: 'Recent', items: [{ type: 'default', title: { text: 'Home' }, onPress: () => {} }] }],
  headerActions: { android: { startHeaderAction: { type: 'back', onPress: () => {} } } },
}).push();
```

### Map + Content (`mapConfig`)

`ListTemplate`, `GridTemplate`, `SectionedItemTemplate`, `InformationTemplate`, and `MessageTemplate` all accept an optional `mapConfig` prop. Setting it (an empty object is enough — no actions need to be specified) gives the template a map background instead of its normal full-screen presentation. The two platforms implement this completely differently, so behavior and limitations differ accordingly.

Options that only one platform supports sit in `mapConfig.android` and `mapConfig.ios`:

```ts
mapConfig: {
  mapButtons,                    // both platforms, or keepRootMapButtons: true
  android: { headerActions },    // action strip of the MapWithContentTemplate, or keepRootHeaderActions: true
  ios: { showCloseButton, primaryAction, secondaryAction }, // actions: ListTemplate, GridTemplate, SectionedItemTemplate only
}
```

```ts
new ListTemplate({
  title: { text: 'Nearby' },
  sections: [{ type: 'default', title: 'Stops', items: [{ type: 'default', title: { text: 'Charger' }, onPress: () => {} }] }],
  mapConfig: {},
}).push();
```

#### Keeping the root map's controls

By default the template on the map brings its own map buttons and header actions, and leaving them out shows none. Set `keepRootMapButtons: true` and/or `keepRootHeaderActions: true` to show the root `MapTemplate`'s instead. They stay up to date when the root changes them (`setMapButtons`, `setHeaderActions`) while the template is shown, also while it's covered by another pushed template. Each control comes from one place: `mapButtons` with `keepRootMapButtons`, or `android.headerActions` with `keepRootHeaderActions`, is a type error. The two flags are independent, so a template can keep the root's map buttons and bring its own header.

```ts
new ListTemplate({
  title: { text: 'Destinations' },
  sections,
  mapConfig: { keepRootMapButtons: true, keepRootHeaderActions: true },
}).push();
```

- **Android:** the root's `mapButtons` and `headerActions` fill the `MapWithContentTemplate`'s map controller and action strip. The template's own `headerActions.android` is the content header and is unaffected.
- **iOS 27+:** the panel shows the root's map buttons and nav bar. With `keepRootHeaderActions`, the template's own `headerActions.ios` are ignored while it's a panel. Below iOS 27 the template is shown full screen without a map, so its own `headerActions.ios` still apply there.

#### Android

`mapConfig` wraps the template in a `MapWithContentTemplate`, giving it a map background while the template's own content (list, grid, info, or message) is laid out on top. `MapWithContentTemplate` requires Car API 7, on older hosts the template is shown full screen instead, the same as iOS below 27.

#### iOS (27+)

`mapConfig` instead renders the template as a [`CPMapPanel`](https://developer.apple.com/documentation/carplay/cpmappanel) — an overlay shown **on the current root map template** (a `MapTemplate` set via `setRootTemplate()`). On iOS versions below 27, `mapConfig` is currently a no-op and the template renders normally (there is no map-background equivalent pre-27).

```ts
// Root map template must already be set for the panel to have somewhere to attach to
new MapTemplate({ component: MapScreen, onStopNavigation: () => {} }).setRootTemplate();

// Pushing this on top now shows it as an overlay panel on the map, instead of a full-screen list.
// headerActions.ios.backButton (or mapConfig.ios.showCloseButton) is required here — as the first panel in the stack it
// gets no native close/back control by default (see "Things that behave differently in panel mode" below),
// so without it the driver has no way to leave the panel.
new ListTemplate({
  title: { text: 'Nearby' },
  sections: [{ type: 'default', title: 'Stops', items: [{ type: 'default', title: { text: 'Charger' }, onPress: () => {} }] }],
  headerActions: { ios: { backButton: { type: 'back', onPress: () => HybridAutoPlay.popTemplate() } } },
  mapConfig: {},
}).push();
```

**Panels share the same push/pop stack as regular templates** — this is a library-level abstraction, not how Apple's API actually works. From your JS code's perspective, `.push()`, `HybridAutoPlay.popTemplate()`/`popToRootTemplate()`/`popToTemplate()`, and the lifecycle callbacks (`onWillAppear`, `onDidAppear`, etc.) behave the same whether the top of the stack is a panel or a regular pushed template — you can mix and pop through both without caring which is which. Natively, however, `CPMapPanel` is **not** part of `CPInterfaceController`'s template stack at all — Apple's API gives it its own, completely separate panel stack that lives on the `CPMapTemplate` that pushed it (`pushPanel`/`popPanel`/`CPMapPanelDelegate`, unrelated to `CPInterfaceController.pushTemplate`/`popTemplate`). This library tracks both stacks together internally and presents one unified stack to JS, so if you go looking at Apple's CarPlay documentation expecting to see panels integrated with `CPInterfaceController`, you won't find it there — that integration is something this library provides on top.

**Things that behave differently in panel mode:**

-   **`headerActions`/`mapButtons` ownership**: while a panel is shown, it takes over the root map template's bar buttons and floating map buttons — using the panel template's **own** `headerActions`/`mapConfig.mapButtons` (or the root's with `keepRootHeaderActions`/`keepRootMapButtons`, see above), not `mapConfig.android.headerActions` (Android only, since there's no separate header for the map behind a panel). The map template's own buttons are restored automatically once the panel is popped.
-   **The first panel must provide its own way to be closed**: CarPlay's native close button (✕) is hidden by default. Tapping ✕ on the topmost panel doesn't just pop that one panel — it discards the *entire* panel stack down to the map, covered panels included — but `CPMapPanelDelegate.panelDidHide` only ever fires once, for the topmost panel. This library would have no callback at all for the covered panels CarPlay silently destroyed underneath it: they'd stay tracked forever, `onPopped` would never fire for them, and their listeners/native templates would leak. The back chevron doesn't have this problem — it only ever pops one level, always the topmost panel — so it's left enabled: once a second panel is pushed, CarPlay shows it automatically to return to the first, and it isn't customizable. The first panel in the stack gets no such control, though, so it needs its own way out:
    -   `mapConfig.ios.showCloseButton: true` shows ✕ on it, and closing it pops the template like `popTemplate()` does. **This only works on the first panel in the stack** — it is ignored on any panel pushed on top of another panel. The first panel is only visible while it is the only panel, so its ✕ can never take covered panels down with it.
    -   `headerActions.ios.backButton` (supported by all panel-capable templates, including `MessageTemplate` once `mapConfig` is set), or something inside the panel's own content (a list item, or `MessageTemplate`'s required `actions.ios[0]` `TextButton`) that calls `popTemplate()`/`popToRootTemplate()`.

    Without one of these, the driver has no way to leave that first panel short of `autoDismissMs`.
-   **Panel buttons on `ListTemplate`/`GridTemplate`/`SectionedItemTemplate`**: `mapConfig.ios.primaryAction` and `mapConfig.ios.secondaryAction` map to the panel's `CPMapPanelButtonConfiguration`: `primaryAction` is a `TextButton`, the optional `secondaryAction` an `ImageButton` shown icon-only, and the type only allows it together with a `primaryAction`. It is ignored below iOS 27, where the template renders without a map, and it is read once when the panel is built, so changes need a new template. **Android Auto has no equivalent**, it has no buttons at the bottom of map content. Use `headerActions.android.endHeaderActions` there instead, which shows them in the header of the content card. Use `image` buttons there: on map content Android Auto drops `text` buttons and strips the title from `textImage` buttons.
-   **`InformationTemplate`/`MessageTemplate` `actions`**: a `CPMapPanel`'s button configuration only supports one `TextButton` (with a title) plus one optional icon-only `ImageButton` (any title on it is dropped natively) — far fewer than the up-to-3-`TextButton` shape available without `mapConfig`. The type system enforces this: `actions.ios` is restricted to `[TextButton]` or `[TextButton, ImageButton]` whenever `mapConfig` is set.
-   **`MessageTemplate` stops being a true modal**: normally `MessageTemplate` is a full-screen, blocking alert (`CPAlertTemplate`) that covers everything regardless of OS version. With `mapConfig` set, it instead becomes dismissible panel content in the regular push/pop stack — a deliberate trade-off, not a partial implementation.

**Known iOS 27 beta limitations** (not something fixable in this library — re-test against newer betas):

-   The optional icon-only secondary button of a panel (`mapConfig.ios.secondaryAction`, or the `ImageButton` in `InformationTemplate`/`MessageTemplate` `actions.ios`) does not appear to respond to taps at all on this beta — the button renders correctly, but its press handler is never invoked by CarPlay.
-   `toggle` row accessory images render noticeably smaller inside a panel than in a regular (non-panel) `ListTemplate` — this is how Apple sizes `CPListItem.accessoryImage` on panels specifically, not something this library controls (see the `CPListItem.accessoryImage` known issue under **Options Panel** for the same underlying sizing bug's non-panel form).

### Waypoint Rows (`type: 'waypoint'`)

Any list section (`ListTemplate.sections`, or an `OptionsPanel` list section — see below) can include a `waypoint` row alongside the usual `default`/`toggle`/`radio`/`text` rows:

```ts
{
  type: 'waypoint',
  title: { text: 'Supercharger' },
  address: 'Main St 1\n1234 Springfield',
  coordinate: { latitude: 48.2, longitude: 16.37 },
  travelEstimates: {
    distance: { unit: 'kilometers', value: 12 },
    duration: { timezone: 'Europe/Vienna', seconds: 600 },
    visible: true,
  },
  image: { type: 'glyph', name: 'pin_drop' },
  onPress: () => {},
}
```

**iOS 27+ inside a `CPMapPanel`** (i.e. the enclosing `ListTemplate`/`GridTemplate` has `mapConfig` set, or this row is part of an `OptionsPanel` list section): renders as a real [`CPMapTemplateWaypoint`](https://developer.apple.com/documentation/carplay/cpmaptemplatewaypoint) item — `title` becomes the name, `address` the address, `image` the leading image (see the known-issue note below on image sizing). `travelEstimates.distance`/`.duration` are always sent to the native waypoint object (CarPlay requires them structurally), but they're **not shown by the waypoint item itself** — set `travelEstimates.visible: true` to additionally insert a sibling native [`CPTravelEstimates`](https://developer.apple.com/documentation/carplay/cptravelestimates) row right after it. This is a static snapshot, not live-updating — re-set `distance`/`duration` yourself (e.g. via `updateSections`/`updateOptionsPanel`) if it needs to track a changing location; there's no lighter-weight update path for just this value today.

**Everywhere else** (non-panel `ListTemplate`, Android, iOS < 27): falls back to a plain row, using `title` as the row title and `address` as the detail text — `travelEstimates.visible` has no effect here. Instead, reference `TextPlaceholders.Distance`/`TextPlaceholders.Duration` inside `title.text`/`address` yourself and this library fills them in automatically (the same substitution mechanism `AutoText.distance`/`.duration` already do everywhere):

```ts
{
  type: 'waypoint',
  title: { text: `Supercharger (${TextPlaceholders.Distance})` },
  address: `Main St 1 · ${TextPlaceholders.Duration} away`,
  travelEstimates: { distance: { unit: 'kilometers', value: 12 }, duration: { timezone: 'Europe/Vienna', seconds: 600 } },
  coordinate: { latitude: 48.2, longitude: 16.37 },
  onPress: () => {},
}
```

### Options Panel (`optionsPanel`, iOS 27+)

`MapTemplate`'s `optionsPanel` prop configures the panel CarPlay shows when the user taps the ellipsis button next to the travel estimates during active navigation. It's a no-op on Android and on iOS below 27.

```ts
mapTemplate.updateOptionsPanel({
  title: { text: 'Trip options' },
  sections: [
    {
      type: 'list',
      title: 'Route',
      items: [{ type: 'default', title: { text: 'Avoid tolls' }, onPress: () => {} }],
    },
    {
      type: 'charger',
      title: 'Charger',
      location: {
        name: 'Fast Network Inc.',
        address: 'Main St 1',
        coordinate: { latitude: 48.2, longitude: 16.37 },
        travelEstimates: {
          distance: { unit: 'kilometers', value: 12 },
          duration: { timezone: 'Europe/Vienna', seconds: 600 },
          visible: true,
        },
        onPress: () => {},
      },
      outlets: [{ connector: 'ccs2', voltage: 400, powerKw: 300, onPress: () => {} }],
    },
  ],
});
```

A section is one of:

| `type` | Renders as | Notes |
| --- | --- | --- |
| `'list'` | Rows (`default`/`toggle`/`radio`/`text`/`waypoint`) | Same row types and behavior as a regular `ListTemplate` section. |
| `'grid'` | A row of `GridButton`s | Same shape as `GridTemplate.buttons`. |
| `'charger'` | One `CPChargingStationConnection` item per outlet | `outlets[].connector` is one of `ccs1`/`ccs2`/`j1772`/`chaDeMo`/`mennekes`/`gbtDC`/`gbtAC`/`nacsDC`/`nacsAC`; `powerKw` above 1000 is shown in MW natively. `location` is optional and behaves exactly like a `waypoint` row's panel behavior above (own `CPMapTemplateWaypoint` item, `travelEstimates.visible` for the sibling estimate row) — except it uses `location.name` instead of a `title`, since the section's own `title` is already shown as the header (repeating it on the item would look redundant). |

**Known iOS 27 beta issues affecting waypoint/options-panel content** (not fixable in this library — re-test against newer betas; each was confirmed by direct testing, several already have Apple Feedback reports filed):

-   **Custom (non-system) images are unreliable across several of these newer panel APIs.** A `waypoint` row's/`ChargerLocation`'s glyph `image` overflows at `CPNavigationAlert.maximumAvatarImageSize` on iOS 27 — worked around by dividing the requested size by `traitCollection.displayScale`, which fixes the overflow but introduces some blur (a real tradeoff, not a full fix). Non-glyph custom images have no known-good size at all — everything from explicit point sizes to real custom `UIImage.isSymbolImage` assets was tried without a reliable, correctly-sized result; only genuine **system** symbols (`UIImage(systemName:)`) size correctly there. Expect `image` on a waypoint/charger row to render, but not necessarily at a sensible or crisp size.
-   **`CPListItem.accessoryImage` (used for `toggle` rows) renders at some fixed, undersized footprint on iOS 27, regardless of the image's content, size, scale, or whether it's a real symbol image** — confirmed via extensive testing (content proportions, render scale, post-hoc scale metadata, genuine `UIImage.isSymbolImage` assets from both the app's own bundle and a library-owned resource bundle). Reproduces on a plain (non-panel) `ListTemplate` too, so it isn't specific to panels or to this library's usage of the API. No workaround found; filed as Apple Feedback.

### Voice Input

The library provides a cross-platform in-app voice recording API built on top of the car microphone (when connected) or the device microphone (when no car is connected). The voice API lives in `HybridVoice`.

#### Permission

```ts
import { HybridVoice } from '@iternio/react-native-auto-play';

// Check whether permission is already granted (synchronous)
const granted = HybridVoice.hasVoiceInputPermission();

// Request permission if not yet granted
const granted = await HybridVoice.requestVoiceInputPermission();
```

On **iOS**: checks/requests both microphone and speech recognition authorization.
On **Android**: checks/requests `RECORD_AUDIO` via the car context when connected, otherwise via the RN application context.

#### Recording

```ts
import { HybridVoice, ErrorUtil } from '@iternio/react-native-auto-play';

try {
  const result = await HybridVoice.startVoiceInput({
    silenceThresholdMs: 1500,      // ms of silence before auto-stop (default 1500)
    maxDurationMs: 10_000,         // hard cap on recording duration (default 10 000)
    listeningText: 'Listening…',   // iOS CarPlay: text shown on CPVoiceControlTemplate
    preferSpeechToText: false,     // true → STT transcription; false → raw PCM (default)
    startSound: require('./beep_start.mp3'), // played just before recording starts
    endSound: require('./beep_end.mp3'),     // played just after recording stops
    onChunk: (chunk) => {
      // chunk.audio — raw PCM ArrayBuffer chunk (PCM mode)
      // chunk.partial — partial transcription string (STT mode)
    },
  });

  if (result.transcription) {
    console.log('Transcription:', result.transcription);
  } else if (result.audio) {
    console.log(`PCM audio: ${result.audio.byteLength} bytes`);
  }
} catch (e) {
  if (ErrorUtil.isVoiceInputCanceledError(e)) {
    // User pressed the cancel button on the car screen
    console.log('Voice input cancelled');
  } else {
    console.error(e);
  }
}

// Stop recording early — resolves startVoiceInput with audio captured so far
HybridVoice.stopVoiceInput();
```

| Option | Type | Default | Description |
|---|---|---|---|
| `silenceThresholdMs` | `number` | `1500` | Auto-stop after this many ms of silence |
| `maxDurationMs` | `number` | `10000` | Hard recording time limit |
| `listeningText` | `string` | — | iOS only — text shown on `CPVoiceControlTemplate` |
| `listeningImage` | `VoiceInputImage` | — | iOS only — animated image in the CarPlay overlay |
| `preferSpeechToText` | `boolean` | `false` | `true` → resolve with `{ transcription }`; `false` → resolve with `{ audio }` |
| `startSound` | `number` | — | Metro asset (`require('./beep.mp3')`) played before recording. Takes audio focus so other apps pause. |
| `endSound` | `number` | — | Metro asset played after recording stops |
| `onChunk` | `(chunk) => void` | — | Streaming callback: `chunk.audio` (PCM) or `chunk.partial` (STT) |
| `language` | `string` | system | BCP-47 language tag for the STT recognizer |

**PCM result** (`preferSpeechToText: false`, default): resolves with `{ audio: ArrayBuffer }` — raw 16 kHz, 16-bit, mono PCM.

**STT result** (`preferSpeechToText: true`): resolves with `{ transcription: string }` on success, or falls back to `{ audio }` if recognition is unavailable.

On **Android**: uses `CarAudioRecord` when Android Auto is connected, otherwise falls back to standard `AudioRecord`. STT uses `SpeechRecognizer`.

On **iOS**: presents `CPVoiceControlTemplate` on the car screen when CarPlay is connected, and captures audio via `AVAudioEngine`. STT uses `SFSpeechRecognizer`.

#### Cancel detection

When the user presses the cancel button on the car screen, `startVoiceInput` rejects with a `voiceInputCancelled` error on both platforms. Use `ErrorUtil.isVoiceInputCanceledError` to distinguish it from other errors:

```ts
import { ErrorUtil } from '@iternio/react-native-auto-play';

HybridVoice.startVoiceInput().catch((e) => {
  if (ErrorUtil.isVoiceInputCanceledError(e)) {
    // user dismissed — no action needed
  } else {
    throw e;
  }
});
```

#### Navigation intents (Android only)

When the user asks the car's assistant to "navigate to X with <your app>", "add a stop at X" or "… avoiding tolls", Android Auto and Android Automotive send an `androidx.car.app.action.NAVIGATE` intent with a `geo:` URI (see Google's [navigation intent](https://developer.android.com/training/cars/apps/navigation#navigation-intent) docs). The library declares the intent filters and hands the parsed intent to `HybridAndroidAutoNavigation.addListenerNavigationIntent`. `HybridAndroidAutoNavigation` is `null` on iOS.

```ts
const cleanup = HybridAndroidAutoNavigation?.addListenerNavigationIntent((intent) => {
  if (intent.mode && intent.mode !== 'driving') {
    // only driving is supported
    return;
  }
  console.log(intent.intent, intent.location, intent.query, intent.avoid, intent.entry);
});
```

-   **Payload** (`NavigationIntent`): one or both of `location` (from `geo:lat,lon`, undefined for `0,0`) and `query` (`q`, decoded), plus:
    -   `intent`: from a NAVIGATE intent `'navigation'` (make it the new destination), `'add_a_stop'` (keep the destination and add another stop) or `'directions'` (show the route, don't start); `'navigation'` also when the parameter is absent or unknown. `'search'` for a search like "find charging stations": show the results, don't navigate. Searches arrive as `VIEW geo:` intents, for which the library declares a filter on Android Automotive only (untested). `VIEW geo:` is also Android's generic map link, so any app can send one, and a search may carry only a location (e.g. `geo:48.2,16.37?z=12`): show that place rather than search results.
    -   `avoid`: any of `'tolls'`, `'highways'`, `'ferries'`, mapped from Google's documented letters `t`/`h`/`f`; unknown letters are dropped. Empty when absent.
    -   `mode`: one of `'bicycling'`, `'driving'`, `'taxi'`, `'two_wheeler'`, `'transit'`, `'walking'` (`NavigationTravelMode`), mapped from Google's documented letters `b`/`d`/`x`/`l`/`r`/`w`. Undefined when absent, which it always is on Android Automotive, or for an unknown letter.
    -   `entry`: the entry source, e.g. `'assistant'`.
-   **Cold start**: an intent that arrives while no listener is registered (e.g. the one that started the app) is held and delivered to the first `addListenerNavigationIntent` listener added afterwards, then dropped. It is also dropped when the head unit disconnects.
-   **Testing on the DHU**: `adb shell am start-service -a androidx.car.app.action.NAVIGATE -d 'geo:0,0?q=Stuttgart&intent=add_a_stop&avoid=tf' <package>/<car app service>` may not reach the session, since the host normally delivers the intent; trigger it by voice if it doesn't.

#### Navigation actions (Android only)

Commands without a destination, like "mute navigation", "avoid tolls" or "show traffic", arrive as `HybridAndroidAutoNavigation.addListenerNavigationAction` events, never as a navigation intent.

```ts
const cleanup = HybridAndroidAutoNavigation?.addListenerNavigationAction(({ act }) => {
  switch (act) {
    case 'mute':
      muteGuidance();
      break;
    case 'avoid_tolls':
      setAvoidTolls(true);
      break;
    default:
      console.log('unhandled navigation action', act);
  }
});
```

-   **Payload** (`NavigationAction`): `act`, the action name from Google's `geo.action` spec, e.g. `mute`, `unmute`, `avoid_tolls`, `allow_tolls`, `avoid_ferries`, `allow_ferries`, `avoid_highways`, `allow_highways`, `show_traffic`, `exit_navigation`, `report_police` (all known names are in the `NavigationActionName` type). A value the library can't map is passed through as is.
-   **Format**: Google documents named actions (`geo.action:?act=avoid_tolls`), but the Android Auto host delivers numeric ones: its own conversion produces `geo:0,0?act=35`, and Assistant commands it cannot convert are forwarded as `google.maps://maps.google.com/?act=35&notts=1`. The library maps the numbers to the documented names, so `act` holds the same value whichever form arrives. The numbers are undocumented and could change, in which case an unknown number arrives unmapped.
-   **Android Automotive**: the car's Google Assistant sends the named form, `VIEW geo.action:?act=mute`, to the navigation app chosen in the Assistant's own settings, not to the app on screen. While Google Maps is chosen, Maps gets the actions. It only sends them to a third-party app that has an activity for that intent filter, which the library declares on `CarAppActivity`; otherwise it answers "this action is not supported by your current navigation app". Verified on the Android Automotive emulator with the Google Assistant. Gemini in the car shows no navigation app setting and sends actions to Google Maps (see **Known Issues**).
-   **Not held**: unlike navigation intents, an action that arrives while no listener is registered is dropped.

#### useNavigationIntent hook (Android only)

Wires up `addListenerNavigationIntent` and exposes the latest intent reactively. It subscribes on mount, so it also receives the intent that cold-started the app. Call `resetNavigationIntent` once it was handled.

```tsx
import { useNavigationIntent } from '@iternio/react-native-auto-play';

const MyScreen = () => {
  const { navigationIntent, resetNavigationIntent } = useNavigationIntent();

  useEffect(() => {
    if (navigationIntent) {
      planTrip(navigationIntent);
      resetNavigationIntent();
    }
  }, [navigationIntent, resetNavigationIntent]);

  return null;
};
```

#### Migrating from `addListenerVoiceInput` / `useVoiceInput`

Both were removed. `HybridAndroidAutoNavigation?.addListenerNavigationIntent` / `useNavigationIntent` deliver the same `location` and `query`, plus the intent type: check `intent` before starting a route, since a search must not be treated as a destination.

---

### Head unit location (Android Auto only)

`addListenerCarLocation` streams the head unit's own location (`CarSensors.addCarHardwareLocationListener` at `UPDATE_RATE_FASTEST`), apart from the phone's location providers. The listener is registered with the head unit while it is connected and at least one JS listener exists, and is removed on disconnect or when the last listener is removed.

```ts
import { HybridAutoPlay } from '@iternio/react-native-auto-play';

const remove = HybridAutoPlay.addListenerCarLocation((location) => {
  if (location.status !== 'success') {
    console.log('no head unit location:', location.status);
    return;
  }
  // put the fix on the phone's clock, the head unit's clock can be far off
  const fixTime = Date.now() - (location.fixAgeMs ?? location.carValueAgeMs ?? 0);
  console.log(location.latitude, location.longitude, location.accuracy, fixTime);
});
```

-   **Payload** (`CarLocation`): `status` plus, on `success` only, `latitude`, `longitude`, `accuracy?` (m), `altitude?` (m), `speed?` (m/s), `heading?` (degrees), `timestamp` (head unit UTC ms), `fixAgeMs?`, `carValueAgeMs?`.
-   **Ages**: `fixAgeMs` (from the fix's `elapsedRealtimeNanos`) and `carValueAgeMs` (from the CarValue timestamp) are measured on the phone's monotonic clock when the value is handed to JS. Prefer them over `timestamp`, head unit clocks can be off by tens of seconds.
-   **Status** (`CarLocationStatus`): `unsupportedApiLevel` (car app API level below 3), `permissionDenied`, `unimplemented` (the head unit has no location), `unavailable` (no fix right now), `error`, `unknown`. Each change is emitted once; a listener added later first receives the current non-success status. Fixes are not replayed, the next one arrives at the head unit's rate.
-   **Permission**: requires the app's runtime `ACCESS_FINE_LOCATION` grant (already declared in the library manifest). Adding a listener after a `permissionDenied` retries the registration, so add a new one once the permission was granted.
-   **iOS / Android Automotive**: no-op, the listener never fires. CarPlay has no head unit location API, and on Automotive the platform location providers already are the car's.

### Hooks

-   `useMapTemplate()`: Get a reference to the parent `MapTemplate` instance.
-   `useNavigationIntent()`: Reactively exposes the latest navigation intent the OS sent (`navigationIntent`, `resetNavigationIntent`). Android only.
-   `useSafeAreaInsets()`: Get safe area insets for any root component.
-   `useFocusedEffect()`: A useEffect alternative that executes when the specified component is visible to the user - use any of the `AutoPlayModules` enum or a cluster uuid to sepcify the component the effect should listen for.
-   `useAndroidAutoTelemetry()`: Access to car telemetry data on Android Auto and Android Automotive.
    ```tsx
    import {
      useAndroidAutoTelemetry,
      AndroidAutoTelemetryPermissions,
      AndroidAutomotiveTelemetryPermissions,
    } from '@iternio/react-native-auto-play';
    import Config from 'react-native-config';

    const MyComponent = () => {
      const { telemetry, permissionsGranted, error } = useAndroidAutoTelemetry({
        requiredPermissions:
          Config.isAutomotiveApp === 'true'
            ? [
                AndroidAutomotiveTelemetryPermissions.Info,
                AndroidAutomotiveTelemetryPermissions.Speed,
                AndroidAutomotiveTelemetryPermissions.Energy,
                AndroidAutomotiveTelemetryPermissions.ExteriorEnvironment,
                AndroidAutomotiveTelemetryPermissions.EnergyPorts,
              ]
            : [
                AndroidAutoTelemetryPermissions.Speed,
                AndroidAutoTelemetryPermissions.Energy,
                AndroidAutoTelemetryPermissions.Odometer,
              ],
        automotivePermissionRequest:
          Config.isAutomotiveApp === 'true'
            ? {
                cancelButtonText: 'Cancel',
                grantButtonText: 'Grant',
                message: 'Grant permission for vehicle telemetry access.',
              }
            : undefined,
      });

      if (!permissionsGranted) {
        return <Text>Waiting for telemetry permissions...</Text>;
      }

      if (error) {
        return <Text>Error getting telemetry: {error}</Text>;
      }

      return (
        <View>
          <Text>Speed: {telemetry?.speed?.value} km/h</Text>
          <Text>Fuel Level: {telemetry?.fuelLevel?.value}%</Text>
          <Text>Battery Level: {telemetry?.batteryLevel?.value}%</Text>
          <Text>Range: {telemetry?.range?.value} km</Text>
          <Text>Odometer: {telemetry?.odometer?.value} km</Text>
          <Text>Selected Gear: {telemetry?.selectedGear?.value}</Text>
          <Text>Outside Temperature: {telemetry?.envOutsideTemperature?.value}°C</Text>
          <Text>EV Charge Port Connected: {String(telemetry?.evChargePortConnected?.value)}</Text>
          <Text>EV Battery Charge Rate: {telemetry?.evBatteryInstantaneousChargeRate?.value} kW</Text>
          <Text>Parking Brake On: {String(telemetry?.parkingBrakeOn?.value)}</Text>
          <Text>Vehicle Name: {telemetry?.vehicle?.name?.value}</Text>
          <Text>Vehicle Manufacturer: {telemetry?.vehicle?.manufacturer?.value}</Text>
          <Text>Vehicle Year: {telemetry?.vehicle?.year?.value}</Text>
        </View>
      );
    }
    ```
    The `telemetry` object may contain the following fields. Each field is an object with a `value` and a `timestamp`.
    - `speed`: Speed in km/h.
    - `fuelLevel`: Fuel level in %.
    - `batteryLevel`: Battery level in %.
    - `range`: Range in km.
    - `odometer`: Odometer in km.
    - `vehicle`: Vehicle information (model name, model year, manufacturer).
    - `selectedGear`: The currently selected gear, one of the `VehicleGear` enum:
       - Neutral = 1
       - Reverse = 2
       - Park = 4
       - Drive = 8
    - `envOutsideTemperature`: The outside temperature in °C.
    - `evChargePortConnected`: Whether the EV charge port is connected.
    - `evBatteryInstantaneousChargeRate`: The instantaneous charge rate of the EV battery in kW.
    - `parkingBrakeOn`: Whether the parking brake is on.


### Scenes

-   `CarPlayDashboard`: A component to render content on the CarPlay dashboard (CarPlay only).
-   `AutoPlayCluster`: A component to render content on the instrument cluster (CarPlay & Android Auto).

**Scene APIs (overview):**

**CarPlayDashboard (iOS)**
- `setComponent(component)` — register the React component (call once).
- `setButtons(buttons)` — **required** to make the dashboard visible.
- `addListener(event, cb)` — `didConnect` / `didDisconnect`.
- `addListenerRenderState(cb)` — scene visibility callbacks.
- `addListenerColorScheme(cb)` — light/dark changes.

```ts
CarPlayDashboard.setButtons([
  {
    titleVariants: ['Open App'],
    subtitleVariants: ['Dashboard shortcut'],
    image: { name: 'directions_car', type: 'glyph' },
    onPress: () => console.log('open app'),
  },
]);
```

**AutoPlayCluster**
- `setComponent(component)` — register the cluster component.
- `setAttributedInactiveDescriptionVariants(variants)` — iOS only inactive text.
- `addListenerColorScheme(cb)` / `addListenerZoom(cb)` / `addListenerCompass(cb)` / `addListenerSpeedLimit(cb)`.

## Testing with Jest

The real package needs native modules and ships ESM, so it can't run under Jest. Use the bundled CommonJS mock instead, one line in your Jest setup file:

```js
// jest.setup.js
jest.mock('@iternio/react-native-auto-play', () =>
  require('@iternio/react-native-auto-play/jest')
);
```

Templates, `HybridAutoPlay`, `HybridVoice`, `AutoPlayCluster`, `CarPlayDashboard` and the hooks that need a car surface are safe no-ops (any method call returns `undefined`), `Constants.isIos27OrGreater` is `false`, and all types are unchanged. Tests that need to record constructions or assert on calls should extend it per test file:

```ts
jest.mock('@iternio/react-native-auto-play', () => {
  const actual = jest.requireActual('@iternio/react-native-auto-play/jest');
  return { ...actual, ListTemplate: class { push = jest.fn(() => Promise.resolve()); } };
});
```

The same no-op surface is what `react-native-web` builds get automatically via `index.web.ts`.

## Known Issues

### iOS

-   **Broken exceptions with `react-native-skia`**: When using `react-native-skia` exceptions on iOS are not reported correctly. This is fixed since version `2.4.19` of `react-native-skia`. For more details, see this [pull request](https://github.com/Shopify/react-native-skia/pull/3595) and [issue](https://github.com/Shopify/react-native-skia/issues/3635).
-   **AppState on iOS**: The `AppState` module from React Native does not work correctly on iOS because this library uses scenes, which are not supported by the stock `AppState` module. This library provides a custom state listener that works for both Android and iOS. Use `HybridAutoPlay.addListenerRenderState` instead of `AppState`.
-   **expo-splash-screen stuck on iOS**: The `expo-splash-screen` module is broken on iOS because it does not support scenes, which are used by this library. This can cause the splash screen to be stuck on either the mobile device or on CarPlay. To fix this, a patch for `expo-splash-screen` is included in the root `patches/` directory and can be applied using `patch-package`. After applying the patch, you can hide the splash screen for a specific scene by passing the module name to the `hide` or `hideAsync` function. The module name can be one of the values from the `AutoPlayModules` enum or the UUID of a cluster screen.
    ```tsx
    import { hideAsync } from 'expo-splash-screen';
    import { AutoPlayModules } from '@iternio/react-native-auto-play';

    // Hide the splash screen for the main app
    hideAsync(AutoPlayModules.App);

    // Hide the splash screen for the CarPlay screen
    hideAsync(AutoPlayModules.AutoPlayRoot);
    ```
-   **Navigation alert countdown on update (iOS 27)**: after `mapTemplate.updateAlert(...)`, the countdown on the alert's action jumps to the end instead of carrying on. The alert keeps its full duration on the CarPlay side, but the host redraws the countdown wrong. It works as expected on iOS <= 26. This is a CarPlay host bug, not a bug in this library; the app can't work around it, since passing the remaining time or keeping the duration unchanged both show the same jump.
-   **Waypoint/options-panel images and toggle-row sizing (iOS 27)**: custom images on a `waypoint` row/`ChargerLocation` have no reliable size, and `CPListItem.accessoryImage` (`toggle` rows) renders at an undersized fixed footprint regardless of the image supplied. See **Waypoint Rows** above for details. Platform limitations, not bugs in this library — an Apple Feedback report has been filed for the `accessoryImage` issue.
### Android
-   **Broken exceptions with `react-native`** up to version 0.79
When using react-native before 0.80.0 exceptions are broken and are reported as `Unknown runtime_error` or similar.
See [this issue](https://github.com/mrousavy/nitro/issues/382) for details.
- **@rnmapbox/maps** The map view/camera might take the primary screens scale factor into account when interacting with the map.
This might lead to broken gestures, in case you face this issue try to apply either the `Dimensions.get('window').scale` or `RootComponentInitialProps.window.scale` to your coordinates.
-   **Navigation actions with Gemini on Android Automotive**: with Gemini as the car's assistant, voice actions like "mute navigation" or "avoid ferries" never reach a third-party navigation app; Gemini sends them to Google Maps. Gemini also has no setting to choose the navigation app. "Navigate to …" works with Gemini, and actions work with the Google Assistant once the app is chosen as navigation app in its settings (see **Navigation actions** above). This is a Gemini limitation, not something this library can work around.

## Contributing

Contributions are welcome! Feel free to open up a [discussion](https://github.com/Iternio-Planning-AB/react-native-auto-play/discussions) or submit a pull request.

## License

This project is licensed under the MIT License - see the [LICENSE](../../LICENSE.md) file for details.
