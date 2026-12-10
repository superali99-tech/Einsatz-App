import UIKit
import Shared

/// Fenster der App; nimmt auch Dateien entgegen, die mit der App geöffnet werden (Einladung, Backup, Excel).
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
    }

    func scene(_ scene: UIScene, openURLContexts URLContexts: Set<UIOpenURLContext>) {
        for kontext in URLContexts {
            MainViewControllerKt.dateiOeffnen(url: kontext.url)
        }
    }

    func sceneWillEnterForeground(_ scene: UIScene) {
        MainViewControllerKt.imVordergrund()
    }
}
