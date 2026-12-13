"""Exercise the live balloon callbacks without observing or reading a display."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from test_turn_command_freshness import SOURCES, ROOT


REPLAY = r"""package ru.natro.navigation;
import android.os.SystemClock;
import com.yandex.navikit.resources.ResourceId;
import com.yandex.navikit.ui.balloons.BalloonFactory;
import com.yandex.navikit.ui.guidance.context.Turn;
import java.util.Arrays;
import org.json.JSONObject;

public class DirectTurnReplay {
    final Object window = new Object();
    final FreshnessReplay.Factory factory = new FreshnessReplay.Factory();
    final BalloonFactory wrapped;
    final String identity = "maneuver:3:11:0:RIGHT";
    final String next = "maneuver:3:12:0:RIGHT";

    DirectTurnReplay(boolean commandsOnly) {
        wrapped = (BalloonFactory) (commandsOnly ? StockTurnTextures.wrapFactory(window, factory)
                : StockTurnTextures.replayLegacyFactory(window, factory));
        SystemClock.now = 10000;
        CommandsReplay.setup();
        StockTurnTextures.resetDirect(3);
    }

    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static NavigatorStatePublisher.RouteTurnFrame turn(int index) {
        NavigatorStatePublisher.RouteTurnFrame t = new NavigatorStatePublisher.RouteTurnFrame();
        t.routeSegmentIndex = index;
        t.action = "RIGHT";
        return t;
    }

    Turn create(boolean combined) {
        Turn owner = combined ? wrapped.createLaneAndManeuverBalloonView(false)
                : wrapped.createManeuverBalloonView();
        if (combined) owner.setItems(Arrays.asList(new CommandsReplay.Lane(), new CommandsReplay.Lane()));
        else owner.setManeuverImage(new ResourceId("context_ra_turn_right"));
        owner.setNextRoadName("First road");
        owner.setDistance("90", "м");
        return owner;
    }

    String active() {
        return StockTurnTextures.directCard(window, 3, identity, 90, 130, "First road", SystemClock.now);
    }

    PrimaryTurnSample sample(int segment) {
        return StockTurnTextures.directSample(window, 3, turn(segment), SystemClock.now);
    }

    void noGraphics(boolean combined) throws Exception {
        Turn owner = create(combined);
        if (combined) factory.combined.laneView.children.clear();
        JSONObject live = new JSONObject(active());
        JSONObject main = live.getJSONObject("main");
        check(live.getString("maneuverIdentity").equals(identity) && live.getBoolean("visible"), "identity");
        check(main.getString("distance").equals("90") && main.getString("nextRoad").equals("First road"), "live data");
        check(main.getJSONArray("lanes").length() == (combined ? 2 : 0), "original lane command");
        check(sample(11) == null && factory.combined.textures == 0 && factory.single.textures == 0, "no texture needed");
        owner.createTexture();
        check(StockTurnTextures.forWindow(window).isEmpty() && sample(11)==null && !active().isEmpty(),
                "production hook must not retain tablet artwork");
        owner.setDistance("130", "м");
        check(active().isEmpty(), "same road and owner cannot publish future distance");
        check(!StockTurnTextures.directCard(window, 3, next, 130, -1, "First road", SystemClock.now).isEmpty(),
                "valid future command becomes current");
        check(StockTurnTextures.directCard(window, 3, identity, 130, -1, "First road", SystemClock.now).isEmpty(),
                "one distance callback cannot be assigned twice");
    }

    void originalArtwork() {
        Turn owner = create(false);
        owner.createTexture();
        check(!active().isEmpty() && sample(11) != null && sample(12) == null, "exact route placement");
        check(sample(11).texture.bitmap == StockTurnTextures.forWindow(window).get(0).bitmap, "original bitmap");
        SystemClock.now += 100;
        owner.setDistance("80", "м");
        check(sample(11) == null, "mutation invalidates former selection immediately");
        String live = StockTurnTextures.directCard(window, 3, identity, 80, 130, "", SystemClock.now);
        check(!live.isEmpty() && sample(11) == null, "new command needs no outdated graphic");
        owner.createTexture();
        StockTurnTextures.directCard(window, 3, identity, 80, 130, "", SystemClock.now);
        check(sample(11) != null, "new original artwork available");
        StockTurnTextures.clearWindow(window);
        check(sample(11) == null, "detach");
    }

