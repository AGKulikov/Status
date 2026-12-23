"""Require prior checks and 4.1.0 regressions for cold startup, padding, lane guidance and ANCS."""
from pathlib import Path
import sys
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release409 import verify_tests as previous

prior = previous.prior
REQUIRED_REGRESSION_TESTS = tuple(dict.fromkeys(previous.REQUIRED_REGRESSION_TESTS + (
    "test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_409_classic_hint_then_slow_133_tries_only_exact_active_bond",
    "test_ancs_c5_priority.AncsC5PriorityReplay.test_409_delayed_write_pulse_advances_only_one_fresh_state",
    "test_ancs_c5_priority.AncsC5PriorityReplay.test_409_late_busy_or_absent_pulse_keeps_budget_and_priority",
    "test_journal_retention.JournalRetentionTest.test_lanesPrivacyOrderAndBudgets",
    "test_maneuver_lane_choice.ManeuverLaneChoiceTest.test_lane_choice_and_factory",
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_364_separates_packaging_baseline_from_install_over_reference",
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_410_requires_stable_409_and_new_bridge",
    "test_persistent_card_areas.PersistentCardAreasTest.test_actual_main_card_paint_is_protected_independently_of_map_readiness",
)))
NEW_ANDROID_TESTS = previous.NEW_ANDROID_TESTS + (
    ("ManeuverPaddingEditorTest", "firstEnableInheritsLiveMarginAndProfilesKeepBothDrafts"),
    ("ManeuverPaddingEditorTest", "tightBoundsKeepOnePixelAndNeverBorrowSpaceFromTheOtherAxis"),
    ("RuntimeSnapshotPreferencesTest", "dec23InterleavedFastCommitsDoNotEraseMediaPressureOrDelayStop"),
    ("dim.DimMenuVendorBridgeTest", "onlyActualTabCallbacksWithoutAnotherBlockerProvideTabEvidence"),
    ("dim.DimMenuVendorBridgeTest", "singleColdReadDoesNotStartAnotherPeriodicLoopOrOutrunCancellation"),
    ("hud.ManeuverCardMeasurementTest", "separateInsetsChangeOnlyTheirOwnDimensionAndInvalidateCachedSizes"),
    ("instrument.DimMenuObservationTest", "diagnosticHintRequiresOneUnambiguousMarkerAndDoesNotRevealPid"),
    ("instrument.InstrumentColdWindowQueryTest", "kx11OnlyStrictlyLowerNonBlockingOverlaysCanCoexistWithBothLowerOwners"),
    ("instrument.InstrumentWakeRecoveryTest", "menu409RetainsTheSameConfirmedWindowOnceAcrossTransientNavigation"),
    ("instrument.InstrumentWakeRecoveryTest", "tab409NoReturnWithoutCleanReleaseAndSameLiveOwner"),
    ("instrument.InstrumentWakeRecoveryTest", "incompleteAndOccupied409ReserveLastProbeForFreshLaterHealth"),
    ("instrument.InstrumentWakeRecoveryTest", "secondBoot409RacingReadCanOnlyAskOnceForAnotherFreshRead"),
    ("phone.PhoneStartupWritePolicyTest", "pendingCheckpointCoalescesOrdinaryTrafficButNotReadyOrClear"),
    ("phone.transport.v2.EnrolledConnectionRecoveryV2Test", "classicHintThenSlow133GetsOneShortLeCheckWithoutMovingOtherDeadlines"),
    ("phone.transport.v2.EnrolledConnectionRecoveryV2Test", "firstRetryPresenceDoesNotCrossOwnersEnrollmentsOrActivation"),
)


def check_android(directory):
    counts, _ = prior.check_android(directory)
    prior.require(counts["tests"] >= 3493, "Incomplete Android suite")
    passed = {(case.get("classname"), case.get("name"))
              for path in directory.glob("TEST-*.xml") for case in ET.parse(path).getroot().findall("testcase")}
    missing = [(cls, name) for cls, name in NEW_ANDROID_TESTS
               if ("dezz.status.widget." + cls, name) not in passed]
    prior.require(not missing, "Required KX11 scenarios absent: " + str(missing))
    print("Android regressions verified", counts)


if __name__ == "__main__":
    check_android(Path(sys.argv[1]))
