//
//  ClusterScene.swift
//
//  Created by Manuel Auer on 28.09.25.
//

import CarPlay
import UIKit

@available(iOS 15.4, *)
@objc(ClusterSceneDelegate)
class ClusterSceneDelegate: AutoPlayScene,
    CPTemplateApplicationInstrumentClusterSceneDelegate,
    CPInstrumentClusterControllerDelegate
{
    var clusterId = UUID().uuidString
    var instrumentClusterController: CPInstrumentClusterController?
    var attributedInactiveDescriptionVariants: [NitroAttributedString] = []

    /// Bumped on every window connect. A window disconnect can arrive on CarPlay's XPC queue and
    /// is handled later on main, so it records the count it saw to detect a reconnect in between.
    private var windowConnectCount = 0
    private let windowConnectLock = NSLock()

    private func currentWindowConnectCount() -> Int {
        windowConnectLock.lock()
        defer { windowConnectLock.unlock() }
        return windowConnectCount
    }

    override init() {
        super.init(moduleName: clusterId)
    }

    override var nativeBackdropDisplay: String { "cluster" }

    // MARK: CPTemplateApplicationInstrumentClusterSceneDelegate
    func templateApplicationInstrumentClusterScene(
        _ templateApplicationInstrumentClusterScene:
            CPTemplateApplicationInstrumentClusterScene,
        didConnect instrumentClusterController: CPInstrumentClusterController
    ) {
        instrumentClusterController.delegate = self
        self.instrumentClusterController = instrumentClusterController
        self.traitCollection = UITraitCollection(
            userInterfaceStyle: templateApplicationInstrumentClusterScene
                .contentStyle
        )
        HybridCluster.emit(event: .didconnect, clusterId: clusterId)
    }

    func templateApplicationInstrumentClusterScene(
        _ templateApplicationInstrumentClusterScene:
            CPTemplateApplicationInstrumentClusterScene,
        didDisconnectInstrumentClusterController instrumentClusterController:
            CPInstrumentClusterController
    ) {
        guard Thread.isMainThread else {
            DispatchQueue.main.async {
                self.templateApplicationInstrumentClusterScene(
                    templateApplicationInstrumentClusterScene,
                    didDisconnectInstrumentClusterController: instrumentClusterController
                )
            }
            return
        }
        SceneStore.setClusterWindowConnected(clusterId: clusterId, connected: false)
        disconnect()
        HybridCluster.emit(event: .diddisconnect, clusterId: clusterId)
    }

    func contentStyleDidChange(_ contentStyle: UIUserInterfaceStyle) {
        traitCollection = UITraitCollection(userInterfaceStyle: contentStyle)
        applyAttributedInactiveDescriptionVariants()
        HybridCluster.emitColorScheme(
            clusterId: clusterId,
            colorScheme: traitCollection.userInterfaceStyle == .dark
                ? .dark : .light
        )
    }

    // MARK: CPInstrumentClusterControllerDelegate
    func instrumentClusterControllerDidConnect(
        _ instrumentClusterWindow: UIWindow
    ) {
        windowConnectLock.lock()
        windowConnectCount += 1
        windowConnectLock.unlock()
        self.window = instrumentClusterWindow

        let isCompassEnabled =
            instrumentClusterController?.compassSetting != .disabled
        let isSpeedLimitEnabled =
            instrumentClusterController?.speedLimitSetting != .disabled

        self.traitCollection = UITraitCollection(
            userInterfaceStyle: instrumentClusterWindow.traitCollection
                .userInterfaceStyle
        )

        let props: [String: Any] = [
            "colorScheme": self.traitCollection.userInterfaceStyle == .dark
                ? "dark" : "light",
            "window": [
                "height": instrumentClusterWindow.screen.bounds.size.height.rounded(),
                "width": instrumentClusterWindow.screen.bounds.size.width.rounded(),
                "scale": instrumentClusterWindow.screen.scale,
            ],
            "compass": isCompassEnabled,
            "speedLimit": isSpeedLimitEnabled,
        ]

        connect(props: props)
        SceneStore.setClusterWindowConnected(clusterId: clusterId, connected: true)
        HybridCluster.emit(event: .didconnectwithwindow, clusterId: clusterId)
    }

    func instrumentClusterControllerDidDisconnectWindow(
        _ instrumentClusterWindow: UIWindow
    ) {
        // When the car connection drops (cable pulled), CarPlay delivers this from its XPC queue.
        // Clearing the root view controller there makes UIKit ask the @MainActor app delegate
        // for orientations, and Swift's isolation check traps.
        let connectCount = currentWindowConnectCount()
        guard Thread.isMainThread else {
            DispatchQueue.main.async {
                self.handleWindowDisconnect(instrumentClusterWindow, connectCount: connectCount)
            }
            return
        }
        handleWindowDisconnect(instrumentClusterWindow, connectCount: connectCount)
    }

    private func handleWindowDisconnect(_ instrumentClusterWindow: UIWindow, connectCount: Int) {
        // The main-thread hop can let a didConnect run first, with a new window or with this same
        // one handed back. That window is live, so the late disconnect must not stop its surface,
        // clear it or report the cluster as windowless; only a replaced old window is cleaned up.
        if connectCount != currentWindowConnectCount() {
            if instrumentClusterWindow !== self.window {
                NitroSurface.stop(instrumentClusterWindow.rootViewController?.view)
                instrumentClusterWindow.rootViewController = nil
            }
            return
        }
        // only the window disconnected but it could come back so do not call disconnect in here
        // Stop the surface here though: disconnect() stops it through self.window, which is
        // already nil by then, so the React root stayed mounted and never ran its cleanup. A
        // window that comes back gets a fresh root view from initRootView.
        NitroSurface.stop(instrumentClusterWindow.rootViewController?.view)
        /// initRootView keeps a root view controller that is already on the window, so the stopped
        /// one must not survive in case CarPlay hands the same window back on reconnect
        instrumentClusterWindow.rootViewController = nil
        SceneStore.setClusterWindowConnected(clusterId: clusterId, connected: false)
        self.window = nil
        HybridCluster.emit(
            event: .diddisconnectfromwindow,
            clusterId: clusterId
        )
    }

    func instrumentClusterControllerDidZoom(
        in instrumentClusterController: CPInstrumentClusterController
    ) {
        HybridCluster.emitZoom(clusterId: clusterId, payload: .in)
    }

    func instrumentClusterControllerDidZoomOut(
        _ instrumentClusterController: CPInstrumentClusterController
    ) {
        HybridCluster.emitZoom(clusterId: clusterId, payload: .out)
    }

    func instrumentClusterController(
        _ instrumentClusterController: CPInstrumentClusterController,
        didChangeCompassSetting compassSetting: CPInstrumentClusterSetting
    ) {
        let isEnabled = compassSetting != .disabled
        HybridCluster.emitCompass(clusterId: clusterId, payload: isEnabled)
    }

    func instrumentClusterController(
        _ instrumentClusterController: CPInstrumentClusterController,
        didChangeSpeedLimitSetting speedLimitSetting: CPInstrumentClusterSetting
    ) {
        let isEnabled = speedLimitSetting != .disabled
        HybridCluster.emitSpeedLimit(clusterId: clusterId, payload: isEnabled)
    }

    // MARK: AutoPlayScene
    override func traitCollectionDidChange(traitCollection: UITraitCollection) {
        super.traitCollectionDidChange(traitCollection: traitCollection)
        applyAttributedInactiveDescriptionVariants()
        HybridCluster.emitColorScheme(
            clusterId: clusterId,
            colorScheme: traitCollection.userInterfaceStyle == .dark
                ? .dark : .light
        )
    }

    func sceneWillResignActive(_ scene: UIScene) {
        setState(state: .willdisappear)
    }

    func sceneDidEnterBackground(_ scene: UIScene) {
        setState(state: .diddisappear)
    }

    func sceneWillEnterForeground(_ scene: UIScene) {
        setState(state: .willappear)
    }

    func sceneDidBecomeActive(_ scene: UIScene) {
        setState(state: .didappear)
    }

    // MARK: ClusterSceneDelegate
    func setAttributedInactiveDescriptionVariants(
        attributedInactiveDescriptionVariants:
            [NitroAttributedString]
    ) {
        self.attributedInactiveDescriptionVariants =
            attributedInactiveDescriptionVariants
        applyAttributedInactiveDescriptionVariants()
    }

    func applyAttributedInactiveDescriptionVariants() {
        instrumentClusterController?.attributedInactiveDescriptionVariants =
            Parser.parseAttributedStrings(
                attributedStrings: attributedInactiveDescriptionVariants,
                traitCollection: traitCollection
            )
    }
}
