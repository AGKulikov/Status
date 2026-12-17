/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import com.yandex.mapkit.LocalizedValue;
import com.yandex.mapkit.directions.driving.*;
import com.yandex.mapkit.navigation.automotive.layer.*;
import com.yandex.mapkit.navigation.balloons.BalloonAnchor;
import com.yandex.mapkit.styling.automotivenavigation.balloons.DefaultBalloonImageProvider;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.*;

/**
 * Optional API 28 test. Follow FactoryTurnRendererProbe.java and also compile
 * RouteBalloonFactory.java. Instrument the model classes for native handles only.
 * Both renderers use the unmodified MapKit 30.3.0 views and resources.
 */
@RunWith(local.bench.IsolatedRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 28, manifest = Config.NONE, application = Application.class, qualifiers = "ru-rRU-mdpi",
        instrumentedPackages = "com.yandex.mapkit.navigation.automotive.layer")
public class FactoryTurnCaptionProbe {
    private static LaneSign lanes() {
        return new LaneSign() {
            @Override public List<Lane> getLanes() {
                return List.of(lane(LaneDirection.LEFT90), lane(LaneDirection.STRAIGHT_AHEAD),
                        lane(LaneDirection.RIGHT90));
            }
            @Override public Boolean getAnnotated() { return true; }
            private Lane lane(LaneDirection d) {
                return new Lane() {
                    @Override public LaneKind getLaneKind() { return LaneKind.PLAIN_LANE; }
                    @Override public List<LaneDirection> getDirections() { return List.of(d); }
                    @Override public LaneDirection getHighlightedDirection() {
                        return d == LaneDirection.LEFT90 ? d : null;
                    }
                };
            }
        };
    }

    private static DirectionSign sign() {
        return new DirectionSign() {
            @Override public DirectionSignDirection getDirection() { return DirectionSignDirection.LEFT90; }
            @Override public List<DirectionSignItem> getItems() {
                return List.of(DirectionSignItem.fromRoad(new DirectionSignRoad("М-4",
                        new DirectionSignStyle(0xffffffff, 0xff189346))));
            }
        };
    }

    private static Balloon stock(String caption, LaneSign lanes, DirectionSign sign) {
        Manoeuvre turn = new Manoeuvre(Action.LEFT, new LocalizedValue(150, "150 м"), caption);
        return lanes == null ? Balloon.fromManoeuvre(new ManoeuvreBalloon(turn, sign))
                : Balloon.fromManoeuvreWithLaneSign(new ManoeuvreWithLaneSignBalloon(turn, lanes, sign));
    }

    @Test public void streetRowOnReusedFactory() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        androidx.constraintlayout.widget.R.resources = context.getResources();
        var factory = new RouteBalloonFactory();
        var renderer = new FactoryTurnRenderer(context);
        var style = new LaneGuidanceAppearance(new NavigationMapProfile(), context);
        var map = new MapOverlayPlacementCoordinator();
        var oracle = new DefaultBalloonImageProvider(context);
        int pixels = 0, alternatives = 0;
        for (boolean hud : new boolean[]{true, false}) {
            map.attach(null, hud ? 728 : 1920, hud ? 190 : 720);
            for (LaneSign lanes : new LaneSign[]{null, lanes()}) for (boolean night : new boolean[]{true, false}) {
                for (int scale : new int[]{100, 75, 125}) {
                    // Reuse views across visible, absent, signed and visible-again streets.
                    for (String[] test : new String[][]{{"Город", "Город"}, {"", null},
                            {"3-й съезд", "3-й съезд"}, {" \u00a0\u200b\u200e", null},
                            {"", null, "sign"}, {null, null}, {"Речная", "Речная"}}) {
                        DirectionSign sign = test.length == 3 ? sign() : null;
                        Balloon actual = (Balloon) factory.balloon("LEFT", 150, "150 м", test[0], lanes, sign);
                        Balloon expected = stock(test[1], lanes, sign);
                        var shapes = renderer.prepare(new FactoryTurnArtwork(actual, 150),
                                lanes != null, night, style, scale, map);
                        assertEquals(8, shapes.size());
                        for (var shape : shapes) {
                            var anchor = (BalloonAnchor) FactoryTurnRenderer.balloonAnchor(shape.legName);
                            Bitmap reference = oracle.createImage(expected, anchor, scale / 100f, night).getImage();
                            Bitmap image = renderer.render(shape);
                            assertTrue(shape.legName + " caption=" + test[0], reference.sameAs(image));
                            image.recycle();
                            reference.recycle();
                            pixels++;
                        }
                        if (!"".equals(test[0]) || sign != null) continue;
                        for (int i = 1; i <= 11; i++) {
                            var more = i == 1 ? renderer.prepareExtended(map) : i == 2 ? renderer.prepareFar(map)
                                    : i == 3 ? renderer.prepareOuter(map) : renderer.prepareIntermediate(map, i);
                            assertEquals(8, more.size());
                            for (int j = 0; j < 8; j++) {
                                var base = shapes.get(j);
                                var part = more.get(j);
                                assertEquals(i, part.variant);
                                assertEquals(base.legName, part.legName);
                                assertEquals(base.anchorX, part.anchorX, 0f);
                                assertEquals(base.anchorY, part.anchorY, 0f);
                                assertEquals(base.collisionBody.width(), part.collisionBody.width(), 1f);
                                assertEquals(base.collisionBody.height(), part.collisionBody.height(), 1f);
                                Bitmap image = renderer.render(part);
                                assertEquals(part.width, image.getWidth());
                                assertEquals(part.height, image.getHeight());
                                image.recycle();
                                alternatives++;
                            }
                        }
                    }
                }
            }
        }
        System.out.println("FactoryTurnCaption stock=" + pixels + " alternatives=" + alternatives);
    }
}
