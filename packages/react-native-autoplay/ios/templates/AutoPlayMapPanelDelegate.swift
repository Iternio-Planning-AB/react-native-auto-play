//
//  AutoPlayMapPanelDelegate.swift
//  Pods
//

import CarPlay

/// Shared `CPMapPanel.Delegate` for any `AutoPlayTemplate` that renders as a map panel
/// (`ListTemplate`, and future panel-backed templates like a grid). `CPMapPanel.delegate` is
/// `weak`, so the owning template must keep a strong reference to this instance for as long as
/// the panel exists.
@available(iOS 27.0, *)
class AutoPlayMapPanelDelegate: NSObject, CPMapPanel.Delegate {
    private weak var template: AutoPlayTemplate?
    private let templateId: String
    // As of iOS 27 beta 4, CarPlay invokes panelDidShow twice for a single push. Guard against
    // firing the JS appear callbacks more than once per panel.
    private var hasFiredPanelDidShow = false

    init(template: AutoPlayTemplate, templateId: String) {
        self.template = template
        self.templateId = templateId
    }

    /// There's no "will appear" delegate method, so `onWillAppear` and `onDidAppear` fire
    /// together here. Also fires `onWillDisappear` and `onDidDisappear` on whichever panel was on top
    /// before this one, since CPMapPanelDelegate never notifies a covered panel itself —
    /// `panelDidShow` only tells us about the panel that just appeared.
    func panelDidShow(_ panel: CPMapPanel) {
        if hasFiredPanelDidShow {
            return
        }
        hasFiredPanelDidShow = true

        template?.onWillAppear(animated: true)
        template?.onDidAppear(animated: true)

        let templateId = self.templateId

        Task { @MainActor in
            var previousPanelId: String?
            var mapTemplate: CPMapTemplate?

            try? await RootModule.withInterfaceController { interfaceController in
                mapTemplate = interfaceController.rootTemplate as? CPMapTemplate
                previousPanelId =
                    interfaceController.panelTemplateIds
                    .filter { $0 != templateId }
                    .last
            }

            // This panel owns the map template's bar buttons and map buttons while it's on top.
            if let mapTemplate {
                // Auto-hiding the bar shifts the panel and interrupts taps on it.
                mapTemplate.automaticallyHidesNavigationBar = false
                mapTemplate.hidesButtonsWithNavigationBar = false

                if let template = self.template {
                    applyPanelControls(template, to: mapTemplate)
                }
            }

            guard let previousPanelId else { return }

            try? RootModule.withAutoPlayTemplate(templateId: previousPanelId) {
                (template: AutoPlayTemplate) in
                // let the now covered panel know it disappeared
                template.onWillDisappear(animated: true)
                template.onDidDisappear(animated: true)
            }
        }
    }

    /// There's no "will disappear" delegate method, so `onWillDisappear` and `onDidDisappear`
    /// fire together here. Also fires `onWillAppear` and `onDidAppear` on whichever panel is now on
    /// top after this one is removed, since CPMapPanelDelegate never notifies a revealed panel
    /// itself — `panelDidHide` only tells us about the panel that just disappeared.
    /// https://developer.apple.com/documentation/ios-ipados-release-notes/ios-ipados-27-release-notes#CarPlay
    func panelDidHide(_ panel: CPMapPanel) {
        let templateId = self.templateId

        Task { @MainActor in
            var stillTracked = false

            try? await RootModule.withInterfaceController { interfaceController in
                stillTracked = interfaceController.panelTemplateIds.contains(templateId)
            }

            // Already torn down elsewhere, e.g. by popToRootTemplate, which handles every panel it pops itself.
            guard stillTracked else { return }

            await handlePanelPopped(templateId: templateId, animated: true)
        }
    }
}

