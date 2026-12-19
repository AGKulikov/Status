"""Replay native commands through the production route selector and both Natro parsers.

The fixture provides a clock and native views. There is no map surface, bitmap or
pixel observer on this classpath. Drawing on KX11 requires a separate field check.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from test_stock_maneuver_commands import ROOT, SOURCES


REPLAY = r"""
package ru.natro.navigation;

import android.os.SystemClock;
import dezz.status.widget.navigation.StockManeuverCardState;
import java.util.Arrays;
import org.json.JSONObject;

public final class DirectCardConsumerReplay {
    private static final String CURRENT = "maneuver:3:11:0:RIGHT";
    private static final String NEXT = "maneuver:3:12:0:RIGHT";
    private static final String REROUTED = "maneuver:4:11:0:RIGHT";
    private static final String ARROW = "context_ra_turn_right";
    private final DirectManeuverCard selector = new DirectManeuverCard();

    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private String update(long epoch, String identity, int meters, int nextMeters, String map) {
        return selector.update(epoch, identity, meters, nextMeters, meters + " м",
                StockManeuverCommands.directSnapshot(epoch), map, SystemClock.now);
    }

    private static void checkBoth(String raw, long epoch, String identity, int meters, boolean lanes)
            throws Exception {
        JSONObject card = new JSONObject(raw);
        check(card.getLong("routeEpoch") == epoch, "unexpected route epoch");
        check(card.getBoolean("visible"), "producer hid current turn at " + meters);
        check(card.getString("maneuverIdentity").equals(identity), "producer changed turn");
        String root = new JSONObject().put("maneuverIdentity", identity)
                .put("maneuverCardJson", raw).toString();
        // Only one destination has room for a second sign. Both must keep the main card.
        String routed = new JSONObject(ManeuverDestinationVisibility.apply(root, identity, ""))
                .getString("maneuverCardJson");
        for (String destination : new String[]{"hud", "cluster"}) {
            StockManeuverCardState state = StockManeuverCardState.parse(routed, epoch, true, destination);
            check(state.hasMain(), destination + " rejected the main card at " + meters);
            check(state.distance.equals(meters + " м"), destination + " stale distance " + state.distance);
            check(state.nextRoad.equals("Еринское ш."), destination + " lost road");
            if (lanes) {
                check(state.lanes.size() == 2 && !state.imageVisible, destination + " lost lane group");
                for (StockManeuverCardState.Lane lane : state.lanes) {
                    check(lane.highlighted.equals(ARROW) && lane.width > 0 && lane.height > 0,
                            destination + " invalid native lane");
                }
            } else {
                check(state.imageVisible && state.image.equals(ARROW), destination + " lost resource");
            }
        }
    }

    private static void checkHidden(String raw, long epoch) throws Exception {
        check(!new JSONObject(raw).getBoolean("visible"), "producer reused an unrelated command");
        for (String destination : new String[]{"hud", "cluster"}) {
            check(StockManeuverCardState.parse(raw, epoch, true, destination) == StockManeuverCardState.HIDDEN,
                    destination + " did not clear obsolete data");
        }
    }

    private void hiddenTransition() throws Exception {
        CommandsReplay.setup();
        checkBoth(update(3, CURRENT, 600, 900, ""), 3, CURRENT, 600, false);
        CommandsReplay.owner.isViewContentVisible = false;
        CommandsReplay.owner.visibility = 8;
        CommandsReplay.activity.window.root.visibility = 8;
        // No new fixed command for 22 seconds. The route keeps supplying live distances.
        for (int tick = 1; tick <= 44; tick++) {
            SystemClock.now += 500;
            if (tick == 5) CommandsReplay.owner.parent = null;
            int meters = 600 - 5 * tick;
            checkBoth(update(3, CURRENT, meters, meters + 300, ""), 3, CURRENT, meters, false);
        }
        CommandsReplay.owner.isViewContentVisible = true;
        CommandsReplay.owner.visibility = 0;
        CommandsReplay.activity.window.root.visibility = 0;
        CommandsReplay.owner.parent = CommandsReplay.activity.window.root;
        SystemClock.now += 500;
        StockManeuverCommands.onManeuver(CommandsReplay.owner, new CommandsReplay.Description(), "370", "м", null);
        checkBoth(update(3, CURRENT, 370, 670, ""), 3, CURRENT, 370, false);
        CommandsReplay.owner.presenter = new Object();
        StockManeuverCommands.onChanged(CommandsReplay.owner);
        checkHidden(update(3, CURRENT, 365, 665, ""), 3);
    }

