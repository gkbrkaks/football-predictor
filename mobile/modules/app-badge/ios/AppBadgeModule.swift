import ExpoModulesCore
import UIKit
import UserNotifications

/// Sets the app icon badge from JavaScript, so the app can put it right every time it is opened
/// instead of depending only on the badge carried by the last push.
public class AppBadgeModule: Module {
  public func definition() -> ModuleDefinition {
    Name("AppBadge")

    AsyncFunction("setCountAsync") { (count: Int) in
      let value = max(0, count)
      if #available(iOS 16.0, *) {
        UNUserNotificationCenter.current().setBadgeCount(value) { _ in }
      } else {
        UIApplication.shared.applicationIconBadgeNumber = value
      }
    }.runOnQueue(.main)
  }
}
