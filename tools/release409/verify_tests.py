"""Require prior checks and the 4.0.9 instrument return, guidance, phone and network regressions."""
from pathlib import Path
import sys
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release408 import verify_tests as previous

prior = previous.prior
REQUIRED_REGRESSION_TESTS = tuple(dict.fromkeys(previous.REQUIRED_REGRESSION_TESTS + (
    "test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_post_update_408_next_owner_observed_early_after_proven_slow_133",
    "test_ancs_replay_priority.AncsReplayPriority.test_link_hint_is_bounded_and_owner_scoped",
    "test_hud_factory_placement.HudFactoryPlacementTest.test_cluster_vignette_keeps_body_contrast_and_exact_visible_tip",
    "test_map_layout_scheduling.MapLayoutSchedulingTest.test_resuming_after_common_input_pause",
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_409_requires_stable_408_and_new_bridge",
)))
NEW_ANDROID_TESTS = previous.NEW_ANDROID_TESTS + (
    ("DriverHomeWindowTest", "both408ArchivesKeepTheHomeRowThroughLaunchAndShortFocusLoss"),
    ("RuntimeSnapshotPreferencesTest", "superseded408WriteSpacesOnlyOneBackgroundPeerAndNeverManualCommit"),
    ("hud.ManeuverLeftEdgeTest", "transparentArrowDestinationAndExitShareVisibleStartOnBothDisplays"),
    ("instrument.InstrumentPresentationTest", "vehicleReturnNeedsADrawAfterTheNewSendEvenWhenSdkRepliesSynchronously"),
    ("instrument.InstrumentWakeRecoveryTest", "completed408PresentationGetsOneNewRequestOnEitherSideOfColdDeadline"),
    ("instrument.InstrumentWakeRecoveryTest", "returnCannotBorrowAConfirmationFromAnOlderActivityOrMissingTab"),
    ("instrument.InstrumentWakeRecoveryTest", "retainedReturnCannotOutliveDriverPowerWindowOrPriority"),
    ("instrument.InstrumentWakeRecoveryTest", "repeatedPriorityCoalescesBeforeProbeAndRevokesInFlightCommands"),
    ("instrument.InstrumentWakeRecoveryTest", "unconfirmedReturnIsNotReusedAndCannotRestartColdBudget"),
    ("launcher.MediaAutoResumeWifiTest", "lateHotspotWithoutCallbackUsesOnlyThreeDistinctFallbackWindows"),
    ("launcher.MediaAutoResumeWifiTest", "dec22LateWifiWakesOnceAtThirdPollEvenWithoutAvailabilityEvent"),
    ("phone.AncsCatalogWritesTest", "stalledCatalogDoesNotBlockControllerOrReorderNames"),
    ("phone.AncsCatalogWritesTest", "maintenanceWaitsForOlderWritesAndHoldsNewOnesUntilRelease"),
    ("phone.AncsCatalogWritesTest", "interruptedAcquisitionDoesNotLeaveAnOrphanFence"),
    ("phone.transport.v2.AncsConsumerCoreV2Test", "initialHistoryNeedsLiveDemandAndTheExactActiveSession"),
    ("phone.transport.v2.EnrolledConnectionRecoveryV2Test", "postUpdate408SecondOwnerProbePreservesTheSingleCallControl"),
    ("phone.transport.v2.EnrolledConnectionRecoveryV2Test", "retryObservationNeedsRecentSameEnrollmentAndFirstSlowOwner"),
    ("sprut.SprutCloudTransportTest", "fourWiredDnsTimeoutsCannotPenalizeReturningWifiOrNewDns"),
)


def check_android(directory):
    counts, _ = prior.check_android(directory)
    prior.require(counts["tests"] >= 3478, "Incomplete Android suite")
    passed = {(case.get("classname"), case.get("name"))
              for path in directory.glob("TEST-*.xml") for case in ET.parse(path).getroot().findall("testcase")}
    missing = [(cls, name) for cls, name in NEW_ANDROID_TESTS
               if ("dezz.status.widget." + cls, name) not in passed]
    prior.require(not missing, "Required KX11 scenarios absent: " + str(missing))
    print("Android regressions verified", counts)


if __name__ == "__main__":
    check_android(Path(sys.argv[1]))
