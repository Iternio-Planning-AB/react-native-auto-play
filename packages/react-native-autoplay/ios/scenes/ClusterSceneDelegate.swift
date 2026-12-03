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
        guard Thread.isMainThread else {
            DispatchQueue.main.async {
                self.instrumentClusterControllerDidDisconnectWindow(instrumentClusterWindow)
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
        // The hop above can let a didConnect for a new window run first; the old window's late
        // disconnect must then not clear the new window or report the cluster as windowless.
        if let currentWindow = self.window, currentWindow !== instrumentClusterWindow {
            return
        }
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
