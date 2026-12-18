/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import dezz.status.widget.*;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import dezz.status.widget.shade.SystemShadeSettingsActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.ParameterizedRobolectricTestRunner;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.util.ReflectionHelpers;
import java.io.File;
import java.io.FileOutputStream;
import java.util.*;
import static org.junit.Assert.*;

/** Real activity/view inflation, both settings themes, actual KX11 work area and largest font. */
@RunWith(ParameterizedRobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,qualifiers="w1760dp-h656dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsScreensInteractionTest {
    @ParameterizedRobolectricTestRunner.Parameters(name="{0}-theme{1}")
    public static Collection<Object[]> screens(){
        List<Object[]> result=new ArrayList<>();
        for(Class<? extends Activity> type:Arrays.asList(HudPanelSettingsActivity.class,InstrumentPanelSettingsActivity.class,
                LauncherSettingsActivity.class,PassengerLauncherSettingsActivity.class,MediaPanelSettingsActivity.class,
                NavigationPanelSettingsActivity.class,ClimatePanelSettingsActivity.class,VehicleInfoPanelSettingsActivity.class,
                InformationPanelSettingsActivity.class,DriverPanelSettingsActivity.class,PassengerPanelSettingsActivity.class,
                LauncherShortcutSettingsActivity.class,PanelElementSettingsActivity.class,SystemShadeSettingsActivity.class,
                NavigatorWindowSettingsActivity.class,DriverFavoritesSettingsActivity.class,PassengerFavoritesSettingsActivity.class,
                AllAppsSettingsActivity.class,PassengerAllAppsSettingsActivity.class,PassengerHomeAllAppsSettingsActivity.class,
                FavoriteAppsSettingsActivity.class,
                FavoriteRoutesSettingsActivity.class,DimMenuPanelSettingsActivity.class,VisualBrickEditorActivity.class,
                PopupSettingsActivity.class,PhoneNotificationLayoutEditorActivity.class,dezz.status.widget.shade.SystemShadeEditorActivity.class,
                MqttSettingsActivity.class,HomeAssistantSettingsActivity.class,SprutHubSettingsActivity.class,
                PhoneConnectorSettingsActivity.class,LiveActivityApnsSettingsActivity.class,MediaButtonsSettingsActivity.class,
                ScenarioSettingsActivity.class,IntentScenarioSettingsActivity.class,PhoneNotificationAutomationSettingsActivity.class,
                AutomationSettingsActivity.class,AppSelectionActivity.class))
            for(int theme:new int[]{1,2})result.add(new Object[]{type,theme});
        return result;
    }
    private final Class<? extends Activity> type;
    private final int theme;
    public SettingsScreensInteractionTest(Class<? extends Activity> type,int theme){this.type=type;this.theme=theme;}
    @Test(timeout=30000) public void screenAndRealSectionsRemainUsableAndCancelDoesNotWrite()throws Exception {
        // A marquee intentionally schedules frames forever. Do not auto-advance
        // vsync until it finishes: advance a finite interval for each observation.
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        ReflectionHelpers.setStaticField(CarIntegrations.class,"instance",new NoCarIntegration());
        SettingsAppearance.preferences(RuntimeEnvironment.getApplication()).edit().putInt("theme",theme).putInt("textSp",26).commit();
        android.content.Intent intent=new android.content.Intent(RuntimeEnvironment.getApplication(),type);
        if(type==VisualBrickEditorActivity.class){
            dezz.status.widget.ha.HaBrickConfig fixture=new dezz.status.widget.ha.HaBrickConfig();fixture.id="editor-fixture";fixture.name="Тестовый элемент";
            new dezz.status.widget.ha.HaBrickConfigStore(new Preferences(RuntimeEnvironment.getApplication())).saveMain(Collections.singletonList(fixture));
            intent=VisualBrickEditorActivity.intent(RuntimeEnvironment.getApplication(),VisualBrickEditorActivity.SURFACE_MAIN,fixture.id);
        }
        if(type==PhoneNotificationLayoutEditorActivity.class)
            intent=PhoneNotificationLayoutEditorActivity.intent(RuntimeEnvironment.getApplication(),dezz.status.widget.phone.PhoneNotificationAutomation.OVERLAY_ID);
        try(ActivityController<? extends Activity> controller=Robolectric.buildActivity(type,intent)){
            System.out.println("EDITOR_BEGIN "+type.getSimpleName()+" theme="+theme);
            Activity activity=controller.setup().visible().get();System.out.println("EDITOR_CREATED "+type.getSimpleName());idle();
            View decor=activity.getWindow().getDecorView();measure(decor);idle();measure(decor);System.out.println("EDITOR_MEASURED "+type.getSimpleName());
            assertReadableSwitches(decor);
            SettingsEditSession session=SettingsEditSession.find(activity);assertNotNull("Every layout editor has a draft",session);
            android.content.SharedPreferences disk=activity.createDeviceProtectedStorageContext().getSharedPreferences(activity.getPackageName()+"_preferences",0);
            Map<String,?> before=disk.getAll();
            snapshot(decor,type.getSimpleName()+"-"+(theme==1?"light":"dark"));
            Button apply=find(decor,"Сохранить");assertNotNull("Reachable Save",apply);assertTrue(apply.isShown());
            if(type==PhoneConnectorSettingsActivity.class)for(String section:new String[]{"Подключение","Что получать","Заряд и передача данных","Диагностика и APNs"}){
                Button tab=find(decor,section);assertNotNull(section,tab);assertTrue(section,tab.isShown());
            }
            assertNotNull("Reachable Cancel",find(decor,"Отмена"));
            View back=activity.findViewById(dezz.status.widget.R.id.settings_back_button);
            assertNotNull("Shared back affordance", back);
            assertEquals("One header", 1, countBack(decor));
            assertTrue("Back is visible", back.isShown() && back.getWidth() >= 48);
            assertTrue("Back at top left", back.getLeft() <= 24 && back.getTop() <= 20);
            List<Button> visibleTabs=new ArrayList<>();
            tabs(decor,visibleTabs);
            for(Button tab:visibleTabs){
                assertEquals("Section label must fit on one line: "+tab.getText(),1,tab.getLineCount());
                if(back!=null){
                    android.graphics.Rect backBounds=new android.graphics.Rect(),tabBounds=new android.graphics.Rect();
                    back.getGlobalVisibleRect(backBounds);tab.getGlobalVisibleRect(tabBounds);
                    assertFalse("Back must not cover a section",android.graphics.Rect.intersects(backBounds,tabBounds));
                }
                tab.performClick();measure(decor);assertTrue(tab.isSelected());assertReadableSwitches(decor);
                if(back!=null)assertTrue("Back remains available on every section",back.isShown());
            }
            session.cancel(activity);controller.pause().stop().destroy();idle();
            assertTrue("Destroyed editor must leave only a closed, view-free marker",SettingsEditSession.find(activity).isClosed());
            assertEquals("Cancellation and late callbacks keep working settings",before,disk.getAll());
        }
    }
    private static void tabs(View view, List<Button> tabs) {
        if (!view.isShown()) return;
        if (view instanceof Button && view.getParent() instanceof View &&
                ((View)view.getParent()).getParent() instanceof android.widget.HorizontalScrollView &&
                ((View)((View)view.getParent()).getParent()).getParent() instanceof View &&
                SettingsEditorLayout.isNavigation((View)((View)((View)view.getParent()).getParent()).getParent())) {
            tabs.add((Button)view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++) tabs(group.getChildAt(i),tabs);
        }
    }
    private static int countBack(View view) {
        int count = view.getId() == R.id.settings_back_button ? 1 : 0;
        if (view instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) view;
            for (int i=0; i<parent.getChildCount(); i++) count += countBack(parent.getChildAt(i));
        }
        return count;
    }
    static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(32));}
    static void assertReadableSwitches(View view){
        if(!view.isShown()||SettingsEditorLayout.PREVIEW_TAG.equals(view.getTag()))return;
        if(view instanceof android.widget.CompoundButton){
            TextView label=(TextView)view;
            if(label.getText().length()>2){
                int surface=androidx.core.content.ContextCompat.getColor(view.getContext(),dezz.status.widget.R.color.settings_background);
                assertTrue("Unreadable switch label: "+label.getText(),
                        androidx.core.graphics.ColorUtils.calculateContrast(label.getCurrentTextColor(),surface)>=4.5);
            }
        }
        if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)assertReadableSwitches(((ViewGroup)view).getChildAt(i));
    }
    static void measure(View view){view.measure(View.MeasureSpec.makeMeasureSpec(1760,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(656,View.MeasureSpec.EXACTLY));view.layout(0,0,1760,656);}
    static Button find(View root,String text){
        if(root instanceof Button&&text.equals(((TextView)root).getText().toString()))return(Button)root;
        if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){Button value=find(((ViewGroup)root).getChildAt(i),text);if(value!=null)return value;}
        return null;
    }
    static void snapshot(View view,String name)throws Exception{
        File directory=new File("build/settings-screenshots");assertTrue(directory.isDirectory()||directory.mkdirs());
        Bitmap bitmap=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);view.draw(new Canvas(bitmap));
        try(FileOutputStream output=new FileOutputStream(new File(directory,name+".png"))){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,output));}bitmap.recycle();
    }
}