    void guards() {
        Turn single = create(false);
        check(!active().isEmpty(), "first matched");
        check(StockTurnTextures.directCard(window,3,identity,90,94,"First road",SystemClock.now).isEmpty(),
                "close same-name competitor");
        check(StockTurnTextures.directCard(window,3,identity,90,130,"Other road",SystemClock.now).isEmpty(),
                "contradictory road");
        check(StockTurnTextures.directCard(new Object(),3,identity,90,130,"",SystemClock.now).isEmpty(),
                "wrong map owner");
        Turn combined = create(true);
        check(active().isEmpty(), "two plausible owners");
        combined.setDistance("130","м");
        check(!active().isEmpty(), "unique current command");
        SystemClock.now += 1600;
        check(active().isEmpty(), "expired");
        single.setDistance("90","м");
        single.createTexture();
        check(!active().isEmpty() && sample(11)!=null, "current route");
        StockTurnTextures.resetDirect(4);
        String changed="maneuver:4:11:0:RIGHT";
        check(active().isEmpty() && sample(11)==null, "old epoch");
        check(StockTurnTextures.directCard(window,4,changed,90,130,"",SystemClock.now).isEmpty(), "prior command");
        single.setDistance("90","м");
        check(!StockTurnTextures.directCard(window,4,changed,90,130,"",SystemClock.now).isEmpty(), "new setter");
        check(StockTurnTextures.directSample(window,4,turn(11),SystemClock.now)==null,"prior artwork");
        single.createTexture();
        StockTurnTextures.directCard(window,4,changed,90,130,"",SystemClock.now);
        check(StockTurnTextures.directSample(window,4,turn(11),SystemClock.now)!=null,"same text redrawn");
    }

    void equivalentOwners() throws Exception {
        Turn first = create(false);
        first.createTexture();
        FreshnessReplay.Factory secondFactory = new FreshnessReplay.Factory();
        BalloonFactory other = (BalloonFactory) StockTurnTextures.replayLegacyFactory(window, secondFactory);
        Turn second = other.createManeuverBalloonView();
        second.setManeuverImage(new ResourceId("context_ra_turn_right"));
        second.setNextRoadName("First road");
        SystemClock.now += 50;
        second.setDistance("90","м");
        second.createTexture();
        JSONObject live = new JSONObject(active());
        check(live.getLong("sourceAgeMs") == 50, "oldest timestamp of equal complete commands");
        check(sample(11) == null, "equal commands do not pick one artwork owner");
        second.setManeuverImage(new ResourceId("context_ra_turn_left"));
        check(active().isEmpty(), "conflicting images must not be resolved by callback order");
        second.setDistance("130","м");
        check(!active().isEmpty() && sample(11) != null, "one compatible owner again");
    }

    void otherCompetitor() {
        Turn first = create(false);
        first.setDistance("100", "м");
        check(StockTurnTextures.directCard(window,3,identity,104,109,98,"First road",SystemClock.now).isEmpty(),
                "a closer competitor to the displayed number is still ambiguous");
        check(!StockTurnTextures.directCard(window,3,identity,104,109,80,"First road",SystemClock.now).isEmpty(),
                "the rounded current command is unique");
    }

