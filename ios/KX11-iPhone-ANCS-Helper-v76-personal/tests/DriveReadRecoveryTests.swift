// SPDX-License-Identifier: GPL-3.0-or-later
import Foundation

@main struct DriveReadRecoveryTests {
    static func issue(_ reason: Failure) -> NSError {
        NSError(domain: "fixture", code: 1, userInfo: [
            "NatroDriveMessage": true, "NatroDriveFailure": reason.rawValue
        ])
    }

    static func expect(_ step: DriveReadRecovery.Step, error: Error, attempts: Int,
                       permanent: Bool = false) async {
        var calls = 0
        do {
            let value = try await DriveReadRecovery.run(step) { () -> String in
                calls += 1
                if calls == 1 || permanent { throw error }
                return "ready"
            }
            precondition(!permanent && attempts == 2 && value == "ready")
        } catch {
            precondition(permanent || attempts == 1)
        }
        precondition(calls == attempts)
    }

    static func main() async {
        precondition(DriveReadRecovery.connectionWait("hello") == 12)
        precondition(DriveReadRecovery.connectionWait("list") == 30)
        for name in ["pair", "unpair", "create", "delete", "move", "update", "backup", "backup-return"] {
            precondition(DriveReadRecovery.connectionWait(name) == nil)
        }
        await expect(.probe, error: URLError(.notConnectedToInternet), attempts: 2)
        await expect(.root, error: issue(.disconnected), attempts: 2)
        await expect(.root, error: issue(.unavailable), attempts: 2, permanent: true)
        await expect(.probe, error: URLError(.serverCertificateUntrusted), attempts: 1)
        await expect(.probe, error: URLError(.cancelled), attempts: 1)
        await expect(.root, error: URLError(.networkConnectionLost), attempts: 1)
        let terminal: [Failure] = [.rejected, .storage, .tls, .certificate, .protocolError, .timeout]
        for failure in terminal { await expect(.root, error: issue(failure), attempts: 1) }
        let cancelled = Task {
            var calls = 0
            do {
                try await DriveReadRecovery.run(.root) { () -> Void in
                    calls += 1
                    withUnsafeCurrentTask { task in task?.cancel() }
                    throw issue(.network)
                }
                fatalError("missing cancellation")
            } catch is CancellationError {
                precondition(calls == 1)
            } catch {
                fatalError("wrong cancellation result")
            }
        }
        await cancelled.value
        print("PASS: bounded discovery and root reads, cancellation, terminal errors and no queued writes")
    }
}
