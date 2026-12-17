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
        for required in ['GuidanceTurn.select(', '"unavailable".equals(turn.reason)',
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
        self.assertIn('factoryCard.reset();', body('NavigatorStatePublisher.java', 'private void resetCardSources('))
        self.assertIn('resetCardSources();', body('NavigatorStatePublisher.java', 'private boolean updateRoute('))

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
