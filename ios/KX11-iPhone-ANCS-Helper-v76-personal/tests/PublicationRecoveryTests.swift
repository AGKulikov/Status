// Run together with the production policy via verify-v76-personal-contract.sh.
var policy = HelperPublicationRecovery()
let start: UInt64 = 100
let grace: UInt64 = 15_000_000_000

func retry(_ elapsed: UInt64, foreground: Bool = false, bound: Bool = true,
           busy: Bool = false, subscribers: Bool = false) -> Bool {
    policy.claim(nowNs: start + elapsed, foreground: foreground, bound: bound,
                 busy: busy, subscribers: subscribers)
}

// A clean launch, even with a bound vehicle away for hours, arms no automatic teardown.
precondition(!policy.beginWait(nowNs: start))
precondition(!retry(3_600 * 1_000_000_000))
precondition(!retry(grace - 1, foreground: true))
precondition(!retry(grace, foreground: true, subscribers: true))
precondition(!retry(grace, foreground: true, busy: true))
precondition(!retry(grace, foreground: true, bound: false))
precondition(retry(grace, foreground: true))

// Re-creation, additional restoration callbacks and foreground transitions do not loop.
policy.invalidateWait()
policy.noteAmbiguousRestoration()
precondition(!policy.beginWait(nowNs: start))
precondition(!retry(2 * grace))
precondition(!retry(3 * grace, foreground: true))

// Only a verified subscriber renews the budget. A later ambiguous restore survives
// local-only cleanup but cannot act until the new publication has had its own grace.
policy.authenticated()
precondition(!retry(4 * grace, foreground: true))
policy.noteAmbiguousRestoration()
policy.invalidateWait()
precondition(!retry(5 * grace))
precondition(policy.beginWait(nowNs: start))
precondition(!policy.claim(nowNs: start - 1, foreground: false, bound: true,
                           busy: false, subscribers: false))
precondition(!retry(grace - 1))
precondition(!retry(grace, bound: false))
precondition(!retry(grace, busy: true))
precondition(!retry(grace, subscribers: true))
precondition(retry(grace))
precondition(!retry(2 * grace, foreground: true))

// A pending timer after a successful CONTROL handshake is harmless.
policy.authenticated()
policy.noteAmbiguousRestoration()
precondition(policy.beginWait(nowNs: start))
policy.authenticated()
precondition(!retry(2 * grace))
precondition(!policy.beginWait(nowNs: start))
precondition(!retry(2 * grace))
print("PASS: Helper 76 bounded F201 recovery and authenticated rearm")

// The app can foreground before iOS delivers didAdd, or 2 seconds into discovery.
policy.authenticated()
precondition(policy.delayNs(nowNs: start - 1, foreground: true) == nil)
precondition(policy.beginWait(nowNs: start))
precondition(policy.delayNs(nowNs: start, foreground: false) == grace)
precondition(policy.delayNs(nowNs: start + 2_000_000_000, foreground: true) == 13_000_000_000)
precondition(policy.delayNs(nowNs: start + grace, foreground: false) == 0)
precondition(!retry(grace, busy: true))
precondition(policy.deferred)
precondition(retry(grace * 2))
precondition(!policy.deferred)
precondition(policy.delayNs(nowNs: start + 3 * grace, foreground: true) == nil)
policy.authenticated()
precondition(!policy.beginWait(nowNs: start))
precondition(policy.delayNs(nowNs: start + grace - 1, foreground: true) == 1)
precondition(!retry(grace - 1))
precondition(retry(grace))
policy.authenticated()
precondition(!policy.beginWait(nowNs: start))
precondition(policy.delayNs(nowNs: start + grace, foreground: true) == 0)
policy.invalidateWait()
precondition(!policy.beginWait(nowNs: start))
precondition(!retry(grace))

// One eligible combination. Unverified / unpublished / transitioning / either
// source of remaining subscriptions all force the ordinary owner-release path.
for mask in 0..<32 {
    let keep = HelperPublicationRecovery.canRetain(
        verifiedSession: mask & 1 != 0, published: mask & 2 != 0,
        transitioning: mask & 4 != 0, trackedSubscribers: mask & 8 != 0,
        liveSubscribers: mask & 16 != 0
    )
    precondition(keep == (mask == 3))
}
print("PASS: early foreground, C4 expiry, 32 disconnect combinations")

// Simulate missing F201 from either side of the same-role release barrier.
// The actual policy is compiled from the production source, not copied here.
for peerLoss in [false, true] {
    for release in [false, true] {
        for mask in 0..<8 {
            policy.authenticated()
            if peerLoss { policy.notePeerLoss() } else { policy.noteRestoredWithoutPeer() }
            if release { policy.invalidateWait() }
            precondition(policy.beginWait(nowNs: start))
            precondition(policy.delayNs(nowNs: start, foreground: false) == grace)
            precondition(!retry(grace - 1))
            let bound = mask & 1 != 0
            let busy = mask & 2 != 0
            let subscribed = mask & 4 != 0
            let claimed = retry(grace, bound: bound, busy: busy, subscribers: subscribed)
            precondition(claimed == (mask == 1))
            if !claimed {
                if busy && bound && !subscribed { precondition(policy.deferred) }
                precondition(retry(grace + 1))
            }
            for _ in 0..<23 {
                policy.invalidateWait()
                policy.notePeerLoss()
                policy.noteAmbiguousRestoration()
                precondition(!policy.beginWait(nowNs: start))
                precondition(!retry(2 * grace, foreground: true))
            }
        }
    }
}
for mask in 0..<8 {
    precondition(HelperPublicationRecovery.currentInspection(
        sameGeneration: mask & 1 != 0, sameManager: mask & 2 != 0, sameTicket: mask & 4 != 0
    ) == (mask == 7))
}

// A successful reconnect while the timer is queued cancels the old check.
// The next verified disconnect gets a fresh grace, even under a reused manager.
policy.authenticated()
policy.notePeerLoss()
precondition(policy.beginWait(nowNs: start))
policy.authenticated()
precondition(!retry(2 * grace))
precondition(policy.cause == nil)
policy.notePeerLoss()
precondition(policy.beginWait(nowNs: start + 2 * grace))
precondition(!retry(2 * grace))
precondition(retry(3 * grace))
print("PASS: 32 F201 recovery cases, 8 callback fences, 23 stale waits per case, verified rearm")
