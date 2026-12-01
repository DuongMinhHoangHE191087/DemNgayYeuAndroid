public let noticePeriodMs: Int64 = 24 * 60 * 60 * 1000

public func shouldShowNotice<T: Comparable>(installed: T, store: T?, minVersion: T, dismissedFor: T?) -> Bool {
    guard installed < minVersion, let store, store >= minVersion else { return false }
    return dismissedFor != minVersion
}

public func isDue(lastMs: Int64?, nowMs: Int64) -> Bool {
    guard let lastMs else { return true }
    return lastMs > nowMs || nowMs - lastMs >= noticePeriodMs
}