    private void repeatedDistance(boolean missingTurn) throws Exception {
        CommandsReplay.setup();
        checkBoth(update(3, CURRENT, 600, 900, ""), 3, CURRENT, 600, false);
        SystemClock.now += 40;
        if (missingTurn) checkHidden(update(3, "", -1, -1, ""), 3);
        SystemClock.now += 40;
        // The consumed command is still fresh and its distance also fits the next turn.
        checkHidden(update(3, NEXT, 600, 900, ""), 3);
        CommandsReplay.send(CommandsReplay.owner);
        checkBoth(update(3, NEXT, 600, 900, ""), 3, NEXT, 600, false);
        StockManeuverCommands.reset(4);
        checkHidden(update(4, REROUTED, 600, 900, ""), 4);
        CommandsReplay.send(CommandsReplay.owner);
        String fresh = update(4, REROUTED, 600, 900, "");
        checkBoth(fresh, 4, REROUTED, 600, false);
        for (String destination : new String[]{"hud", "cluster"}) {
            check(!StockManeuverCardState.parse(fresh, 4, false, destination).visible,
                    destination + " kept a cancelled route");
        }
    }

    private void consecutiveRightTurns() throws Exception {
        repeatedDistance(false);
    }

    private void missingTurnBetweenCommands() throws Exception {
        repeatedDistance(true);
    }

    private void lostThenSameTarget() throws Exception {
        CommandsReplay.setup();
        checkBoth(update(3, CURRENT, 600, 900, ""), 3, CURRENT, 600, false);
        SystemClock.now += 40;
        checkHidden(update(3, "", -1, -1, ""), 3);
        SystemClock.now += 40;
        checkHidden(update(3, CURRENT, 600, 900, ""), 3);
        CommandsReplay.send(CommandsReplay.owner);
        checkBoth(update(3, CURRENT, 600, 900, ""), 3, CURRENT, 600, false);
    }

    private void commandPrecedesGuidance() throws Exception {
        CommandsReplay.setup();
        StockManeuverCommands.onManeuver(CommandsReplay.owner, new CommandsReplay.Description(),
                "2", "м", null);
        checkBoth(update(3, CURRENT, 2, 300, ""), 3, CURRENT, 2, false);
        // The native presenter switches first. This callback cannot describe CURRENT,
        // and it is still the newest unused command when Guidance switches to NEXT.
        StockManeuverCommands.onManeuver(CommandsReplay.owner, new CommandsReplay.Description(),
                "300", "м", null);
        SystemClock.now += 30;
        checkBoth(update(3, CURRENT, 1, 300, ""), 3, CURRENT, 1, false);
        SystemClock.now += 50;
        checkBoth(update(3, NEXT, 300, 700, ""), 3, NEXT, 300, false);
    }

    private void competingRoundedDistances() throws Exception {
        CommandsReplay.setup();
        StockManeuverCommands.onManeuver(CommandsReplay.owner, new CommandsReplay.Description(),
                "100", "м", null);
        String fixed = StockManeuverCommands.directSnapshot(3);
        // The closest rival to 104 is 109. Only the more distant rival at 98
        // is also consistent with the native label of 100 m.
        checkHidden(selector.update(3, CURRENT, 104, 109, 98, "100 м", fixed, "", SystemClock.now), 3);
        checkHidden(selector.update(3, CURRENT, 104, 98, 109, "100 м", fixed, "", SystemClock.now), 3);
        checkBoth(selector.update(3, CURRENT, 104, 109, 90, "100 м", fixed, "", SystemClock.now),
                3, CURRENT, 100, false);
    }

