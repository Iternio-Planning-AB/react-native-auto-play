//
//  DashboardSceneDelegate.swift
//
//  Created by Manuel Auer on 28.09.25.
//

import CarPlay
import UIKit

@objc(DashboardSceneDelegate)
class DashboardSceneDelegate: AutoPlayScene,
    CPTemplateApplicationDashboardSceneDelegate
{
    var dashboardController: CPDashboardController?
    var templateApplicationDashboardScene: CPTemplateApplicationDashboardScene?
    let launchHeadUnitSceneUrl: URL?

    override init() {
        if let bundleIdentifier = Bundle.main.bundleIdentifier {
            launchHeadUnitSceneUrl = URL(
                string: "\(bundleIdentifier)://\(UUID())"
            )
        }
        else {
            launchHeadUnitSceneUrl = nil
        }

        super.init(moduleName: SceneStore.dashboardModuleName)
    }

    override var nativeBackdropDisplay: String { "dashboard" }

    func templateApplicationDashboardScene(
        _ templateApplicationDashboardScene:
            CPTemplateApplicationDashboardScene,
        didConnect dashboardController: CPDashboardController,
        to window: UIWindow
    ) {
        self.window = window
        self.dashboardController = dashboardController
        self.templateApplicationDashboardScene =
            templateApplicationDashboardScene
        self.traitCollection =
            templateApplicationDashboardScene.dashboardWindow
            .traitCollection

        let props: [String: Any] = [
            "colorScheme": traitCollection
                .userInterfaceStyle == .dark ? "dark" : "light",
            "window": [
                // the dashboard window covers only part of window.screen, the CarPlay screen
                "height": window.bounds.size.height.rounded(),
                "width": window.bounds.size.width.rounded(),
                "scale": traitCollection.displayScale,
            ],
        ]

        connect(props: props)
        HybridCarPlayDashboard.emit(event: .didconnect)
    }

    func templateApplicationDashboardScene(
        _ templateApplicationDashboardScene:
            CPTemplateApplicationDashboardScene,
        didDisconnect dashboardController: CPDashboardController,
        from window: UIWindow
    ) {
        disconnect()
        HybridCarPlayDashboard.emit(event: .diddisconnect)

        self.dashboardController = nil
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

    @MainActor
    func setButtons(buttons: [NitroCarPlayDashboardButton]) {
        guard
            let traitCollection = templateApplicationDashboardScene?
                .dashboardWindow.traitCollection
        else { return }

        dashboardController?.shortcutButtons = buttons.compactMap { button in
            guard
                let image = Parser.parseNitroImage(
                    image: button.image,
                    traitCollection: traitCollection
                )
            else {
                return nil
            }
            let dashboardButton = CPDashboardButton(
                titleVariants: button.titleVariants,
                subtitleVariants: button.subtitleVariants,
                image: image
            ) { _ in
                button.onPress()

                if button.launchHeadUnitScene == true {
                    guard let url = self.launchHeadUnitSceneUrl
                    else { return }
                    self.templateApplicationDashboardScene?.open(
                        url,
                        options: .none
                    )
                }
            }
            return dashboardButton
        }
    }

    override func traitCollectionDidChange(traitCollection: UITraitCollection) {
        super.traitCollectionDidChange(traitCollection: traitCollection)
        HybridCarPlayDashboard.emitColorScheme(
            colorScheme: traitCollection.userInterfaceStyle == .dark
                ? .dark : .light
        )

        // dashboard and root run on the same screen so the trait collection needs to be synced
        SceneStore.getRootScene()?.traitCollectionDidChange(
            traitCollection: traitCollection
        )
    }
}
