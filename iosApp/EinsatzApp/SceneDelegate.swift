import UIKit
import Shared

/// Fenster der App; nimmt auch Dateien entgegen, die mit der App geöffnet werden (Einladung, Backup, Excel),
/// und Schnellaktionen vom Home-Bildschirm (App-Symbol gedrückt halten: Neuer Einsatz, Status 3 …).
class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?

    func scene(
        _ scene: UIScene,
        willConnectTo session: UISceneSession,
        options connectionOptions: UIScene.ConnectionOptions
    ) {
        guard let windowScene = scene as? UIWindowScene else { return }
        let window = UIWindow(windowScene: windowScene)
        window.rootViewController = MainViewControllerKt.MainViewController()
        self.window = window
        window.makeKeyAndVisible()
        for kontext in connectionOptions.urlContexts {
            MainViewControllerKt.dateiOeffnen(url: kontext.url)
        }
        if let aktion = connectionOptions.shortcutItem {
            MainViewControllerKt.schnellaktion(typ: aktion.type)
        }
    }

    func scene(_ scene: UIScene, openURLContexts URLContexts: Set<UIOpenURLContext>) {
        for kontext in URLContexts {
            MainViewControllerKt.dateiOeffnen(url: kontext.url)
        }
    }

    func windowScene(
        _ windowScene: UIWindowScene,
        performActionFor shortcutItem: UIApplicationShortcutItem,
        completionHandler: @escaping (Bool) -> Void
    ) {
        MainViewControllerKt.schnellaktion(typ: shortcutItem.type)
        completionHandler(true)
    }

    func sceneWillEnterForeground(_ scene: UIScene) {
        MainViewControllerKt.imVordergrund()
    }

    func sceneDidEnterBackground(_ scene: UIScene) {
        MainViewControllerKt.imHintergrund()
    }
}
