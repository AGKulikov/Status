// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.car;

import android.content.Context;
import com.ecarx.xui.adaptapi.ECarXCarProxy;
import dezz.status.widget.BrickType;
import dezz.status.widget.ParkingReplay;
import ecarx.car.ECarXCar;
import ecarx.car.hardware.ECarXCarPropertyValue;
import ecarx.car.hardware.annotation.ApiResult;
import ecarx.car.hardware.signal.CarSignalManager.CarSignalEventCallback;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** BENCH-001. Local, read-only fixtures for callbacks, plus a recording HUD sink. */
public final class VehicleReplay {
    private static final int DISPLAY = 29021, IMAGE = 29043, PARKING = 28995;
    private static final int SELECTOR = 31385, RATIO = 31414;
    private static final Set<Integer> WATCHED = Set.of(DISPLAY, IMAGE, PARKING, SELECTOR, RATIO);

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    private static void pass(String name, String detail) {
        System.out.println(name + "\t" + detail);
    }

    private static <T> T take(BlockingQueue<T> queue, String what) throws InterruptedException {
        T result = queue.poll(5, TimeUnit.SECONDS);
        if (result == null) throw new AssertionError("timeout waiting for " + what);
        return result;
    }

    private static final class Recorder implements EcarxSignalFallback.Listener {
        final BlockingQueue<String> received = new LinkedBlockingQueue<>();
        private Integer display, image, parking;
        public void onChannelLost() {
            display = image = parking = null;
            received.add("lost");
        }
        public void onGear(int gear, int actual, boolean manual) {
            received.add("gear=" + EcarxSignalDecoder.gearDisplayName(gear));
        }
        public void onExternalOverlaySignal(int id, int value) {
            switch (id) {
                case DISPLAY -> display = value;
                case IMAGE -> image = value;
                case PARKING -> parking = value;
            }
            received.add(id + "=" + value + "/" +
                    EcarxExternalOverlayPolicy.isActive(display, image, parking));
        }
        public void onHighBeam(int v) { received.add("unexpected light"); }
        public void onAdasCaptureReady(int count, String ids) { received.add("unexpected ADAS"); }
        public void onAdasSignal(int id, String name, int raw) { received.add("unexpected ADAS"); }
        public void onAdasBinarySignal(int id, String name, byte[] raw) { received.add("unexpected ADAS"); }
        void expect(String expected) throws InterruptedException {
            String actual = take(received, expected);
            check(expected.equals(actual), expected + " vs " + actual);
        }
    }

    private static void send(CarSignalEventCallback callback, int property, Object raw) {
        callback.onChangeEvent(new ECarXCarPropertyValue(property, raw));
    }

    private static void signals() throws InterruptedException {
        var manager = ECarXCarProxy.signals;
        var recorder = new Recorder();
        var fallback = new EcarxSignalFallback(new Context(), recorder);
        manager.initial.put(RATIO, 5);
        manager.initial.put(SELECTOR, 3);
        try {
            fallback.updateDemand(true, false, false, true);
            recorder.expect("lost");
            var first = take(manager.registered, "filter");
            check(first.filter().equals(WATCHED), "unexpected IDs " + first.filter());
            var sampled = new HashSet<Integer>();
            for (int i = 0; i < WATCHED.size(); i++) sampled.add(take(manager.reads, "initial read"));
            check(sampled.equals(WATCHED), "initial reads " + sampled);
            recorder.expect("gear=D5");
            pass("signals.boot", "Регистрация и чтение 5 сигналов. При недоступности камеры передача D5 получена");

            var callback = first.callback();
            send(callback, PARKING, 3);
            recorder.expect("28995=3/false");
            send(callback, IMAGE, 1);
            recorder.expect("29043=1/true");
            send(callback, DISPLAY, 3);
            recorder.expect("29021=3/true");
            send(callback, DISPLAY, 8);
            recorder.expect("29021=8/false");
            send(callback, IMAGE, 2);
            recorder.expect("29043=2/false");
            pass("signals.camera", "Камера до первого ответа дисплея, закрытие при активных датчиках и запоздалом режиме изображения");

            send(callback, SELECTOR, "bad sample");
            send(callback, SELECTOR, 1);
            recorder.expect("gear=R");
            send(callback, RATIO, 6);
            recorder.expect("gear=R");
            send(callback, SELECTOR, 0);
            recorder.expect("gear=P");
            pass("signals.gear", "Отброшен нечисловой пакет. R и P имеют приоритет перед номером передачи");

            callback.onErrorEvent(DISPLAY, 1);
            recorder.expect("lost");
            check(take(manager.removed, "old callback") == callback, "old subscription retained");
            var retry = take(manager.registered, "real retry");
            check(retry.callback() != callback && retry.filter().equals(WATCHED), "bad retry");
            send(callback, DISPLAY, 3);
            // A new ratio arrives before the new selector. The fresh display callback is
            // a barrier in the production serial queue, so no wall-clock sleep is needed.
            send(retry.callback(), RATIO, 3);
            send(retry.callback(), DISPLAY, 0);
            String observed = take(recorder.received, "reconnected channel");
            if (observed.equals("gear=P")) {
                recorder.expect("29021=0/false");
                System.out.println("signals.selector_epoch\tSTALE_P");
            } else {
                check(observed.equals("29021=0/false"), "unexpected replay: " + observed);
                pass("signals.selector_epoch", "До нового селектора прежняя передача не выдана");
            }
            send(retry.callback(), SELECTOR, 3);
            recorder.expect("gear=D3");
            pass("signals.retry", "После ошибки ECARX реальный таймер восстановил подписку, старый callback отклонён");

            fallback.updateDemand(false, false, false, true);
            recorder.expect("lost");
            check(take(manager.removed, "second callback") == retry.callback(), "retry retained");
            var camera = take(manager.registered, "camera filter");
            check(camera.filter().equals(Set.of(DISPLAY, IMAGE, PARKING)), "gear still requested");
            send(camera.callback(), SELECTOR, 2);
            send(camera.callback(), DISPLAY, 3);
            recorder.expect("29021=3/true");
            fallback.updateDemand(false, false, false, false);
            recorder.expect("lost");
            check(take(manager.removed, "last callback") == camera.callback(), "leaked subscription");
            pass("signals.release", "Снятие запроса передач сохраняет камеру, затем отключается последний наблюдатель");
        } finally {
            fallback.shutdown();
        }
    }

