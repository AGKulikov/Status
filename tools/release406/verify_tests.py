"""Require previous release gates and the 4.0.5 drive regression scenarios."""
from pathlib import Path
import sys
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release405 import verify_release_summary_405 as prior

REQUIRED_REGRESSION_TESTS = prior.REQUIRED_REGRESSION_TESTS + (
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_406_requires_stable_405_and_new_bridge",
    "test_instrument_wake_ownership.InstrumentColdSnapshotTest.test_prepared_dim_rechecks_expired_vacancy_without_another_wake",
    "test_ancs_routine_invalid_handle.InvalidRoutineHandleTest.test_stale_completed_and_repeated_c4_callbacks",
    "test_ancs_c5_priority.AncsC5PriorityReplay.test_field405_preserves_89_followers_and_priority",
    "test_ancs_c5_priority.AncsC5PriorityReplay.test_field405_bounded_catalog_recovery_or_teardown",
    "test_ancs_c5_priority.AncsC5PriorityReplay.test_field405_protects_sync_boundary",
    "test_ancs_c5_priority.AncsC5PriorityReplay.test_priority_after_recovery_cannot_inherit_rejections",
    "test_guidance_turn.GuidanceTurnTest.test_guidance_selection",
    "test_route_turn_progress.RouteTurnProgressTest.test_crossings_and_15km",
    "test_navigation_gap_opt_in.NavigationGapOptInTest.test_live_toggle_and_stale_sender",
    "test_maneuver_gap_reporter.ManeuverGapTest.test_producer_and_opt_in",
    "test_journal_retention.JournalRetentionTest.test_maneuverGapSurvivesOrdinaryRotation",
    "test_journal_retention.JournalRetentionTest.test_maneuverGapPrivacyAndBudgets",
)

NEW_ANDROID_TESTS = (
    ("phone.transport.v2.CarRemoteFrameQueueV1Test", "providerStaysAheadOfSyncDuringPauseAndPressure"),
    ("phone.transport.v2.CarRemoteFrameQueueV1Test", "expiryDoesNotLoseLaterResultsOrFreshCatalog"),
    ("phone.transport.v2.CarRemoteFrameQueueV1Test", "commandIsNeverARetryableCatalogRecord"),
    ("instrument.InstrumentWakeRecoveryTest", "prepared405RecheckSharesColdBudgetAndRequiresOwnAck"),
    ("instrument.InstrumentWakeRecoveryTest", "prepared405NeverSurvivesRevocationOrFailedSecondRead"),
    ("phone.transport.v2.AndroidCentralRouteTest", "invalidC4RediscoveryRenewsProofAndRequiresAllSubscriptions"),
    ("phone.transport.v2.AndroidCentralRouteTest", "invalidC4CannotRefillFromMissingHelperOrServiceChanged"),
    ("phone.transport.v2.AndroidCentralRouteTest", "invalidC4RecoveryStopsForTimeoutRadioOffAndDisconnect"),
    ("phone.transport.v2.AndroidCentralRouteTest", "invalidC4RefusalAndRecheckDoNotRenewRediscovery"),
    ("backup.BackupDefaultsMigrationTest", "restores405AndOlderDefaultsOn406WithoutMutatingRejectedSnapshots"),
    ("launcher.MediaAutoResumeWifiTest", "confirmedLossAndReturnCanReuseNetworkIdAndPendingProbe"),
    ("launcher.MediaAutoResumeWifiTest", "rearmingAfterLostDispatchDoesNotInheritExhaustedProbeBudget"),
    ("launcher.MediaAutoResumeWifiTest", "wifiLostAtDispatchGetsOneBoundedBurstWithoutAnotherNetworkEvent"),
    ("launcher.MediaAutoResumeWifiTest", "wifiRestoredDuringPreparationReportsWaitExactlyOnce"),
    ("sprut.SprutDnsRecoveryTest", "wifiRetrySucceedsAfterEthernetDnsFailureBeforeRetiredWifiFails"),
)


def check_android(directory):
    counts, _ = prior.check_android(directory)
    passed = {(case.get("classname"), case.get("name"))
              for path in directory.glob("TEST-*.xml") for case in ET.parse(path).getroot().findall("testcase")}
    missing = [(cls, name) for cls, name in NEW_ANDROID_TESTS
               if ("dezz.status.widget." + cls, name) not in passed]
    prior.require(not missing, "Required KX11 scenarios absent: " + str(missing))
    print("Android regressions verified", counts)


if __name__ == "__main__":
    check_android(Path(sys.argv[1]))
