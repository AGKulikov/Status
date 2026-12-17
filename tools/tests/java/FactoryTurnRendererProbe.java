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
 * Optional test, outside APK source sets. Uses only synthetic inputs on the 3.8.6
 * Java renderer. Run the separate Natro-Yandex-factory-tests.zip harness first
 * (synthetic getters, no device or native routing).
 * From the extracted harness directory with Bash and JDK 21:
 *
 * bash run.sh /absolute/path/to/Navigator-30.3.0-Natro-3.8.6-unsigned.apk
 * REPO=/absolute/path/to/Status
 * NAV="$REPO/navigator-mod/src/main/java/ru/natro/navigation"
 * cd f_work
 * R="$(realpath ../f_robo)"
 * Y="$(realpath ../f_build/stock/classes.jar):$(realpath ../f_build/stock/constraintlayout-core.jar):$(realpath ../f_build/out)"
 * mkdir -p probe
 * java com.sun.tools.javac.Main -proc:none -cp "cls:$Y:$(cat "$R/classpath")" -d probe \
 *   "$NAV"/{FactoryTurnArtwork,FactoryTurnRenderer,NavigationMapProfile,ReflectMethods,MapOverlayPlacementCoordinator,TurnBalloonLayout,LaneGuidanceAppearance}.java \
 *   "$REPO/tools/tests/java/FactoryTurnRendererProbe.java"
 * EXTRA_CP="$R/apkcfg:$PWD/probe:$PWD/cls:$Y" bash "$R/launch.sh" ru.natro.navigation.FactoryTurnRendererProbe
 */
@RunWith(local.bench.IsolatedRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 28, manifest = Config.NONE, application = Application.class, qualifiers = "ru-rRU-mdpi")
public class FactoryTurnRendererProbe {
    private static Balloon balloon(boolean combined, int meters) {
        Manoeuvre mm = new Manoeuvre(Action.RIGHT, new LocalizedValue(meters, meters + " м"), "Восточная");
        if (!combined) return Balloon.fromManoeuvre(new ManoeuvreBalloon() {
            @Override public Manoeuvre getManoeuvre() { return mm; }
            @Override public DirectionSign getDirectionSign() { return null; }
        });
        LaneSign lanes = new LaneSign() {
            @Override public List<Lane> getLanes() {
                return List.of(new Lane() {
                    public LaneKind getLaneKind() { return LaneKind.PLAIN_LANE; }
                    public List<LaneDirection> getDirections() { return List.of(LaneDirection.RIGHT90); }
                    public LaneDirection getHighlightedDirection() { return LaneDirection.RIGHT90; }
                });
            }
            @Override public Boolean getAnnotated() { return true; }
        };
        return Balloon.fromManoeuvreWithLaneSign(new ManoeuvreWithLaneSignBalloon() {
            @Override public Manoeuvre getManoeuvre() { return mm; }
            @Override public LaneSign getLaneSign() { return lanes; }
            @Override public DirectionSign getDirectionSign() { return null; }
        });
    }