    private static void hud() {
        var access = new EcarxHudModeAccess(new Context());
        var listener = ECarXCarProxy.listener;
        var root = new ECarXCar();
        var profile = root.settings.profile;
        check(!access.writeHudMode(1).accepted, "no manager");
        listener.onECarXCarServiceConnected(root, null);
        check(!access.writeHudMode(-1).accepted && !access.writeHudMode(4).accepted, "out of range");
        check(profile.requests.isEmpty(), "unexpected command");
        pass("hud.guard", "Без сервиса и за пределами 0…3 запрос режима HUD отклонён до вызова API");

        for (int mode = 0; mode <= 3; mode++) {
            profile.reply = 3 - mode;
            var reply = access.writeHudMode(mode);
            check(reply.accepted && reply.readback == 3 - mode, "readback conflated with request");
        }
        check(profile.requests.equals(List.of(0, 1, 2, 3)), "wrong HUD writes");
        profile.reply = -1;
        var unknown = access.writeHudMode(0);
        check(unknown.accepted && unknown.readback == null, "missing PA");
        profile.status = ApiResult.FAILED;
        profile.reply = 1;
        check(!access.writeHudMode(1).accepted, "false success");
        pass("hud.feedback", "CB33278 и PA33937 проверены раздельно, включая несовпадение, недоступность чтения и отказ");

        profile.offline = true;
        check(!access.writeHudMode(2).accepted, "throwing manager");
        int count = profile.requests.size();
        listener.onECarXCarServiceDeath();
        profile.offline = false;
        profile.status = ApiResult.SUCCEED;
        check(!access.writeHudMode(2).accepted && profile.requests.size() == count, "dead manager");
        listener.onECarXCarServiceConnected(root, null);
        check(access.writeHudMode(2).accepted, "reconnect");
        access.close();
        listener.onECarXCarServiceConnected(root, null);
        check(!access.writeHudMode(2).accepted && profile.requests.size() == count + 1, "closed channel");
        pass("hud.disconnect", "Исключение, потеря и возврат сервиса, запрет записи после закрытия");
    }

    private static void unavailable() {
        CarIntegration car = new NoCarIntegration();
        check(!car.isBrickSupported(BrickType.OUTDOOR_TEMP), "unsupported brick");
        List<String> replies = new ArrayList<>();
        car.requestControlCatalog(values -> replies.add("controls=" + values.size()));
        car.requestTelemetryCatalog(values -> replies.add("telemetry=" + values.size()));
        car.executeControl(new CarControlCommand("bench.unknown", CarControlCommand.Operation.SET, 0),
                (ok, message) -> replies.add("request=" + ok));
        car.setStockHudProfileMode(1, false, (ok, message) -> replies.add("hud=" + ok));
        car.shutdown();
        check(replies.equals(List.of("controls=0", "telemetry=0", "request=false", "hud=false")), "missing SDK");
        pass("car.unavailable", "Без SDK каталоги пусты, команды управления и выбора режима HUD не подтверждаются");
    }

    public static void main(String[] args) throws Exception {
        unavailable();
        hud();
        signals();
        ParkingReplay.run();
    }
}