/// Tears down `templateId`'s panel and reveals whatever's now on top (or lets the map template
/// reclaim its own bar/map buttons if nothing remains). Shared by `panelDidHide` — which only
/// fires for a `hidePanel()`-triggered close — `popTopEntry`'s `.panel` case, since
/// `popPanel()` never triggers `panelDidHide` and so has to run this itself, and
/// `popToRootTemplate`, which untracks the visible panel before `hidePanel()` and then tears it
/// down inline so it's done before the pop resolves.
@available(iOS 27.0, *)
@MainActor
func handlePanelPopped(templateId: String, animated: Bool) async {
    var revealedPanelId: String?
    var mapTemplate: CPMapTemplate?

    try? await RootModule.withInterfaceController { interfaceController in
        interfaceController.removeNavigationEntryIfPresent(templateId: templateId)
        revealedPanelId = interfaceController.panelTemplateIds.last
        mapTemplate = interfaceController.rootTemplate as? CPMapTemplate
    }

    try? RootModule.withAutoPlayTemplate(templateId: templateId) {
        (template: AutoPlayTemplate) in
        template.onWillDisappear(animated: animated)
        template.onDidDisappear(animated: animated)
    }

    try? RootModule.withTemplateStore { templateStore in
        templateStore.removeTemplate(templateId: templateId)
    }

    HybridAutoPlay.removeListeners(templateId: templateId)

    if let revealedPanelId {
        // Another panel is now on top: it reclaims the bar/map buttons and its own appear pair, same as a fresh push.
        try? RootModule.withAutoPlayTemplate(templateId: revealedPanelId) {
            (revealed: AutoPlayTemplate) in
            if let mapTemplate {
                applyPanelControls(revealed, to: mapTemplate)
            }
            // let the now uncovered panel know it appeared again
            revealed.onWillAppear(animated: animated)
            revealed.onDidAppear(animated: animated)
        }
    }
    else if let mapTemplate {
        // No panel remains: let the map template reclaim its own bar/map buttons.
        try? RootModule.withAutoPlayTemplate(templateId: mapTemplate.id) {
            (root: AutoPlayTemplate) in
            root.invalidate()
        }
    }
}

/// Re-applies `templateId`'s header/map buttons to the root map template's nav bar, but only if
/// it's currently the topmost (visible) panel. `_invalidate()` (e.g. from `setHeaderActions()`)
/// runs for covered panels too, and only the topmost panel owns the nav bar — applying
/// unconditionally would clobber whichever panel is actually on top. A covered panel's own
/// buttons get reapplied later, when it's revealed again (see `handlePanelPopped`).
@available(iOS 27.0, *)
@MainActor
func reapplyPanelBarIfVisible(_ template: AutoPlayTemplate, templateId: String) {
    guard
        let scene = SceneStore.getRootScene(),
        let interfaceController = scene.interfaceController,
        interfaceController.panelTemplateIds.last == templateId,
        let mapTemplate = interfaceController.rootTemplate as? CPMapTemplate
    else { return }

    applyPanelControls(template, to: mapTemplate)
}

/// Applies a panel's header actions and map buttons to the root map template, resolved at apply
/// time: a panel that keeps the root's controls (`mapConfig.keepRoot*`) gets the root
/// `MapTemplate`'s current `barButtons` / `mapButtons`, so a root change while the panel is up
/// (via `_invalidate` → `reapplyPanelBarIfVisible`) or before it's revealed again shows up.
@available(iOS 27.0, *)
@MainActor
private func applyPanelControls(_ template: AutoPlayTemplate, to mapTemplate: CPMapTemplate) {
    var root: MapTemplate?
    try? RootModule.withAutoPlayTemplate(templateId: mapTemplate.id) { (mapRoot: MapTemplate) in
        root = mapRoot
    }

    let headerActions =
        template.getPanelKeepsRootHeaderActions()
        ? root?.barButtons : template.getPanelHeaderActions()
    let mapButtons =
        template.getPanelKeepsRootMapButtons()
        ? root?.mapButtons : template.getPanelMapButtons()

    applyPanelHeaderActions(headerActions, to: mapTemplate)
    applyPanelMapButtons(mapButtons, to: mapTemplate)
}

/// apply the panel template's own headerActions to the map template or remove the map provided buttons in case none are specified for the panel
@available(iOS 27.0, *)
@MainActor
private func applyPanelHeaderActions(_ headerActions: [NitroAction]?, to mapTemplate: CPMapTemplate) {
    guard let headerActions else {
        mapTemplate.backButton = nil
        mapTemplate.leadingNavigationBarButtons = []
        mapTemplate.trailingNavigationBarButtons = []
        return
    }

    setBarButtons(template: mapTemplate, barButtons: headerActions)
}

/// Applies mapConfig.mapButtons to the map template, or clears them if the panel specifies none.
@available(iOS 27.0, *)
@MainActor
private func applyPanelMapButtons(_ mapButtons: [NitroMapButton]?, to mapTemplate: CPMapTemplate) {
    // Only need the root MapTemplate for its onPanButtonPress callback, since a .pan button still controls the same underlying map.
    try? RootModule.withAutoPlayTemplate(templateId: mapTemplate.id) { (root: MapTemplate) in
        mapTemplate.mapButtons = Parser.parseMapButtons(
            mapButtons: mapButtons ?? [],
            onPanButtonPress: root.onPanButtonPress
        )
    }
}
