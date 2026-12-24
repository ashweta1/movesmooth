import Foundation
import MoveSmoothCore

/// Kotlin functions on plain numbers arrive in Swift as static calls. These give them a natural shape.
extension Int64 {
    var asTime: String { IosTimeKt.asTime(self) }
    func asDayAndTime(now: Int64) -> String { FormatKt.asDayAndTime(self, now: now) }

    static var now: Int64 { Int64(Date().timeIntervalSince1970 * 1000) }
    var asDate: Date { Date(timeIntervalSince1970: Double(self) / 1000) }
}

extension Int32 {
    var asDuration: String { FormatKt.asDuration(self) }
}
