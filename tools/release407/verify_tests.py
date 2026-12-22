"""Require previous release checks and projected turn placement on both displays."""
from pathlib import Path
import sys
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release406 import verify_tests as previous

prior = previous.prior
REQUIRED_REGRESSION_TESTS = previous.REQUIRED_REGRESSION_TESTS + (
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_407_requires_stable_406_and_new_bridge",
    "test_turn_perspective.TurnPerspectiveTest.test_projection_and_lane_handoff",
    "test_hud_joint.JointPlacementTest.test_first_image_rechecks_room_before_use",
    "test_lane_placement_invalidation.LanePlacementInvalidationTest.test_updates_and_uploads_defer_to_complete_renderer_pass",
)
NEW_ANDROID_TESTS = previous.NEW_ANDROID_TESTS + (
    ("backup.BackupDefaultsMigrationTest", "restores406AndOlderDefaultsOn407WithoutMutatingRejectedSnapshots"),
)


def check_android(directory):
    counts, _ = prior.check_android(directory)
    prior.require(counts["tests"] >= 3437, "Incomplete Android suite")
    passed = {(case.get("classname"), case.get("name"))
              for path in directory.glob("TEST-*.xml") for case in ET.parse(path).getroot().findall("testcase")}
    missing = [(cls, name) for cls, name in NEW_ANDROID_TESTS
               if ("dezz.status.widget." + cls, name) not in passed]
    prior.require(not missing, "Required KX11 scenarios absent: " + str(missing))
    print("Android regressions verified", counts)


if __name__ == "__main__":
    check_android(Path(sys.argv[1]))