    private static String laneCommand() {
        CommandsReplay.Container view = new CommandsReplay.Container();
        StockManeuverCommands.MapCard commands = new StockManeuverCommands.MapCard();
        commands.observe("setItems", new Object[]{Arrays.asList(
                new CommandsReplay.Lane(), new CommandsReplay.Lane())}, view);
        commands.observe("setNextRoadName", new Object[]{"Еринское ш."}, view);
        commands.observe("setDistance", new Object[]{"90", "м"}, view);
        return StockManeuverCommands.mapCard(commands.directPayload(true), commands.revision(),
                3, CURRENT, commands.distanceUpdatedAtMs(), SystemClock.now, commands.distanceRevision());
    }

    private void nativeLanes() throws Exception {
        StockManeuverCommands.reset(3);
        String map = laneCommand();
        checkBoth(update(3, CURRENT, 90, 180, map), 3, CURRENT, 90, true);
        SystemClock.now += 2000;
        checkBoth(update(3, CURRENT, 70, 160, ""), 3, CURRENT, 70, true);
        checkHidden(update(3, NEXT, 90, 180, map), 3);
    }

    private void matchedRunnerUp() throws Exception {
        CommandsReplay.setup();
        StockManeuverCommands.onManeuver(CommandsReplay.owner, new CommandsReplay.Description(),
                "90", "м", null);
        SystemClock.now += 20;
        // The newer balloon wins. The equally valid fixed command belonged to CURRENT too.
        checkBoth(update(3, CURRENT, 90, 180, laneCommand()), 3, CURRENT, 90, true);
        SystemClock.now += 40;
        checkHidden(update(3, NEXT, 90, 180, ""), 3);
    }

    public static void main(String[] args) throws Exception {
        DirectCardConsumerReplay replay = new DirectCardConsumerReplay();
        DirectCardConsumerReplay.class.getDeclaredMethod(args[0]).invoke(replay);
    }
}
"""


class DirectCardConsumerTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        jar = os.environ.get("JSON_JAR", "")
        if not Path(jar).is_file():
            raise unittest.SkipTest("Set JSON_JAR to the org.json dependency")
        temp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(temp.cleanup)
        out = Path(temp.name)
        paths = []
        for name, body in {**SOURCES, "ru/natro/navigation/DirectCardConsumerReplay.java": REPLAY}.items():
            path = out / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(body, encoding="utf-8")
            paths.append(path)
        navigation = ROOT / "navigator-mod/src/main/java/ru/natro/navigation"
        paths.extend(navigation / (name + ".java") for name in (
            "DirectManeuverCard", "TurnCommandDistance", "CommandResources",
            "StockManeuverCommands", "ManeuverDestinationVisibility",
        ))
        paths.append(ROOT / "app/src/main/java/dezz/status/widget/navigation/StockManeuverCardState.java")
        compiler = ["javac"] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
        subprocess.run(compiler + ["-cp", jar, "-d", out, *paths], check=True)
        cls.classpath = str(out) + os.pathsep + jar

    def replay(self, name):
        subprocess.run(["java", "-cp", self.classpath, "ru.natro.navigation.DirectCardConsumerReplay",
                        name], check=True)

    def test_hidden_transition_twenty_two_seconds_both_consumers(self):
        self.replay("hiddenTransition")

    def test_same_arrow_and_distance_never_rebind_across_turn_or_route(self):
        self.replay("consecutiveRightTurns")

    def test_consumed_command_stays_rejected_across_missing_turn(self):
        self.replay("missingTurnBetweenCommands")

    def test_same_turn_after_loss_needs_new_presenter_command(self):
        self.replay("lostThenSameTarget")

    def test_unused_command_precedes_guidance_by_eighty_milliseconds(self):
        self.replay("commandPrecedesGuidance")

    def test_rounded_distance_ambiguous_with_other_side_of_turn(self):
        self.replay("competingRoundedDistances")

    def test_native_lanes_and_live_distance_without_a_surface(self):
        self.replay("nativeLanes")

    def test_matched_fixed_runner_up_cannot_supply_a_later_turn(self):
        self.replay("matchedRunnerUp")
