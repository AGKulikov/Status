"""Require previous release checks and projected turn placement on both displays."""
from pathlib import Path
import sys
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release407 import verify_tests as previous

prior = previous.prior
REQUIRED_REGRESSION_TESTS = tuple(dict.fromkeys(previous.REQUIRED_REGRESSION_TESTS + (
    "test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_publication_disconnect_22",
    "test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_replacement_407_actual_late_callback",
    "test_ancs_c5_priority.AncsC5PriorityReplay.test_standalone_state_has_one_cooldown_and_latest_wins",
    "test_ancs_routine_invalid_handle.InvalidRoutineHandleTest.test_stale_completed_and_repeated_c4_callbacks",
    "test_guidance_refresh.GuidanceRefreshTest.test_artwork_only_follows_an_admitted_snapshot_to_the_same_endpoint",
    "test_guidance_refresh.GuidanceRefreshTest.test_freshness_budget_and_lifecycle",
    "test_guidance_refresh.GuidanceRefreshTest.test_snapshot_submitted_before_rendering_and_order_fence_retained",
    "test_hud_centre_strip.HudCentreStripTest.test_lane_centre_strip_preserves_anchor_and_all_guards",
    "test_hud_side_corridor.HudSideCorridorTest.test_hud_only_guards_body_and_full_arm_until_publication",
    "test_hud_side_corridor.HudSideCorridorTest.test_wide_cluster_guards_body_and_full_arm_only_for_combined_sign",
    "test_music_bootstrap_replay.MusicBootstrapReplayTest.test_replay",
    "test_music_bootstrap_replay.MusicBootstrapReplayTest.test_reply_lifecycle",
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_408_requires_stable_407_and_new_bridge",
)))
NEW_ANDROID_TESTS = previous.NEW_ANDROID_TESTS + (
    ("backup.BackupDefaultsMigrationTest", "restores407AndOlderDefaultsOn408WithoutMutatingRejectedSnapshots"),
    ("DriverHomeWindowTest", "dec22SilentMapNeedsFreshIndependentFramesAndCannotExtendFocus"),
    ("launcher.MediaAutoResumeWifiTest", "firstColdWaitCanObserveWifiWithoutAnyNetworkCallback"),
    ("sprut.SprutCloudTransportTest", "validationDuringBlockedEthernetOnlyAdvancesWifiInspection"),
    ("instrument.InstrumentWakeRecoveryTest", "interrupted407DiscardsEveryOldResultAndRequiresNewIndependentVacancy"),
    ("RuntimeSnapshotPreferencesTest", "longNavigationAndMediaWritesSpaceBackgroundWorkAndKeepNewestOnly"),
    ("diagnostics.MusicWaveRecoveryTest", "dec22WifiAlreadyValidatedAtFirstSampleDoesNotProveOnline"),
)


def check_android(directory):
    counts, _ = prior.check_android(directory)
    prior.require(counts["tests"] >= 3460, "Incomplete Android suite")
    passed = {(case.get("classname"), case.get("name"))
              for path in directory.glob("TEST-*.xml") for case in ET.parse(path).getroot().findall("testcase")}
    missing = [(cls, name) for cls, name in NEW_ANDROID_TESTS
               if ("dezz.status.widget." + cls, name) not in passed]
    prior.require(not missing, "Required KX11 scenarios absent: " + str(missing))
    print("Android regressions verified", counts)


if __name__ == "__main__":
    check_android(Path(sys.argv[1]))
