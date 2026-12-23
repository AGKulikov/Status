"""Require prior checks and 4.1.1 regressions for close turns, cluster recovery, ANCS and settings."""
from pathlib import Path
import sys
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release410 import verify_tests as previous

prior = previous.prior
REQUIRED_REGRESSION_TESTS = tuple(dict.fromkeys(previous.REQUIRED_REGRESSION_TESTS + (
    "test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_replacement_410_classic_keeps_early_le_and_late_progress",
    "test_ancs_c5_priority.AncsC5PriorityReplay.test_field410_catalog_waits_for_busy_slot_without_blocking_ancs",
    "test_compiled_editor_catalog.EditorCatalogTest.test_crash_file_lookup_runs_after_worker_dispatch",
    "test_compiled_editor_catalog.EditorCatalogTest.test_generated_switch_and_dynamic_values",
    "test_guidance_refresh.GuidanceRefreshTest.test_freshness_budget_and_lifecycle",
    "test_map_startup_diagnostics.MapStartupDiagnosticsReplay.test_observation_cannot_gate_presentation",
    "test_map_startup_diagnostics.MapStartupDiagnosticsReplay.test_pixels_lifecycle_disabled_and_stuck_copy",
    "test_music_bootstrap_replay.MusicBootstrapReplayTest.test_replay",
    "test_music_bootstrap_replay.MusicBootstrapReplayTest.test_reply_lifecycle",
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_411_requires_stable_410_and_new_bridge",
    "test_prepared_close_turn.PreparedCloseTurnTest.test_four_short_windows_and_image_conflict",
    "test_prepared_close_turn.PreparedCloseTurnTest.test_only_advance_to_a_close_turn_can_expedite_the_first_pass",
)))
NEW_ANDROID_TESTS = previous.NEW_ANDROID_TESTS + (
    ("RuntimeSnapshotPreferencesTest", "editorOpeningSharesOneYieldAndNeverHoldsStopOrCommit"),
    ("instrument.InstrumentWakeRecoveryTest", "three410ReleasesRecheckTheLiveWindowTwiceWithoutReusing35"),
    ("instrument.InstrumentWakeRecoveryTest", "no410RecheckAfterMissingEvidenceOrVeto"),
    ("instrument.InstrumentWakeRecoveryTest", "no410ResendsOnHealthOrTabsAndOnlyNew35PlusDrawRenewsTheWindow"),
    ("instrument.InstrumentWakeRecoveryTest", "tabReturnWithout35DoesNotStartAVehicleSeries"),
    ("instrument.InstrumentWakeRecoveryTest", "sentRecheckDoesNotMoveTheOriginalDeadline"),
    ("instrument.InstrumentWakeRecoveryTest", "interrupted410RecheckCannotTurnIntoAThirdRequest"),
    ("phone.transport.v2.AndroidCentralRouteTest", "restoredHelperAfter242SplitsOneGapAndStillRequiresProof"),
)


def check_android(directory):
    counts, _ = prior.check_android(directory)
    prior.require(counts["tests"] >= 3501, "Incomplete Android suite")
    passed = {(case.get("classname"), case.get("name"))
              for path in directory.glob("TEST-*.xml") for case in ET.parse(path).getroot().findall("testcase")}
    missing = [(cls, name) for cls, name in NEW_ANDROID_TESTS
               if ("dezz.status.widget." + cls, name) not in passed]
    prior.require(not missing, "Required KX11 scenarios absent: " + str(missing))
    print("Android regressions verified", counts)


if __name__ == "__main__":
    check_android(Path(sys.argv[1]))
