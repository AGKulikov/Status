# SPDX-License-Identifier: GPL-3.0-or-later
"""Replay the real WidgetService PHONE snapshot handler, policy and connector values on a JVM."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_map_visibility_recovery import JAVA, method


HARNESS = r"""
import java.util.*;
import androidx.annotation.*;
import dezz.status.widget.integration.*;
import dezz.status.widget.phone.*;
import dezz.status.widget.phone.PhoneDeliveryDiagnostics.Event;

public class PhoneSnapshot {
    static class Setting<T> {
        T v;
        Setting(T value) { v=value; }
        T get() { return v; }
    }
    static class Prefs {
        Setting<Boolean> driverPanelEnabled=new Setting<>(false);
        Setting<Boolean> phoneStatusBarNotificationsEnabled=new Setting<>(false);
        Setting<Boolean> phonePopupNotificationsEnabled=new Setting<>(true);
        Setting<String> phoneStatusBarNotificationFields=new Setting<>("application");
    }
    static class TextUtils { static boolean isEmpty(String s) { return s==null || s.isEmpty(); } }
    static class AutomationContract { static final int SCOPE_DRIVER=1; }
    static class DriverPanelService { static void apply(PhoneSnapshot owner) {} }
    static final int MAX_OBSERVED_PHONE_NOTIFICATIONS=32;
    static final String LATEST="notifications.latest";
    final Map<String,ConnectorValue> phoneStatusValues=new HashMap<>();
    final Set<String> observedPhoneNotificationKeys=new LinkedHashSet<>();
    final List<Event> events=new ArrayList<>();
    Prefs prefs=new Prefs();
    Object binding=new Object(), activePhoneBatteryAlertText, lastForegroundPackage;
    boolean destroyed, phoneAncsReady, allowed=true;
    int deliveries, probes, clears, battery, renders, refreshes;

    void suppressPhoneNotificationsUnlessLockAllows() {}
    void cancelPhoneNotificationQueue(Event e) { events.add(e); }
    void clearPhonePopupNotification() { clears++; }
    void clearPhoneStatusNotification(boolean unused) {}
    boolean phoneNotificationForegroundTrackingNeeded() { return true; }
    void safeCheckForegroundApp(String reason) { probes++; }
    boolean phoneNotificationAllowedByLockState() { return allowed; }
    void tracePhoneArrivalRejection(Event e, ConnectorValue value) { events.add(e); }
    void enqueuePhoneNotification(PhoneStatusBarPolicy.NotificationPresentation p, Set<String> fields) {
        deliveries++;
    }
    void handlePhoneLowBatteryAlert(ConnectorValue value) { battery++; }
    void renderPhoneStatusBricks() { renders++; }
    void updatePhoneIndicators() {}
    void applyBrickVisibility(Object unused) {}
    Object currentBrickSet() { return null; }
    void updateBluetoothStatus() {}
    boolean automaticSurfaceRefreshSuppressed() { return false; }
    void onAutomationStateChanged(int scope, String key) {}
    void schedulePopupRefresh() { refreshes++; }

    METHODS

    static ConnectorValue value(String id, Object raw, boolean available) {
        return ConnectorValue.current(ConnectorType.PHONE, "iphone", id, raw, available,
                true, false, "object", "", Collections.emptyMap());
    }
    void push(ConnectorValue... values) { onPhoneValuesChanged(Arrays.asList(values)); }
    public static void main(String[] args) {
        PhoneSnapshot s=new PhoneSnapshot();
        ConnectorValue none=value(LATEST,null,false);
        ConnectorValue real=value(LATEST,Map.of("uid",7L,"received_at",99L,"application","Mail"),true);
        switch(args[0]) {
            case "empty":
                for(int i=0;i<52;i++)s.push(none,value("notifications.items",List.of(),true));
                assert s.events.isEmpty() && s.probes==0 && s.deliveries==0 : "empty snapshot looks like arrival";
                s.push(real);
                assert s.deliveries==1 && s.probes==1;
                s.push(none,value("battery.level",20,true));
                assert s.phoneStatusValues.get(LATEST).rawValue==null && s.battery==1;
                assert s.probes==1 && s.renders==54 && s.refreshes==54 && s.events.isEmpty();
                s.push(real);
                assert s.events.equals(List.of(Event.REPLAY_SUPPRESSED)) && s.deliveries==1;
                break;
            case "invalid":
                s.push(value(LATEST,null,true));
                s.push(value(LATEST,Map.of("uid",4L),true));
                s.push(value(LATEST,Map.of("uid",5L,"received_at",10L,"application",42),true));
                assert s.events.equals(Collections.nCopies(3,Event.INVALID_PRESENTATION));
                s.allowed=false;
                s.push(real);
                assert s.events.get(3)==Event.LOCK_REJECTED && s.deliveries==0;
                break;
            case "end":
                s.push(real,value("profiles.ancs",true,true));
                assert s.phoneAncsReady && s.deliveries==1;
                s.push(none,value("connected",false,true));
                assert !s.phoneAncsReady && s.clears==1 && s.observedPhoneNotificationKeys.isEmpty();
                assert s.events.equals(List.of(Event.CANCELLED_SESSION));
                s.push(value("connected",false,true),real);
                assert s.clears==2 && s.observedPhoneNotificationKeys.isEmpty() && s.deliveries==1;
                assert s.events.equals(Collections.nCopies(2,Event.CANCELLED_SESSION));
                break;
            default: throw new AssertionError();
        }
    }
}
"""


class PhoneNotificationSnapshotTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        tmp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(tmp.cleanup)
        cls.folder = Path(tmp.name)
        source = (JAVA / 'WidgetService.java').read_text()
        methods = '\n'.join(method(source, 'private void ' + name + '(') for name in (
            'onPhoneValuesChanged', 'rememberPhoneNotificationItems', 'rememberPhoneNotificationKey'))
        (cls.folder / 'PhoneSnapshot.java').write_text(HARNESS.replace('METHODS', methods))
        for name in ('NonNull', 'Nullable'):
            (cls.folder / (name + '.java')).write_text(
                'package androidx.annotation; public @interface ' + name + ' {}')
        files = [JAVA / (path + '.java') for path in (
            'integration/ConnectorType', 'integration/ConnectorValue', 'scenario/Input',
            'phone/AncsProtocol', 'phone/PhoneDeliveryDiagnostics', 'phone/PhoneNotificationFilter', 'phone/PhoneStatusBarPolicy')]
        subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', cls.folder, *files,
                        *cls.folder.glob('*.java')], check=True)

    def replay(self, name):
        subprocess.run(['java', '-ea', '-cp', self.folder, 'PhoneSnapshot', name], check=True)

    def test_empty_snapshot_clears_value_without_arrival_or_replay(self):
        self.replay('empty')

    def test_malformed_payloads_and_lock_rejections_are_still_reported(self):
        self.replay('invalid')

    def test_disconnect_clears_without_stale_reentry(self):
        self.replay('end')
