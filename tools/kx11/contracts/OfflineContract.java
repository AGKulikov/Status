// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.car;

import dezz.status.widget.BrickType;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/** Exercises the real no-SDK implementation and inherited defaults through a recording proxy. */
public final class OfflineContract {
    // Public default-vs-abstract status, declaring type, generic parameters and return types.
    private static final String CAR = "dezz.status.widget.car.CarIntegration";
    private static final String IDS = "java.util.Set<java.lang.String>";
    private static final String BRICK = "dezz.status.widget.BrickType";
    private static final String RESULT = CAR + "$ControlCommandListener";
    private static final Set<String> EXPECTED = Set.of(
        "abstract boolean isBrickSupported(" + BRICK + ")",
        "abstract void setAvailabilityChangedListener(java.lang.Runnable)",
        "abstract void subscribe(" + BRICK + "," + CAR + "$ValueListener)",
        "abstract void unsubscribe(" + BRICK + ")",
        "abstract void subscribeTelemetry(" + IDS + "," + CAR + "$TelemetryListener)",
        "abstract void unsubscribeTelemetry(" + CAR + "$TelemetryListener)",
        "default void subscribeRealtimeTelemetry(" + IDS + "," + CAR + "$RealtimeTelemetryListener)",
        "default void unsubscribeRealtimeTelemetry(" + CAR + "$RealtimeTelemetryListener)",
        "default void requestTelemetryCatalog(" + CAR + "$TelemetryCatalogListener)",
        "default void requestDiagnostics(" + CAR + "$DiagnosticsListener)",
        "default void requestControlCatalog(" + CAR + "$ControlCatalogListener)",
        "default void subscribeControlStates(" + IDS + "," + CAR + "$ControlStateListener)",
        "default void unsubscribeControlStates(" + CAR + "$ControlStateListener)",
        "default void executeControl(dezz.status.widget.car.CarControlCommand," + RESULT + ")",
        "default void selectButtonDriveMode(int,java.util.function.BooleanSupplier," + RESULT + ")",
        "default void restartInfotainment(" + RESULT + ")",
        "default void setStockHudProfileMode(int,boolean," + RESULT + ")",
        "default void stopStockHudProfileModeAutoRepeat(" + RESULT + ")",
        "default void setStockHudDisplayCategory(" + CAR + "$StockHudDisplayCategory,boolean," + RESULT + ")",
        "default void setExternalOverlayListener(" + CAR + "$ExternalOverlayListener)",
        "abstract void shutdown()"
    );

    private static String signature(Method method) {
        if (method.getDeclaringClass() != CarIntegration.class) {
            throw new AssertionError("Unexpected inherited method: " + method);
        }
        return method.toGenericString().replaceFirst("^public ", "").replace(" " + CAR + ".", " ");
    }

    private static void requireExact(Set<String> actual) {
        if (EXPECTED.equals(actual)) return;
        var missing = new TreeSet<>(EXPECTED);
        missing.removeAll(actual);
        var extra = new TreeSet<>(actual);
        extra.removeAll(EXPECTED);
        throw new AssertionError("CarIntegration missing=" + missing + ", unexpected=" + extra);
    }

    private static void denied(String name, Consumer<CarIntegration.ControlCommandListener> call) {
        var results = new ArrayList<Boolean>();
        call.accept((ok, message) -> results.add(!ok && message != null && !message.isBlank()));
        if (!results.equals(List.of(true))) {
            throw new AssertionError(name + " must return one explicit failure, got " + results);
        }
    }

    private static void subscriptions(CarIntegration car, List<String> unexpected) {
        car.setAvailabilityChangedListener(() -> unexpected.add("availability"));
        car.setExternalOverlayListener(visible -> unexpected.add("overlay"));
        for (var type : List.of(BrickType.OUTDOOR_TEMP, BrickType.INDOOR_TEMP)) {
            if (car.isBrickSupported(type)) throw new AssertionError("unexpected support: " + type);
            car.subscribe(type, (brick, value) -> unexpected.add("brick"));
            car.unsubscribe(type);
        }
        CarIntegration.TelemetryListener values = value -> unexpected.add("value");
        CarIntegration.RealtimeTelemetryListener samples = (id, value, t) -> unexpected.add("sample");
        CarIntegration.ControlStateListener controls = state -> unexpected.add("state");
        for (Set<String> ids : List.of(Set.<String>of(), Set.of("bench.unknown", "speed"))) {
            car.subscribeTelemetry(ids, values);
            car.subscribeRealtimeTelemetry(ids, samples);
            car.subscribeControlStates(ids, controls);
        }
        car.unsubscribeControlStates(controls);
        car.unsubscribeRealtimeTelemetry(samples);
        car.unsubscribeTelemetry(values);
        car.setExternalOverlayListener(null);
        car.setAvailabilityChangedListener(null);
        if (!unexpected.isEmpty()) throw new AssertionError("unexpected samples: " + unexpected);
    }

    public static void main(String[] args) {
        var declared = new TreeSet<String>();
        for (Method method : CarIntegration.class.getMethods()) declared.add(signature(method));
        requireExact(declared);
        for (String value : declared) System.out.println("method\t" + value);
        System.out.println("contract.signatures\tСверены сигнатуры всех 21 публичного метода CarIntegration, включая параметры обобщённых типов");

        var called = new TreeSet<String>();
        var offline = new NoCarIntegration();
        var car = (CarIntegration) Proxy.newProxyInstance(CarIntegration.class.getClassLoader(),
                new Class<?>[] {CarIntegration.class}, (proxy, method, params) -> {
                    called.add(signature(method));
                    return method.invoke(offline, params);
                });
        var unexpected = new ArrayList<String>();
        subscriptions(car, unexpected);
        System.out.println("contract.subscriptions\tПри отсутствии SDK подписки не создают ложных показаний и событий доступности");

        var catalogs = new ArrayList<String>();
        car.requestTelemetryCatalog(items -> catalogs.add("metrics=" + items.size()));
        car.requestDiagnostics(items -> catalogs.add("diagnostics=" + items.size()));
        car.requestControlCatalog(items -> catalogs.add("controls=" + items.size()));
        if (!catalogs.equals(List.of("metrics=0", "diagnostics=0", "controls=0"))) {
            throw new AssertionError("Expected one empty response per request: " + catalogs);
        }
        System.out.println("contract.catalogs\tКаталоги телеметрии, управления и диагностика отвечают один раз пустым списком");

        denied("control", result -> car.executeControl(new CarControlCommand(
                "bench.unknown", CarControlCommand.Operation.SET, 0), result));
        denied("drive", result -> car.selectButtonDriveMode(-1, () -> true, result));
        denied("restart", car::restartInfotainment);
        denied("profile", result -> car.setStockHudProfileMode(1, false, result));
        denied("repeat", car::stopStockHudProfileModeAutoRepeat);
        for (var category : CarIntegration.StockHudDisplayCategory.values()) {
            denied(category.name(), result -> car.setStockHudDisplayCategory(category, true, result));
        }
        System.out.println("contract.commands\tКаждая команда без SDK возвращает один отказ с пояснением, включая все категории HUD");

        car.shutdown();
        if (!unexpected.isEmpty()) throw new AssertionError("unexpected callbacks: " + unexpected);
        requireExact(called);
        System.out.println("contract.coverage\tКаждый публичный метод вызван у NoCarIntegration с учётом унаследованных реализаций");
    }
}
