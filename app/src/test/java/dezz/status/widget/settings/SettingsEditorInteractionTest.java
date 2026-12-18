/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Application;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import dezz.status.widget.R;
import dezz.status.widget.Preferences;
import dezz.status.widget.shade.SystemShadeConfig;
import dezz.status.widget.shade.SystemShadeEditorActivity;
import dezz.status.widget.shade.SystemShadeStore;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.Shadows;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class,qualifiers="w1760dp-h656dp-land-mdpi")
public class SettingsEditorInteractionTest {
    private ActivityController<AppCompatActivity> activity(){
        ActivityController<AppCompatActivity> controller=Robolectric.buildActivity(AppCompatActivity.class);
        controller.get().setTheme(R.style.Theme_StatusWidget);return controller.create().start().resume().visible();
    }
    @Test public void sectionsContainOriginalControlsAndPreserveConditionalVisibility(){
        try(ActivityController<AppCompatActivity> controller=activity()){
            Context context=controller.get();ScrollView scroll=new ScrollView(context);
            LinearLayout form=new LinearLayout(context);form.setOrientation(LinearLayout.VERTICAL);scroll.addView(form);
            TextView title=new TextView(context);title.setText("Название");form.addView(title);
            EditText name=new EditText(context);name.setText("Мой виджет");form.addView(name);
            Button color=new Button(context);color.setText("Цвет фона");form.addView(color);
            TextView width=new TextView(context);width.setText("Ширина");form.addView(width);
            SettingsSeekBar slider=new SettingsSeekBar(context,10,1," px");slider.setMax(90);form.addView(slider);
            Switch hidden=new Switch(context);hidden.setText("Цвет текста");hidden.setVisibility(View.GONE);form.addView(hidden);
            Button action=new Button(context);action.setText("Действие нажатия");form.addView(action);
            View layout=SettingsEditorLayout.wrap(context,scroll,"test");assertTrue(layout instanceof SettingsEditorLayout);
            controller.get().setContentView(layout);measure(layout);
            assertTrue(name.isShown());assertFalse(color.isShown());
            find(layout,"Оформление").performClick();measure(layout);
            assertTrue(color.isShown());assertFalse(name.isShown());assertFalse(hidden.isShown());
            find(layout,"Положение").performClick();measure(layout);
            assertTrue(slider.isShown());assertFalse(color.isShown());
            assertTrue(SettingsAppearance.focus(layout,"Цвет фона"));measure(layout);assertTrue(color.isShown());
            assertEquals("Мой виджет",name.getText().toString());
        }
    }
    @Test public void exactButtonsUseRealUnitsAndNotifyOwnersAsUserInput(){
        try(ActivityController<AppCompatActivity> controller=activity()){
            LinearLayout form=new LinearLayout(controller.get());form.setOrientation(LinearLayout.VERTICAL);
            SettingsSeekBar slider=new SettingsSeekBar(controller.get(),-40,.5," °C");slider.setMax(160);slider.setProgress(80);
            int[] calls={0,0,0};
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(SeekBar bar){calls[0]++;}
                public void onProgressChanged(SeekBar bar,int value,boolean user){if(user)calls[1]++;}
                public void onStopTrackingTouch(SeekBar bar){calls[2]++;}
            });
            form.addView(slider);controller.get().setContentView(form);measure(form);
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();measure(form);
            find(form,"+").performClick();assertEquals(81,slider.getProgress());
            assertNotNull(find(form,"0.5 °C"));assertArrayEquals(new int[]{1,1,1},calls);
            find(form,"−").performClick();assertEquals(80,slider.getProgress());
            slider.setEnabled(false);find(form,"+").performClick();assertEquals(80,slider.getProgress());
        }
    }
    private static void measure(View view){view.measure(View.MeasureSpec.makeMeasureSpec(1760,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(656,View.MeasureSpec.EXACTLY));view.layout(0,0,1760,656);}
    @Test public void narrowEditorKeepsFormWideAndMovesPreviewOutOfTheColumns(){
        try(ActivityController<AppCompatActivity> controller=activity()){
            Context context=controller.get(); ScrollView scroll=new ScrollView(context);
            LinearLayout form=new LinearLayout(context);form.setOrientation(LinearLayout.VERTICAL);scroll.addView(form);
            for(String label:new String[]{"Название","Цвет фона","Ширина","Действие нажатия"}){
                Button field=new Button(context);field.setText(label);form.addView(field);
            }
            SettingsPreviewView preview=new SettingsPreviewView(context,new View(context));form.addView(preview);
            View layout=SettingsEditorLayout.wrap(context,scroll,"narrow");controller.get().setContentView(layout);
            layout.measure(View.MeasureSpec.makeMeasureSpec(700,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(500,View.MeasureSpec.EXACTLY));
            layout.layout(0,0,700,500);
            assertTrue(scroll.getWidth()>=650);assertEquals(View.GONE,preview.getVisibility());
            assertTrue(find(layout,"Открыть предпросмотр").isShown());
            find(layout,"Оформление").performClick();assertTrue(find(form,"Цвет фона").isShown());
            measure(layout);assertEquals(View.VISIBLE,preview.getVisibility());
            assertEquals(View.GONE,find(layout,"Открыть предпросмотр").getVisibility());
            SettingsEditorLayout.setPreviewAvailable(preview, false);
            measure(layout);
            assertFalse(preview.isShown());
            assertEquals(1760, scroll.getWidth());
            assertFalse(find(layout, "Открыть предпросмотр").isShown());
            SettingsEditorLayout.setPreviewAvailable(preview, true);
            measure(layout);
            assertTrue(preview.isShown());
            assertTrue(scroll.getWidth() >= 640);
        }
    }
    @Test public void plainListConfirmationKeepsSelectionUntilRootSave(){
        try(ActivityController<AppCompatActivity> controller=activity()){
            AppCompatActivity activity=controller.get();
            SettingsEditSession session=SettingsEditSession.beginEditor(activity,null);session.bind(()->{},()->{});
            android.content.SharedPreferences durable=activity.getSharedPreferences("catalog-save",0);
            android.content.SharedPreferences draft=SettingsPreferences.wrap(activity,durable,"catalog-save",false);
            ScrollView list=new ScrollView(activity);LinearLayout rows=new LinearLayout(activity);rows.setOrientation(LinearLayout.VERTICAL);list.addView(rows);
            for(int i=0;i<40;i++){Switch item=new Switch(activity);item.setText("Приложение "+i);rows.addView(item);}
            androidx.appcompat.app.AlertDialog dialog=new SettingsDialogBuilder(activity).plainContent()
                    .setTitle("Приложения в общем меню").setView(list)
                    .setPositiveButton("В общий черновик",null).setNegativeButton("Отмена",null).show();
            draft.edit().putStringSet("hidden",new java.util.HashSet<>(java.util.Arrays.asList("example/App"))).commit();
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertFalse(durable.contains("hidden"));
            assertTrue(draft.getStringSet("hidden",java.util.Collections.emptySet()).contains("example/App"));
            assertTrue(session.apply(activity));session.cancel(activity);
            assertTrue(durable.getStringSet("hidden",java.util.Collections.emptySet()).contains("example/App"));
        }
    }
    @Test public void emptySectionsDisappearAndLateRowsCanBeRevealedWithoutRebuildingTheWindow() {
        try (ActivityController<AppCompatActivity> controller = activity()) {
            Context context = controller.get();
            ScrollView scroll = new ScrollView(context);
            LinearLayout form = new LinearLayout(context);
            form.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(form);
            Button add = new Button(context); add.setText("Добавить маршрут");
            form.addView(SettingsEditorLayout.section(add, SettingsSection.MAIN, "Маршруты"));
            LinearLayout editor = new LinearLayout(context);
            form.addView(SettingsEditorLayout.section(editor, SettingsSection.CONTENT, "Настройка кнопки"));
            Button unavailable = new Button(context); unavailable.setVisibility(View.GONE);
            form.addView(SettingsEditorLayout.section(unavailable, SettingsSection.ADVANCED));
            View layout = SettingsEditorLayout.wrap(context, scroll, "dynamic");
            controller.get().setContentView(layout);
            measure(layout);
            assertTrue(add.isShown());
            assertFalse("No redundant navigation for one section", find(layout, "Маршруты").isShown());
            assertEquals(1760, scroll.getWidth());
            EditText value = new EditText(context); value.setText("Дом"); editor.addView(value);
            SettingsEditorLayout.showField(editor);
            measure(layout);
            assertTrue(find(layout, "Настройка кнопки").isSelected());
            assertTrue(value.isShown());
            assertFalse(add.isShown());
            assertFalse(find(layout, "Дополнительно").isShown());
            editor.removeAllViews();
            measure(layout);
            assertTrue(add.isShown());
            assertFalse(find(layout, "Настройка кнопки").isShown());
        }
    }

    @Test public void nestedSplitKeepsOneControlsPaneAndAnAccessibleInteractivePreview() {
        try (ActivityController<AppCompatActivity> controller = activity()) {
            Context context = controller.get();
            LinearLayout root = new LinearLayout(context);
            ScrollView scroll = new ScrollView(context);
            LinearLayout form = new LinearLayout(context);
            form.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(form);
            Button control = new Button(context);
            form.addView(SettingsEditorLayout.section(control, SettingsSection.MAIN));
            FrameLayout preview = new FrameLayout(context); preview.setTag(SettingsEditorLayout.PREVIEW_TAG);
            form.addView(preview);
            root.addView(scroll, new LinearLayout.LayoutParams(1200, -1));
            root.addView(new View(context), new LinearLayout.LayoutParams(0, -1, 1));
            SettingsEditorLayout.install(root, "nested");
            SettingsEditorLayout.install(root, "nested");
            controller.get().setContentView(root);
            measure(root);
            assertEquals(1200, scroll.getWidth());
            assertFalse(preview.isShown());
            find(root, "Открыть предпросмотр").performClick();
            measure(root);
            assertTrue(preview.isShown());
            assertEquals(1200, preview.getWidth());
            assertFalse(control.isShown());
            find(root, "К настройкам").performClick();
            measure(root);
            assertTrue(control.isShown());
            assertFalse(preview.isShown());
        }
    }

    @Test public void searchRevealsTheExactFieldAfterLayoutAndTabSwitchRestoresScroll() {
        try (ActivityController<AppCompatActivity> controller = activity()) {
            Context context = controller.get();
            ScrollView scroll = new ScrollView(context);
            LinearLayout form = new LinearLayout(context);
            form.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(form);
            for (int i = 0; i < 20; i++) {
                Button control = new Button(context);
                control.setText(i == 0 ? "Цвет фона подложки" : "Значение " + i);
                form.addView(SettingsEditorLayout.section(control, SettingsSection.MAIN),
                        new LinearLayout.LayoutParams(-1, 68));
            }
            Button exact = null;
            for (int i = 0; i < 20; i++) {
                exact = new Button(context);
                exact.setText(i == 19 ? "Цвет фона" : "Размер " + i);
                form.addView(SettingsEditorLayout.section(exact, SettingsSection.APPEARANCE),
                        new LinearLayout.LayoutParams(-1, 68));
            }
            View layout = SettingsEditorLayout.wrap(context, scroll, "longForm");
            controller.get().setContentView(layout);
            measure(layout);
            scroll.scrollTo(0, 350);
            assertTrue(SettingsAppearance.focus(layout, "Цвет фона"));
            measure(layout);
            assertTrue(exact.isShown());
            assertTrue(scroll.getScrollY() > 500);
            assertTrue(find(layout, "Оформление").isSelected());
            find(layout, "Основное").performClick();
            measure(layout);
            assertEquals(350, scroll.getScrollY());
        }
    }

    @Test public void homePanelsOpenDirectlyWithoutAnIntermediatePicker() {
        for (boolean clock : new boolean[]{false, true}) {
            android.content.Intent intent = new android.content.Intent().putExtra(
                    dezz.status.widget.PanelElementSettingsActivity.EXTRA_PANEL_ID,
                    clock ? dezz.status.widget.launcher.LauncherLayoutStore.CLOCK
                            : dezz.status.widget.launcher.LauncherLayoutStore.APPS);
            try (ActivityController<dezz.status.widget.PanelElementSettingsActivity> controller =
                         Robolectric.buildActivity(dezz.status.widget.PanelElementSettingsActivity.class, intent)) {
                dezz.status.widget.PanelElementSettingsActivity screen = controller.setup().visible().get();
                View root = screen.findViewById(android.R.id.content);
                measure(root);
                assertEquals(clock ? "Часы" : "Блок приложений", screen.getTitle());
                assertNull(find(root, "Иконки и действия"));
                assertFalse(SettingsEditSession.find(screen).dirty());
                if (clock) {
                    assertTrue(find(root, "Показывать часы на главном экране").isShown());
                    assertNull(find(root, "Столбцов приложений"));
                } else {
                    assertTrue(find(root, "Столбцов приложений").isShown());
                    assertNull(find(root, "Показывать часы на главном экране"));
                    find(root, "Избранные приложения").performClick();
                    assertEquals(dezz.status.widget.FavoriteAppsSettingsActivity.class.getName(),
                            Shadows.shadowOf(screen).getNextStartedActivity().getComponent().getClassName());
                }
                SettingsEditSession.find(screen).cancel(screen);
            }
        }
    }
    @Test public void shadeStageFitsAndDragMapsBackToLogicalCoordinates() {
        try (ActivityController<SystemShadeEditorActivity> owner =
                     Robolectric.buildActivity(SystemShadeEditorActivity.class)) {
            SystemShadeEditorActivity screen = owner.setup().visible().get();
            View root = screen.findViewById(android.R.id.content);
            measure(root);
            FrameLayout stage = (FrameLayout) screen.settingsPreview();
            ViewGroup canvas = (ViewGroup) stage.getChildAt(0);
            assertEquals(SystemShadeConfig.LOGICAL_WIDTH, canvas.getWidth());
            float scale = canvas.getScaleX();
            assertTrue(scale > 0 && scale < 1);
            assertEquals(scale, canvas.getScaleY(), 0f);
            assertTrue(canvas.getX() >= -1 && canvas.getY() >= -1);
            assertTrue(canvas.getX() + canvas.getWidth() * scale <= stage.getWidth() + 1);
            assertTrue(canvas.getY() + canvas.getHeight() * scale <= stage.getHeight() + 1);
            SystemShadeStore store = new SystemShadeStore(new Preferences(screen));
            SystemShadeConfig initial = store.load();
            SystemShadeConfig.Element source = initial.element(SystemShadeConfig.Kind.BRIGHTNESS);
            View element = canvas.getChildAt(0);
            float x = canvas.getX() + (element.getLeft() + element.getWidth() / 2f) * scale;
            float y = canvas.getY() + (element.getTop() + element.getHeight() / 2f) * scale;
            touch(stage, MotionEvent.ACTION_DOWN, x, y);
            touch(stage, MotionEvent.ACTION_MOVE, x + 100 * scale, y);
            touch(stage, MotionEvent.ACTION_UP, x + 100 * scale, y);
            SystemShadeConfig.Element edited = store.load().element(SystemShadeConfig.Kind.BRIGHTNESS);
            assertEquals(source.x + 100, edited.x, initial.editorSnapPx / 2f);
            assertEquals(source.width, edited.width);
            assertTrue(canvas.getChildAt(0).isSelected());
            canvas.getChildAt(1).performClick();
            measure(root);
            assertFalse(canvas.getChildAt(0).isSelected());
            assertTrue(canvas.getChildAt(1).isSelected());
            assertTrue(((View) find(root, "Громкость").getParent()).isSelected());
            ((View) find(root, "Яркость").getParent()).performClick();
            measure(root);
            assertTrue(canvas.getChildAt(0).isSelected());
            assertTrue(find(root, "Шрифт").isShown());
            SettingsEditSession.find(screen).cancel(screen);
            owner.pause().stop();
            SystemShadeStore durable = new SystemShadeStore(new Preferences(screen.getApplicationContext()));
            assertEquals(source.x, durable.load().element(SystemShadeConfig.Kind.BRIGHTNESS).x);
        }
    }

    private static void touch(View view, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(1000, 1016, action, x, y, 0);
        try { assertTrue(view.dispatchTouchEvent(event)); }
        finally { event.recycle(); }
    }

    private static TextView find(View view,String label){
        if(view instanceof TextView&&label.equals(((TextView)view).getText().toString()))return(TextView)view;
        if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++){
            TextView found=find(((ViewGroup)view).getChildAt(i),label);if(found!=null)return found;
        }
        return null;
    }
}
