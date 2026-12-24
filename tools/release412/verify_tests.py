"""Require prior checks and 4.1.2 regressions for map startup, turn placement, BLE, media and DNS recovery."""
from pathlib import Path
import sys
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release411 import verify_tests as previous

prior = previous.prior
REQUIRED_REGRESSION_TESTS = tuple(dict.fromkeys(previous.REQUIRED_REGRESSION_TESTS + (
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_412_requires_stable_411_and_new_bridge",
    "test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_replacement_411_two_timed_out_clients_and_late_success",
    "test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_replacement_411_scan_summary_has_no_peer_data",
    "test_map_surface_primer.MapSurfacePrimerTest.test_initial_clear_completion_and_all_native_failure_stages",
    "test_map_visibility_recovery.MapVisibilityRecoveryTests.test_late_egl_clear_after_dispatch_on_both_displays",
    "test_map_visibility_recovery.MapVisibilityRecoveryTests.test_unsent_local_update_is_not_a_producer_frame",
    "test_cluster_cold_lease.ClusterColdLeaseTest.test_stale_callbacks_cannot_destroy_replacement",
    "test_hud_factory_placement.HudFactoryPlacementTest.test_far_signal_rechecks_the_whole_arm_before_revealing_the_texture",
    "test_turn_relocation.TestTurnRelocation.test_relocate_after_callback_once_and_revalidate_every_reservation",
    "test_guidance_refresh.GuidanceRefreshTest.test_freshness_budget_and_lifecycle",
    "test_music_bootstrap_replay.MusicBootstrapReplayTest.test_preparation_preserves_attempt_and_deadline_during_network_loss",
    "test_music_target_selection.MusicTargetSelectionTest.test_cold_target_duplicate_tokens_and_original_boot_owner",
    "test_music_wave_provenance_capture.MusicWaveProvenanceCaptureTest.test_production_capture_keeps_queue_history_separate_from_current_process",
)))
NEW_ANDROID_TESTS = previous.NEW_ANDROID_TESTS + (
    ("RuntimeSnapshotPreferencesTest", "dec24RepeatedStaleMediaWritesSpaceOneCheckpointWithoutDelayingStop"),
    ("phone.transport.v2.AncsConnectionAttemptV2Test", "scanUsesOnlyItsActualUnusedCreditIncludingBothMeasuredJitters"),
    ("phone.transport.v2.AncsConnectionAttemptV2Test", "scannerFailureRestoresOriginalSlotOnceWithoutExtendingSecondDeadline"),
    ("sprut.SprutCloudTransportTest", "dec24OnlyAnIndependentlyRecheckedBoundWifiMaySurviveEthernetHandover"),
    ("sprut.SprutCloudTransportTest", "dec24WifiReturnDuringInspectionDiscardsStaleWiredSample"),
    ("sprut.SprutDnsRecoveryControllerTest", "dec24DuplicateHintsCannotCutShortBoundWifiRecheck"),
)


def check_android(directory):
    counts, _ = prior.check_android(directory)
    prior.require(counts["tests"] >= 3507, "Incomplete Android suite")
    passed = {(case.get("classname"), case.get("name"))
              for path in directory.glob("TEST-*.xml") for case in ET.parse(path).getroot().findall("testcase")}
    missing = [(cls, name) for cls, name in NEW_ANDROID_TESTS
               if ("dezz.status.widget." + cls, name) not in passed]
    prior.require(not missing, "Required KX11 scenarios absent: " + str(missing))
    print("Android regressions verified", counts)


if __name__ == "__main__":
    check_android(Path(sys.argv[1]))
