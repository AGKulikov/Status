"""Protect the production wiring in addition to the SDK and consumer replays."""
from pathlib import Path
import unittest

NAV = Path(__file__).resolve().parents[2] / 'navigator-mod/src/main/java/ru/natro/navigation'


def body(file, start):
    source = (NAV / file).read_text()
    first = source.index(start)
    start = source.index('{', first)
    level = 1
    for at in range(start + 1, len(source)):
        level += (source[at] == '{') - (source[at] == '}')
        if not level:
            return source[first:at + 1]
    raise ValueError(file)


class DirectGuidanceWiring(unittest.TestCase):
    def test_publisher_drives_both_destinations_without_primary_observer(self):
        src = (NAV / 'NavigatorStatePublisher.java').read_text()
        for removed in ['PrimaryTurnObserver', 'StockTurnTextures.currentCard(', 'PixelCopy',
                        'readStockManeuverCard(', 'StockManeuverCommands.snapshotForDestinations(']:
            self.assertNotIn(removed, src)
        snapshot = body('NavigatorStatePublisher.java', 'private JSONObject buildSnapshot(')
        selected = body('NavigatorStatePublisher.java', 'private Manoeuvre readManoeuvre(')
        self.assertIn('turn.position', selected)
        self.assertIn('turn.annotation', selected)
        self.assertNotIn('getPosition', selected)
        self.assertNotIn('getAnnotation', selected)
        self.assertNotIn('nearest(', snapshot)
        self.assertNotIn('GuidanceTurn.fallback(', snapshot)
        for required in ['GuidanceTurn.select(', 'decision.accept(',
                         'readManoeuvre(turn)', 'routeCard(turn, manoeuvre, routeStatus, annotations, routePosition, lanes,',
                         'frame.bearingDegrees)',
                         '.put("maneuverCardJson", card)']:
            self.assertIn(required, snapshot)
        card = body('NavigatorStatePublisher.java', 'private String routeCard(')
        for required in ['StockManeuverCommands.directSnapshot(', 'StockTurnTextures.directCard(',
                         'factoryCard.update(', 'activeTurnSample = factoryCard.sample', 'directCard.update(',
                         'turn.otherMeters', 'NavigationPositionPolicy.mayUseRoutePosition(',
                         'anchor == null && onRoute && cursor != null && "matched".equals(turn.reason)',
                         'anchor = currentTurnAnchor(identity, cursor, bearingDegrees, turn.manoeuvre)']:
            self.assertIn(required, card)
        self.assertNotIn('StockTurnTextures.directSample(', card)
        self.assertIn('routeActive ? routePosition : null, activeRouteId, onRoute,', snapshot)
        self.assertIn('.checkedAt(frame.sampledAtElapsedMs, SystemClock.elapsedRealtime(), PrimaryTurnSample.FRESH_MS)', snapshot)
        self.assertLess(card.index('factoryCard.update('), card.index('return '))
        # A route loss can be followed by the same turn without an empty frame.
        reconcile = body('NavigatorStatePublisher.java', 'private void scheduleRouteReconcile(')
        for callback in ('onRouteLost', 'onRouteFinished'):
            branch = reconcile.split('"'+callback+'"', 1)[1].split('}', 1)[0]
            self.assertIn('directCard.routeGap();', branch)
            self.assertIn('factoryCard.clearLabels();', branch)
        self.assertLess(card.index('if (!onRoute) factoryCard.clearLabels();'),
                        card.index('factoryCard.update('))
        self.assertIn('factoryCard.reset();', body('NavigatorStatePublisher.java', 'private void resetCardSources('))
        self.assertIn('resetCardSources();', body('NavigatorStatePublisher.java', 'private boolean updateRoute('))

    def test_vehicle_sample_is_shared_and_time_ordered(self):
        publisher = 'NavigatorStatePublisher.java'
        read = body(publisher, 'private SnapshotInputs readSnapshotInputs(')
        progress = body(publisher, 'private RouteProgressSample readRouteProgress(')
        self.assertEqual(1, (read + progress).count('invoke(routePosition, "getPoint")'))
        self.assertIn('readRouteProgress(route, routePosition, matchedPoint)', read)
        self.assertEqual(1, read.count('tryInvoke(location, "getRelativeTime")'))
        self.assertLess(read.index('nativeFixTime = number(tryInvoke(location, "getRelativeTime")'),
                        read.index('fixOrder.accept(onRoute, nativeFixTime)'))
        self.assertLess(read.index('!refresh.takeNewFix(routeEpoch, nativeFixTime)'),
                        read.index('fixOrder.accept(onRoute, nativeFixTime)'))
        self.assertIn('fixOrder.reset();', body(publisher, 'private void resetCardSources('))
        self.assertIn('decision.routeLost();', body(publisher, 'private void scheduleRouteReconcile('))
        self.assertIn('decision.routeFinished(routeEpoch);', body(publisher, 'private void scheduleRouteReconcile('))
        publish = body(publisher, 'private void publishState(')
        self.assertLess(publish.index('if (inputs == null) return;'), publish.index('buildSnapshot('))
        self.assertIn('long snapshotSequence = frame.sampleSequence;', body(publisher, 'private JSONObject buildSnapshot('))
        self.assertIn('finite(bearingDegrees) ? bearingDegrees : Double.NaN',
                      body(publisher, 'static final class NavigationFrame'))
        dispatch = body('NavigationBridgeClient.java', '@Override public void onNavigationState(')
        for target in ('hudMapRenderer', 'clusterMapRenderer'):
            self.assertLess(dispatch.index('inputOrder.accept('), dispatch.index(target + '.updateRoute('))
            self.assertIn(target + '.updateNavigationState(routeEpoch, navigationFrame)', dispatch)
        self.assertIn('clearFix();', body('MapCursorStyler.java', 'void update('))
        self.assertIn('!finite(nextBearingDegrees)', body('MapCursorStyler.java', 'void update('))

    def test_no_display_read_in_command_path(self):
        source = (NAV / 'DirectManeuverCard.java').read_text()
        for file, method in [('StockManeuverCommands.java', 'static String directSnapshot('),
                             ('StockManeuverCommands.java', 'synchronized String directPayload('),
                             ('StockTurnTextures.java', 'private static DirectCandidate directCandidate(')]:
            source += body(file, method)
        for visual in ['getVisibility(', 'getAlpha(', 'getCanBeVisible', 'isViewContentVisible',
                       'getWindow(', 'visible(', 'getText(', 'TextView', 'getPixel(', 'PixelCopy',
                       '.getHeight(', '.getWidth(', 'getChildAt(', 'createTexture(']:
            self.assertNotIn(visual, source)
