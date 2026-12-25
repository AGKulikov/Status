"""Require all prior checks and 4.1.3 regressions for camera, cluster, guidance, BLE and background work."""
from pathlib import Path
import sys
from xml.etree import ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from release412 import verify_tests as previous

prior = previous.prior
REQUIRED_REGRESSION_TESTS = tuple(dict.fromkeys(previous.REQUIRED_REGRESSION_TESTS + (
    "test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_413_requires_stable_412_and_new_bridge",
    "test_hud_factory_placement.HudFactoryPlacementTest.test_cluster_transparent_corner_and_hud_camera_at_cursor",
    "test_maneuver_metric_spacing.MetricSpacingTest.test_main_card_and_native_map_receive_the_same_metric_separator",
)))
NEW_ANDROID_TESTS = previous.NEW_ANDROID_TESTS + (
    ("car.GeelyClimateControlReliabilityTest", "replacementAndWatcherPathsCannotConfirmAnObsoleteTarget"),
    ("car.CameraCommandPolicyTest", "missingFeedbackDoesNotReplayASwitchPulse"),
    ("car.CameraCommandPolicyTest", "thirdPhysicalPressDoesNotJoinSecondTimeout"),
    ("hud.HudManeuverDistanceTest", "oneMetricSeparatorForBothCardsWithoutTouchingTheRouteLabel"),
    ("hud.HudManeuverDistanceTest", "actualPixelsKeepLargeDigitsAndSmallerUnitOnSameLine"),
    ("RuntimeSnapshotPreferencesTest", "dec25AlreadyObsoleteMediaSnapshotYieldsOneCheckpoint"),
    ("sprut.SprutCloudTransportTest", "repeatedLongEthernetLookupsCoolDownButWifiCanClaimTheTicket"),
    ("phone.transport.v2.AndroidCentralRouteTest", "missingHelperAfter242AndTwoChangesRetiresOnceAfterQuietDiscovery"),
    ("phone.transport.v2.AndroidCentralRouteTest", "missingServiceAfter242WithoutIndicationKeepsOtherRefusalsSeparate"),
    ("phone.transport.v2.AndroidCentralRouteTest", "repeated242RequiresSlowAbsenceAndCannotOverrideAnotherRefusal"),
    ("instrument.InstrumentWakeRecoveryTest", "update412WithoutTabRequiresIndependentWindowInspection"),
    ("instrument.InstrumentWakeRecoveryTest", "updateWithEarlyPermissionChecksSameWindowOnceAfterDraw"),
    ("instrument.InstrumentWakeRecoveryTest", "updateMustNotRefreshAWindowWithoutEarlyPermission"),
    ("instrument.InstrumentWakeRecoveryTest", "updateCannotOverrideNewPrioritiesOrSpendAnotherLaunchTicket"),
    ("instrument.InstrumentWakeRecoveryTest", "inFlightUpdateOwnerCheckExpiresAndCannotOutliveWithdrawal"),
)


def check_android(directory):
    counts, _ = prior.check_android(directory)
    prior.require(counts["tests"] >= 3521, "Incomplete Android suite")
    passed = {(case.get("classname"), case.get("name"))
              for path in directory.glob("TEST-*.xml") for case in ET.parse(path).getroot().findall("testcase")}
    missing = [(cls, name) for cls, name in NEW_ANDROID_TESTS
               if ("dezz.status.widget." + cls, name) not in passed]
    prior.require(not missing, "Required KX11 scenarios absent: " + str(missing))
    print("Android regressions verified", counts)


if __name__ == "__main__":
    check_android(Path(sys.argv[1]))