    void sourcePool() {
        Turn live = create(false);
        check(!active().isEmpty(), "first selected owner");
        java.util.ArrayList<Turn> others = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) {
            BalloonFactory another = (BalloonFactory) StockTurnTextures.replayLegacyFactory(
                    window, new FreshnessReplay.Factory());
            others.add(another.createManeuverBalloonView());
        }
        live.setDistance("90", "м");
        check(!active().isEmpty(), "extra owners cannot evict the selected direct command");
        check(StockTurnTextures.directCard(window, 3, "maneuver:2:11:0:RIGHT", 90, 130, "", SystemClock.now).isEmpty(),
                "current call cannot consume previous route identity");
    }

    void localized() {
        check(TurnCommandDistance.matches("90", "м", 94, 130), "rounded metres");
        check(TurnCommandDistance.matches("90 м", "", 90, -1), "embedded unit");
        check(TurnCommandDistance.matches("1\u202f200 м", "", 1200, 1300), "group separator");
        check(TurnCommandDistance.matches("1,2\u00a0км", "", 1212, 1300), "decimal comma");
        check(TurnCommandDistance.matches("1.20", "km", 1205, 1300), "kilometre hundredths");
        check(!TurnCommandDistance.matches("1.20", "km", 1212, -1), "different precision");
        check(!TurnCommandDistance.matches("1.2", "km", 1212, 1230), "rounded neighbours");
        check(!TurnCommandDistance.matches("130", "м", 90, 130), "wrong distance");
        for (String invalid : new String[]{"", "123", "4 м 90 м", "-90 м", "90 km/h", "90 mi", "9e1 м"})
            check(!TurnCommandDistance.matches(invalid, "", 90, -1), "invalid distance " + invalid);
    }

    public static void main(String[] args) throws Exception {
        DirectTurnReplay replay = new DirectTurnReplay(args[0].equals("single") || args[0].equals("combined"));
        switch (args[0]) {
            case "single": replay.noGraphics(false); break;
            case "combined": replay.noGraphics(true); break;
            case "graphics": replay.originalArtwork(); break;
            case "guards": replay.guards(); break;
            case "localized": replay.localized(); break;
            case "equivalent": replay.equivalentOwners(); break;
            case "other": replay.otherCompetitor(); break;
            case "pool": replay.sourcePool(); break;
            default: throw new AssertionError();
        }
    }
}
"""


class DirectTurnCommandTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        jar = os.environ.get('JSON_JAR', '')
        if not Path(jar).is_file():
            raise unittest.SkipTest('Set JSON_JAR to the org.json dependency')
        cls.temp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.temp.cleanup)
        out = Path(cls.temp.name)
        sources = dict(SOURCES)
        sources['ru/natro/navigation/DirectTurnReplay.java'] = REPLAY
        paths = []
        for name, body in sources.items():
            path = out / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(body)
            paths.append(str(path))
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
        mod = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'
        production = ['StockTurnTextures', 'StockManeuverCommands', 'PrimaryTurnSample',
                      'ManeuverDestinationVisibility', 'TurnCommandDistance', 'CommandResources']
        subprocess.run(compiler + ['-cp', jar, '-d', str(out), *paths,
                                   *[str(mod / (name + '.java')) for name in production]], check=True)
        cls.classpath = str(out) + os.pathsep + jar

    def replay(self, name):
        subprocess.run(['java', '-cp', self.classpath, 'ru.natro.navigation.DirectTurnReplay', name], check=True)

    def test_direct_command_without_texture(self):
        self.replay('single')

    def test_direct_lanes_without_layout_or_texture(self):
        self.replay('combined')

    def test_direct_sample_rejects_stale_artwork(self):
        self.replay('graphics')

    def test_direct_command_rejects_ambiguous_stale_and_prior_route(self):
        self.replay('guards')

    def test_direct_distance_rounding_and_units(self):
        self.replay('localized')

    def test_direct_identical_commands_do_not_select_an_artwork_owner(self):
        self.replay('equivalent')

    def test_direct_rounded_distance_excludes_both_neighbours(self):
        self.replay('other')

    def test_direct_command_retains_current_owner_in_full_pool(self):
        self.replay('pool')