    @Test public void actualGeometryAndPixels() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        androidx.constraintlayout.widget.R.resources = context.getResources();
        FactoryTurnRenderer renderer = new FactoryTurnRenderer(context);
        DefaultBalloonImageProvider oracle = new DefaultBalloonImageProvider(context);
        MapOverlayPlacementCoordinator coordinator = new MapOverlayPlacementCoordinator();
        coordinator.attach(null, 1920, 720);
        int rendered = 0, same = 0, customized = 0, extensions = 0;
        for (boolean custom : new boolean[]{false, true}) {
            NavigationMapProfile profile = new NavigationMapProfile();
            if (custom) {
                profile.laneGuidanceCardColor = "#FF00BBD0";
                profile.laneGuidanceSignsColor = "#FF882211";
                profile.laneGuidanceBorderWidthPx = 2;
                profile.laneGuidanceBorderColor = "#FFFFFF00";
                profile.laneGuidanceCornerRadiusPx = 8;
            }
            LaneGuidanceAppearance style = new LaneGuidanceAppearance(profile, context);
            for (boolean lanes : new boolean[]{false, true}) for (boolean night : new boolean[]{false, true}) {
                for (int scale : new int[]{100, 125, 75}) {
                    Balloon b = balloon(lanes, 800);
                    FactoryTurnArtwork source = new FactoryTurnArtwork(b, 800);
                    var shapes = renderer.prepare(source, lanes, night, style, scale, coordinator);
                    assertSame(shapes, renderer.prepare(source, lanes, night, style, scale, coordinator));
                    assertEquals(8, shapes.size());
                    var extended = renderer.prepareExtended(coordinator);
                    assertSame(extended, renderer.prepareExtended(coordinator));
                    assertEquals(8, extended.size());
                    var far = renderer.prepareFar(coordinator);
                    assertSame(far, renderer.prepareFar(coordinator));
                    assertEquals(8, far.size());
                    var outer = renderer.prepareOuter(coordinator);
                    assertSame(outer, renderer.prepareOuter(coordinator));
                    assertEquals(8, outer.size());
                    for (var shape : shapes) {
                        Bitmap image = renderer.render(shape);
                        assertEquals(shape.width, image.getWidth());
                        assertEquals(shape.height, image.getHeight());
                        assertNotNull(shape.collisionBody);
                        int[] pixels = new int[shape.width * shape.height];
                        image.getPixels(pixels, 0, shape.width, 0, 0, shape.width, shape.height);
                        int painted = 0, card = 0, border = 0, signs = 0;
                        for (int pixel : pixels) {
                            if (pixel >>> 24 > 128) painted++;
                            if (pixel == 0xff00bbd0) card++;
                            if (pixel == 0xffffff00) border++;
                            if (pixel == 0xff882211) signs++;
                        }
                        assertTrue(painted > 100);
                        if (custom) {
                            assertTrue("missing custom palette " + card + "/" + signs + "/" + border,
                                    card > 100 && signs > 0 && border > 0);
                            customized++;
                        } else {
                            BalloonAnchor anchor = (BalloonAnchor) FactoryTurnRenderer.balloonAnchor(shape.legName);
                            Bitmap other = oracle.createImage(b, anchor, scale / 100f, night).getImage();
                            assertEquals(other.getWidth(), image.getWidth());
                            assertEquals(other.getHeight(), image.getHeight());
                            if (image.sameAs(other)) same++;
                            other.recycle();
                        }
                        var longer = extended.get(shapes.indexOf(shape));
                        assertEquals(shape.legName, longer.legName);
                        assertEquals(0, shape.variant);
                        assertEquals(1, longer.variant);
                        assertEquals(shape.anchorX, longer.anchorX, 0f);
                        assertEquals(shape.anchorY, longer.anchorY, 0f);
                        // Native textures truncate scaled bounds to whole pixels.
                        assertEquals(shape.collisionBody.width(), longer.collisionBody.width(), 1f);
                        assertEquals(shape.collisionBody.height(), longer.collisionBody.height(), 1f);
                        Bitmap alternative = renderer.render(longer);
                        if (shape.legName.endsWith("_CENTER")) {
                            assertTrue(longer.width + longer.height > shape.width + shape.height);
                            assertEquals(longer.width, alternative.getWidth());
                            assertEquals(longer.height, alternative.getHeight());
                            extensions++;
                        } else {
                            assertTrue(image.sameAs(alternative));
                        }
                        var longest = far.get(shapes.indexOf(shape));
                        assertEquals(shape.legName, longest.legName);
                        assertEquals(2, longest.variant);
                        assertEquals(shape.anchorX, longest.anchorX, 0f);
                        assertEquals(shape.anchorY, longest.anchorY, 0f);
                        assertEquals(shape.collisionBody.width(), longest.collisionBody.width(), 1f);
                        assertEquals(shape.collisionBody.height(), longest.collisionBody.height(), 1f);
                        Bitmap third = renderer.render(longest);
                        if (shape.legName.endsWith("_CENTER")) {
                            assertTrue(longest.width + longest.height > longer.width + longer.height);
                            assertEquals(longest.width, third.getWidth());
                            assertEquals(longest.height, third.getHeight());
                        } else {
                            assertTrue(image.sameAs(third));
                        }
                        var fallback = outer.get(shapes.indexOf(shape));
                        assertEquals(3, fallback.variant);
                        assertEquals(shape.legName, fallback.legName);
                        assertEquals(shape.anchorX, fallback.anchorX, 0f);
                        assertEquals(shape.anchorY, fallback.anchorY, 0f);
                        assertEquals(shape.collisionBody.width(), fallback.collisionBody.width(), 1f);
                        assertEquals(shape.collisionBody.height(), fallback.collisionBody.height(), 1f);
                        Bitmap fourth = renderer.render(fallback);
                        if (shape.legName.endsWith("_CENTER")) {
                            assertTrue(fallback.width + fallback.height > longest.width + longest.height);
                            assertEquals(fallback.width, fourth.getWidth());
                            assertEquals(fallback.height, fourth.getHeight());
                            var standard = List.of(shape, longer, longest, fallback);
                            for (int i = 0; i < 3; i++) {
                                int index = 4 + i;
                                var middle = renderer.prepareIntermediate(coordinator, index);
                                assertSame(middle, renderer.prepareIntermediate(coordinator, index));
                                var part = middle.get(shapes.indexOf(shape));
                                assertEquals(index, part.variant);
                                assertEquals(shape.legName, part.legName);
                                assertEquals(shape.anchorX, part.anchorX, 0f);
                                assertEquals(shape.anchorY, part.anchorY, 0f);
                                assertEquals(shape.collisionBody.width(), part.collisionBody.width(), 1f);
                                assertEquals(shape.collisionBody.height(), part.collisionBody.height(), 1f);
                                var low = standard.get(i);
                                var high = standard.get(i + 1);
                                assertEquals((low.width + high.width) / 2f, part.width, 1f);
                                assertEquals((low.height + high.height) / 2f, part.height, 1f);
                                Bitmap extra = renderer.render(part);
                                assertEquals(part.width, extra.getWidth());
                                assertEquals(part.height, extra.getHeight());
                                extra.recycle();
                            }
                        } else {
                            assertTrue(image.sameAs(fourth));
                        }
                        fourth.recycle();
                        third.recycle();
                        alternative.recycle();
                        image.recycle();
                        rendered++;
                    }
                }
            }
        }
        System.out.println("FactoryTurnRenderer rendered=" + rendered + " sameAs=" + same + " customized=" + customized);
        assertEquals(96, extensions);
        assertEquals(192, rendered);
        assertEquals(96, same);
        assertEquals(96, customized);
    }

    @Test public void raisedCornerPreservesEveryBodyPixelAndTip() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        androidx.constraintlayout.widget.R.resources = context.getResources();
        FactoryTurnRenderer renderer = new FactoryTurnRenderer(context);
        MapOverlayPlacementCoordinator map = new MapOverlayPlacementCoordinator(true);
        map.attach(null, 728, 190);
        LaneGuidanceAppearance style = new LaneGuidanceAppearance(new NavigationMapProfile(), context);
        for (boolean night : new boolean[]{false, true}) {
            FactoryTurnArtwork source = new FactoryTurnArtwork(balloon(true, 105), 105);
            int tested = 0;
            for (var stock : renderer.prepare(source, true, night, style, 95, map)) {
                if (!(stock.legName.equals("BOTTOM_LEFT") || stock.legName.equals("BOTTOM_RIGHT"))) continue;
                Bitmap original = renderer.render(stock);
                for (int variant = 12; variant <= 15; variant++) {
                    var slot = stock.raisedCorner(variant, 190);
                    assertNotNull(slot);
                    Bitmap raised = renderer.render(slot);
                    assertEquals(slot.width, raised.getWidth());
                    assertEquals(slot.height, raised.getHeight());
                    float span = stock.anchorY * stock.height - slot.split;
                    assertEquals(stock.anchorX * stock.width + slot.bodyOffset + slot.shear * span,
                            slot.anchorX * slot.width, .001f);
                    assertEquals(slot.split + slot.stretch * span, slot.anchorY * slot.height, .001f);
                    Bitmap before = Bitmap.createBitmap(original, 0, 0, stock.width, slot.split);
                    Bitmap after = Bitmap.createBitmap(raised, slot.bodyOffset, 0, stock.width, slot.split);
                    assertTrue(before.sameAs(after));
                    boolean tail = false;
                    for (int y = slot.split; y < slot.height && !tail; y++)
                        for (int x = 0; x < slot.width; x++)
                            if ((raised.getPixel(x, y) >>> 24) > 128) { tail = true; break; }
                    assertTrue(tail);
                    tested++;
                }
            }
            assertEquals(8, tested);
        }
    }
}
